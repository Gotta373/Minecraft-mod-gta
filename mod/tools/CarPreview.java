import com.maniaccity.car.CarClass;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.CarFit;
import com.maniaccity.car.CarMesh;
import com.maniaccity.car.Cars;
import com.maniaccity.car.Mat;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Developer tool for the car models (not part of the mod).
 *
 *   javac -d out src/main/java/com/maniaccity/car/{Mat,CarMesh,Loft,MeshBuilder,CarDef,CarClass,Cars,CarFit,Gearbox,Cars*}.java tools/CarPreview.java
 *   java -cp out CarPreview fit                      -> does a seated player fit into every car? (exit code 1 if not)
 *   java -cp out CarPreview sheet <dir> [id...]      -> contact sheets, one PNG per class (or only the given cars)
 *   java -cp out CarPreview icons <resources dir>    -> item icons, item models and the colour atlas for the game
 *   java -cp out CarPreview lang <dir>               -> lang snippets (ru and en) for every car
 *
 * It draws the very same quads the game draws, with a seated player model in every seat.
 */
public class CarPreview {
    // ------------------------------------------------------------------ rasteriser

    static final class Canvas {
        final int w, h;
        final float[] depth;
        final int[] px; // ARGB
        final boolean[] set;

        Canvas(int w, int h) {
            this.w = w;
            this.h = h;
            depth = new float[w * h];
            px = new int[w * h];
            set = new boolean[w * h];
            java.util.Arrays.fill(depth, -1e9F);
        }

        void tri(float[] sx, float[] sy, float[] sz, int argb, boolean blend, boolean writeDepth) {
            int minX = Math.max(0, (int) Math.floor(Math.min(sx[0], Math.min(sx[1], sx[2]))));
            int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(sx[0], Math.max(sx[1], sx[2]))));
            int minY = Math.max(0, (int) Math.floor(Math.min(sy[0], Math.min(sy[1], sy[2]))));
            int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(sy[0], Math.max(sy[1], sy[2]))));
            float den = (sy[1] - sy[2]) * (sx[0] - sx[2]) + (sx[2] - sx[1]) * (sy[0] - sy[2]);
            if (Math.abs(den) < 1e-9F) return;
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    float fx = x + 0.5F, fy = y + 0.5F;
                    float a = ((sy[1] - sy[2]) * (fx - sx[2]) + (sx[2] - sx[1]) * (fy - sy[2])) / den;
                    float b = ((sy[2] - sy[0]) * (fx - sx[2]) + (sx[0] - sx[2]) * (fy - sy[2])) / den;
                    float c = 1 - a - b;
                    if (a < -1e-4F || b < -1e-4F || c < -1e-4F) continue;
                    float z = a * sz[0] + b * sz[1] + c * sz[2];
                    int i = y * w + x;
                    if (z <= depth[i]) continue;
                    if (blend) {
                        int dst = set[i] ? px[i] : 0;
                        px[i] = over(argb, dst);
                        set[i] = true;
                    } else {
                        px[i] = argb;
                        set[i] = true;
                    }
                    if (writeDepth) depth[i] = z;
                }
            }
        }

        static int over(int src, int dst) {
            float sa = (src >>> 24) / 255F;
            float da = (dst >>> 24) / 255F;
            float oa = sa + da * (1 - sa);
            if (oa < 1e-6F) return 0;
            int r = (int) ((((src >> 16) & 255) * sa + ((dst >> 16) & 255) * da * (1 - sa)) / oa);
            int g = (int) ((((src >> 8) & 255) * sa + ((dst >> 8) & 255) * da * (1 - sa)) / oa);
            int b = (int) (((src & 255) * sa + (dst & 255) * da * (1 - sa)) / oa);
            return ((int) (oa * 255) << 24) | (r << 16) | (g << 8) | b;
        }
    }

    // ------------------------------------------------------------------ scene

    static final class View {
        final double yaw, pitch;
        final float scale;
        final float cx, cy;

        View(double yawDeg, double pitchDeg, float scale, float cx, float cy) {
            this.yaw = Math.toRadians(yawDeg);
            this.pitch = Math.toRadians(pitchDeg);
            this.scale = scale;
            this.cx = cx;
            this.cy = cy;
        }

        /** Car space to view space: x right, y up, z towards the viewer. */
        float[] xf(float x, float y, float z) {
            double c = Math.cos(yaw), s = Math.sin(yaw);
            double x1 = x * c + z * s, z1 = -x * s + z * c;
            double cp = Math.cos(pitch), sp = Math.sin(pitch);
            double y2 = y * cp - z1 * sp, z2 = y * sp + z1 * cp;
            return new float[]{(float) x1, (float) y2, (float) z2};
        }

        float[] xfDir(float x, float y, float z) { return xf(x, y, z); }
    }

    static int shade(int argb, float k) {
        int a = argb >>> 24;
        int r = Math.min(255, (int) (((argb >> 16) & 255) * k));
        int g = Math.min(255, (int) (((argb >> 8) & 255) * k));
        int b = Math.min(255, (int) ((argb & 255) * k));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int mul(int argb, int rgb) {
        int a = argb >>> 24;
        int r = ((argb >> 16) & 255) * ((rgb >> 16) & 255) / 255;
        int g = ((argb >> 8) & 255) * ((rgb >> 8) & 255) / 255;
        int b = (argb & 255) * (rgb & 255) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int matColor(int m, int body, int accent, int seat, boolean lightsOn, int phase) {
        int c = Mat.ARGB[Mat.swatch(m)];
        switch (Mat.tint(m)) {
            case 1 -> c = mul(c, body);
            case 2 -> c = mul(c, accent);
            case 3 -> c = mul(c, seat);
            default -> { }
        }
        if ((m & Mat.FLASH_RED) != 0) c = phase == 0 ? Mat.ARGB[Mat.S_LRED] : Mat.ARGB[Mat.S_RED] & 0xFF7F7F7F;
        if ((m & Mat.FLASH_BLUE) != 0) c = phase == 1 ? Mat.ARGB[Mat.S_LBLUE] : Mat.ARGB[Mat.S_BLUE] & 0xFF7F7F7F;
        return c;
    }

    /** One quad (two triangles) with flat shading. */
    static void drawQuad(Canvas cv, View v, float[] p, float[] n, int argb, float ambientOnly, boolean blend, boolean depthWrite,
                         float ox, float oy, float oz, float rot) {
        float[][] sp = new float[4][];
        for (int i = 0; i < 4; i++) {
            float x = p[i * 3], y = p[i * 3 + 1], z = p[i * 3 + 2];
            if (rot != 0) { // wheel spin about x through the origin
                float cy = (float) Math.cos(rot), sy = (float) Math.sin(rot);
                float y2 = y * cy - z * sy, z2 = y * sy + z * cy;
                y = y2;
                z = z2;
            }
            float[] t = v.xf(x + ox, y + oy, z + oz);
            sp[i] = new float[]{v.cx + t[0] * v.scale, v.cy - t[1] * v.scale, t[2]};
        }
        float[] nn = v.xfDir(n[0], n[1], n[2]);
        if (rot != 0) {
            float cy = (float) Math.cos(rot), sy = (float) Math.sin(rot);
            float[] r = {n[0], n[1] * cy - n[2] * sy, n[1] * sy + n[2] * cy};
            nn = v.xfDir(r[0], r[1], r[2]);
        }
        if (nn[2] < 0) {
            nn = new float[]{-nn[0], -nn[1], -nn[2]};
        }
        float k;
        if (ambientOnly >= 0) {
            k = ambientOnly;
        } else {
            float l = 0.0F + (-0.40F * nn[0] + 0.80F * nn[1] + 0.45F * nn[2]);
            float len = (float) Math.sqrt(0.40F * 0.40F + 0.80F * 0.80F + 0.45F * 0.45F);
            k = 0.52F + 0.55F * Math.max(0, l / len);
        }
        int col = shade(argb, k);
        cv.tri(new float[]{sp[0][0], sp[1][0], sp[2][0]}, new float[]{sp[0][1], sp[1][1], sp[2][1]}, new float[]{sp[0][2], sp[1][2], sp[2][2]}, col, blend, depthWrite);
        cv.tri(new float[]{sp[0][0], sp[2][0], sp[3][0]}, new float[]{sp[0][1], sp[2][1], sp[3][1]}, new float[]{sp[0][2], sp[2][2], sp[3][2]}, col, blend, depthWrite);
    }

    static void drawPart(Canvas cv, View v, CarMesh.Part part, int body, int accent, int seat, boolean glassPass, float ox, float oy, float oz,
                         float rot, boolean lightsOn, int phase) {
        float[] p = new float[12], n = new float[3];
        for (int i = 0; i < part.count; i++) {
            System.arraycopy(part.pos, i * 12, p, 0, 12);
            System.arraycopy(part.nrm, i * 3, n, 0, 3);
            int m = part.mat[i];
            int col = matColor(m, body, accent, seat, lightsOn, phase);
            boolean emissive = (m & Mat.EMIT) != 0 && lightsOn;
            drawQuad(cv, v, p, n, col, emissive ? 1.1F : -1F, glassPass, !glassPass, ox, oy, oz, rot);
        }
    }

    static void box(Canvas cv, View v, float x0, float x1, float y0, float y1, float z0, float z1, int col) {
        float[][] c = {
            {x1, y1, z1, x0, y1, z1, x0, y1, z0, x1, y1, z0}, {x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0},
            {x1, y0, z1, x1, y1, z1, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0},
            {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1}, {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0}};
        float[][] n = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int i = 0; i < 6; i++) drawQuad(cv, v, c[i], n[i], col, -1F, false, true, 0, 0, 0, 0);
    }

    /** A seated Steve-like figure at {x, z, hip}. */
    static void player(Canvas cv, View v, float[] s) {
        float sx = s[0], sz = s[1], hip = s[2];
        int skin = 0xFFE0AC84, shirt = 0xFF2F6BB3, pants = 0xFF3B3FA0;
        float sc = 0.9375F / 16F;
        box(cv, v, sx - 4 * sc, sx + 4 * sc, hip + 12 * sc, hip + 20 * sc, sz - 4 * sc, sz + 4 * sc, skin); // head
        box(cv, v, sx - 4 * sc, sx + 4 * sc, hip, hip + 12 * sc, sz - 2 * sc, sz + 2 * sc, shirt);          // torso
        box(cv, v, sx + 4 * sc, sx + 8 * sc, hip + 0 * sc, hip + 12 * sc, sz - 2 * sc, sz + 6 * sc, shirt);  // arms (approx.)
        box(cv, v, sx - 8 * sc, sx - 4 * sc, hip + 0 * sc, hip + 12 * sc, sz - 2 * sc, sz + 6 * sc, shirt);
        box(cv, v, sx - 4 * sc, sx + 4 * sc, hip - 4 * sc, hip, sz - 2 * sc, sz + 12 * sc, pants);           // legs forward
    }

    static BufferedImage render(CarDef d, int w, int h, double yaw, double pitch, boolean players, boolean lightsOn, int phase,
                                boolean transparentBg, int colorIdx, float zoom) {
        int ss = 3;
        Canvas cv = new Canvas(w * ss, h * ss);
        CarMesh m = d.mesh();
        float[] size = CarFit.size(m);
        float span = Math.max(size[0], Math.max(size[1] * 1.05F, size[2] * 1.9F));
        float scale = (w * ss) / (span * 1.12F) * zoom;
        View v = new View(yaw, pitch, scale, w * ss / 2F, h * ss * 0.58F);
        // centre the car on its middle
        int body = 0xFF000000 | d.palette[Math.floorMod(colorIdx, d.palette.length)];
        int accent = 0xFF000000 | d.accent;
        int seat = 0xFF000000 | d.seatColor;
        drawPart(cv, v, m.body, body, accent, seat, false, 0, 0, 0, 0, lightsOn, phase);
        for (int i = 0; i < 4; i++) {
            CarMesh.Part wp = i < 2 ? m.wheelFront : m.wheelRear;
            drawPart(cv, v, wp, body, accent, seat, false, m.wheelPos[i * 3], m.wheelPos[i * 3 + 1], m.wheelPos[i * 3 + 2], 0.0F, lightsOn, phase);
        }
        if (players) for (float[] s : d.seats) player(cv, v, s);
        drawPart(cv, v, m.glass, body, accent, seat, true, 0, 0, 0, 0, lightsOn, phase);
        BufferedImage hi = new BufferedImage(w * ss, h * ss, BufferedImage.TYPE_INT_ARGB);
        int bg = transparentBg ? 0 : 0xFFD9DEE4;
        for (int y = 0; y < h * ss; y++) {
            for (int x = 0; x < w * ss; x++) {
                int i = y * w * ss + x;
                int c = cv.set[i] ? cv.px[i] : 0;
                if (!transparentBg) {
                    int g = 0xFF000000 | ((0xE6 - y * 28 / (h * ss)) << 16) | ((0xEA - y * 28 / (h * ss)) << 8) | (0xEF - y * 24 / (h * ss));
                    c = Canvas.over(c, g);
                }
                hi.setRGB(x, y, c);
            }
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(hi.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
        g.dispose();
        return out;
    }

    // ------------------------------------------------------------------ commands

    static List<CarDef> select(String[] args, int from) {
        List<CarDef> out = new ArrayList<>();
        if (args.length <= from) return new ArrayList<>(Cars.all());
        for (int i = from; i < args.length; i++) {
            CarDef d = Cars.byId(args[i]);
            if (d == null) throw new IllegalArgumentException("no car " + args[i]);
            out.add(d);
        }
        return out;
    }

    static int fit(List<CarDef> list) {
        int bad = 0;
        for (CarDef d : list) {
            List<String> p = CarFit.check(d);
            float[] s = CarFit.size(d.mesh());
            System.out.printf("%-12s %-9s L%.2f W%.2f H%.2f hit%.2f quads %d  %s%n", d.id, d.cls, s[0], s[1], s[2], d.hitHeight, d.mesh().quadCount(),
                p.isEmpty() ? "ok" : "PROBLEM " + p);
            if (!p.isEmpty()) bad++;
        }
        System.out.println(bad == 0 ? "ALL FIT" : bad + " cars with problems");
        return bad;
    }

    static void sheet(File dir, List<CarDef> list) throws IOException {
        dir.mkdirs();
        boolean all = list.size() == Cars.count();
        List<List<CarDef>> groups = new ArrayList<>();
        if (all) {
            for (CarClass c : CarClass.values()) {
                List<CarDef> g = new ArrayList<>();
                for (CarDef d : list) if (d.cls == c) g.add(d);
                if (!g.isEmpty()) groups.add(g);
            }
        } else {
            groups.add(list);
        }
        for (List<CarDef> g : groups) {
            int cw = 330, ch = 215, cols = 3;
            int rows = g.size();
            BufferedImage img = new BufferedImage(cw * cols, ch * rows, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gr = img.createGraphics();
            gr.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            gr.setFont(new Font("SansSerif", Font.BOLD, 14));
            for (int r = 0; r < rows; r++) {
                CarDef d = g.get(r);
                gr.drawImage(render(d, cw, ch, -38, 20, true, false, 0, false, 0, 1.0F), 0, r * ch, null);
                gr.drawImage(render(d, cw, ch, -90, 4, true, true, 0, false, d.palette.length > 1 ? 1 : 0, 1.0F), cw, r * ch, null);
                gr.drawImage(render(d, cw, ch, -148, 18, true, true, 0, false, d.palette.length > 2 ? 2 : 0, 1.0F), 2 * cw, r * ch, null);
                gr.setColor(new Color(20, 20, 24));
                List<String> p = CarFit.check(d);
                gr.drawString(d.id + "  " + d.cls + "  $" + d.price + "  " + d.topKmh() + " km/h" + (p.isEmpty() ? "" : "   FIT: " + p), 8, r * ch + 18);
            }
            gr.dispose();
            String name = g.get(0).cls.key;
            File f = new File(dir, all ? "cars_" + name + ".png" : "cars_selection.png");
            ImageIO.write(img, "png", f);
            System.out.println("wrote " + f);
        }
    }

    static void icons(File res) throws IOException {
        File tex = new File(res, "assets/maniaccity/textures/item");
        File mod = new File(res, "assets/maniaccity/models/item");
        File ent = new File(res, "assets/maniaccity/textures/entity/car");
        tex.mkdirs();
        mod.mkdirs();
        ent.mkdirs();
        for (CarDef d : Cars.all()) {
            BufferedImage big = render(d, 128, 128, -52, 16, false, false, 0, true, 0, 1.28F);
            BufferedImage ico = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = ico.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(big.getScaledInstance(32, 32, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
            g.dispose();
            ImageIO.write(ico, "png", new File(tex, d.itemId + ".png"));
            String json = "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"maniaccity:item/" + d.itemId + "\"\n  }\n}\n";
            Files.write(new File(mod, d.itemId + ".json").toPath(), json.getBytes(StandardCharsets.UTF_8));
        }
        BufferedImage atlas = new BufferedImage(Mat.ATLAS_W, Mat.ATLAS_H, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < Mat.ARGB.length; i++) {
            int cx = (i % Mat.COLS) * Mat.CELL, cy = (i / Mat.COLS) * Mat.CELL;
            for (int y = 0; y < Mat.CELL; y++) for (int x = 0; x < Mat.CELL; x++) atlas.setRGB(cx + x, cy + y, Mat.ARGB[i]);
        }
        ImageIO.write(atlas, "png", new File(ent, "atlas.png"));
        System.out.println("icons, models and atlas written for " + Cars.count() + " cars");
    }

    static String esc(String s) { return s.replace("\\", "\\\\").replace("\"", "\\\""); }

    static void lang(File dir) throws IOException {
        dir.mkdirs();
        for (String code : new String[]{"ru", "en"}) {
            StringBuilder sb = new StringBuilder("{\n");
            for (CarDef d : Cars.all()) {
                sb.append("  \"item.maniaccity.").append(d.itemId).append("\": \"").append(esc(code.equals("ru") ? d.ru : d.en)).append("\",\n");
            }
            for (CarDef d : Cars.all()) {
                sb.append("  \"car.maniaccity.").append(d.id).append("\": \"").append(esc(code.equals("ru") ? d.ru : d.en)).append("\",\n");
            }
            sb.setLength(sb.length() - 2);
            sb.append("\n}\n");
            Files.write(new File(dir, "cars_" + code + ".json").toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        }
        System.out.println("lang snippets written");
    }

    public static void main(String[] args) throws Exception {
        String cmd = args.length > 0 ? args[0] : "fit";
        switch (cmd) {
            case "fit" -> System.exit(fit(select(args, 1)) == 0 ? 0 : 1);
            case "sheet" -> sheet(new File(args[1]), select(args, 2));
            case "icons" -> icons(new File(args[1]));
            case "lang" -> lang(new File(args[1]));
            default -> System.err.println("unknown command " + cmd);
        }
    }
}
