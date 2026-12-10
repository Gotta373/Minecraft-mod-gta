import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TankerRender {
    record Face(double[][] p, double[] uv, double depth, double shade, boolean glass) {}

    static List<Face> extract(BuildFuelTanker gen, double[] viewDir) {
        double[] V = norm(viewDir), sun = norm(new double[]{-0.45, 0.78, -0.43});
        List<Face> out = new ArrayList<>();
        double[][] rawN = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        for (BuildFuelTanker.Cube c : gen.cubes) {
            double x0 = c.f[0], y0 = c.f[1], z0 = c.f[2], x1 = c.to[0], y1 = c.to[1], z1 = c.to[2];
            double[][][] rawF = {
                {{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}},
                {{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}},
                {{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}},
                {{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}},
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}}
            };
            boolean gl = "glass".equals(c.part);
            for (int s = 0; s < 6; s++) {
                double[] rn = rot(rawN[s], c.r);
                if (dot(rn, V) <= 0.001) continue;
                double[][] pts = new double[4][3];
                double depth = 0;
                for (int k = 0; k < 4; k++) {
                    pts[k] = xform(rawF[s][k], c.o, c.r);
                    depth += dot(pts[k], V) * 0.25;
                }
                BuildFuelTanker.UvRect u = c.uvs[s];
                double shade = c.emit != 0 ? 1.0 : (0.64 + 0.36 * Math.max(0.0, dot(rn, sun)));
                out.add(new Face(pts, new double[]{u.u0() * 256, u.v0() * 256, u.u1() * 256, u.v1() * 256}, depth, shade, gl));
            }
        }
        out.sort(Comparator.comparingDouble((Face f) -> f.depth + (f.glass ? 0.25 : 0.0)));
        return out;
    }
    static BufferedImage renderOrtho(BuildFuelTanker gen, BufferedImage atlas, double[] viewDir, int w, int h, double fill, Color bg) {
        double[] V = norm(viewDir), right = norm(new double[]{V[2], 0, -V[0]});
        if (Math.hypot(right[0], right[2]) < 1e-5) right = new double[]{1, 0, 0};
        double[] up = cross(V, right);
        List<Face> faces = extract(gen, V);
        double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
        for (Face f : faces) for (double[] p : f.p) {
            double sx = dot(p, right), sy = -dot(p, up);
            x0 = Math.min(x0, sx); x1 = Math.max(x1, sx); y0 = Math.min(y0, sy); y1 = Math.max(y1, sy);
        }
        int hiW = w * 3, hiH = h * 3;
        double sc = Math.min(hiW * fill / Math.max(1e-3, x1 - x0), hiH * fill / Math.max(1e-3, y1 - y0));
        BufferedImage hi = new BufferedImage(hiW, hiH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = hi.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (bg != null) { g.setColor(bg); g.fillRect(0, 0, hiW, hiH); }
        for (Face f : faces) {
            double[] sx = new double[4], sy = new double[4], uv = f.uv;
            Path2D.Double path = new Path2D.Double();
            for (int i = 0; i < 4; i++) {
                sx[i] = hiW * 0.5 + (dot(f.p[i], right) - (x0 + x1) * 0.5) * sc;
                sy[i] = hiH * 0.5 + (-dot(f.p[i], up) - (y0 + y1) * 0.5) * sc;
                if (i == 0) path.moveTo(sx[i], sy[i]); else path.lineTo(sx[i], sy[i]);
            }
            path.closePath(); g.setClip(path);
            double du = uv[2] - uv[0], dv = uv[3] - uv[1];
            if (Math.abs(du) > 1e-4 && Math.abs(dv) > 1e-4) {
                AffineTransform tx = new AffineTransform((sx[1] - sx[0]) / du, (sy[1] - sy[0]) / du, (sx[3] - sx[0]) / dv, (sy[3] - sy[0]) / dv, sx[0], sy[0]);
                tx.translate(-uv[0], -uv[1]);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, f.glass ? 0.56f : 1.0f));
                g.drawImage(atlas, tx, null);
            }
            int da = Math.max(0, Math.min(255, (int) Math.round((1.0 - f.shade) * 255.0)));
            if (da > 0) { g.setComposite(AlphaComposite.SrcOver); g.setColor(new Color(0, 0, 0, da)); g.fill(path); }
        }
        g.dispose();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D go = out.createGraphics();
        go.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        go.drawImage(hi, 0, 0, w, h, null); go.dispose();
        return out;
    }
    static void writeSheet(BuildFuelTanker gen, BufferedImage atlas, File outFile) throws Exception {
        BufferedImage sheet = new BufferedImage(1120, 760, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setColor(new Color(0x161B22)); g.fillRect(0, 0, 1120, 760);
        Color bg = new Color(0x1F2630);
        g.drawImage(renderOrtho(gen, atlas, new double[]{-0.82, 0.42, -0.68}, 540, 350, 0.90, bg), 14, 20, null);
        g.drawImage(renderOrtho(gen, atlas, new double[]{ 0.80, 0.44,  0.70}, 540, 350, 0.90, bg), 566, 20, null);
        g.drawImage(renderOrtho(gen, atlas, new double[]{-1.00, 0.14, -0.05}, 540, 350, 0.90, bg), 14, 390, null);
        g.drawImage(renderOrtho(gen, atlas, new double[]{-0.22, 0.25, -0.96}, 540, 350, 0.90, bg), 566, 390, null);
        g.dispose();
        if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
        ImageIO.write(sheet, "PNG", outFile);
    }
    static double[] xform(double[] p, double[] o, double[] r) {
        double[] rd = rot(new double[]{p[0] - o[0], p[1] - o[1], p[2] - o[2]}, r);
        return new double[]{rd[0] + o[0], rd[1] + o[1], rd[2] + o[2]};
    }

    static double[] rot(double[] v, double[] deg) {
        double x = v[0], y = v[1], z = v[2];
        if (deg[0] != 0.0) { double a = Math.toRadians(deg[0]), c = Math.cos(a), s = Math.sin(a), ny = y * c - z * s; z = y * s + z * c; y = ny; }
        if (deg[1] != 0.0) { double a = Math.toRadians(deg[1]), c = Math.cos(a), s = Math.sin(a), nx = x * c + z * s; z = -x * s + z * c; x = nx; }
        if (deg[2] != 0.0) { double a = Math.toRadians(deg[2]), c = Math.cos(a), s = Math.sin(a), nx = x * c - y * s; y = x * s + y * c; x = nx; }
        return new double[]{x, y, z};
    }

    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] norm(double[] v) { double l = Math.hypot(v[0], Math.hypot(v[1], v[2])); return new double[]{v[0] / l, v[1] / l, v[2] / l}; }
}
