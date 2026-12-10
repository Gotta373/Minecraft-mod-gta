import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Procedural high-detail 3D model + 256x256 shaded texture + 64x64 item sprite generator
 * for the Maniac City 6x4 Fuel Tanker Truck ("fuel_tanker" / "Бензовоз").
 */
public class BuildFuelTanker {
    static final int TEX_W = 256, TEX_H = 256;
    static final String[] SIDES = {"north", "south", "east", "west", "up", "down"};

    record UvRect(double u0, double v0, double u1, double v1) {
        static UvRect px(double x0, double y0, double x1, double y1) {
            return new UvRect((x0 + 0.25) / TEX_W, (y0 + 0.25) / TEX_H, (x1 - 0.25) / TEX_W, (y1 - 0.25) / TEX_H);
        }
        static UvRect exact(double x0, double y0, double x1, double y1) {
            return new UvRect(x0 / TEX_W, y0 / TEX_H, x1 / TEX_W, y1 / TEX_H);
        }
    }

    static final class Cube {
        final String part;
        final int emit;
        final double[] f, to, o, r;
        final UvRect[] uvs = new UvRect[6];

        Cube(String part, int emit, double[] f, double[] to, double[] o, double[] r, UvRect all) {
            this.part = part;
            this.emit = emit;
            this.f = f;
            this.to = to;
            this.o = o;
            this.r = r;
            for (int i = 0; i < 6; i++) uvs[i] = all;
        }

        Cube north(UvRect uv) { uvs[0] = uv; return this; }
        Cube south(UvRect uv) { uvs[1] = uv; return this; }
        Cube east(UvRect uv)  { uvs[2] = uv; return this; }
        Cube west(UvRect uv)  { uvs[3] = uv; return this; }
        Cube up(UvRect uv)    { uvs[4] = uv; return this; }
        Cube down(UvRect uv)  { uvs[5] = uv; return this; }
    }

    static final UvRect UV_CAB_ORANGE     = UvRect.px(0, 0, 48, 48);
    static final UvRect UV_CAB_ROOF       = UvRect.px(48, 0, 96, 48);
    static final UvRect UV_CAB_DOOR_L     = UvRect.px(0, 48, 48, 96);
    static final UvRect UV_CAB_DOOR_R     = UvRect.px(48, 48, 96, 96);
    static final UvRect UV_GRILLE         = UvRect.px(96, 0, 160, 40);
    static final UvRect UV_CHARCOAL       = UvRect.px(160, 0, 192, 32);
    static final UvRect UV_CHASSIS        = UvRect.px(192, 0, 224, 32);
    static final UvRect UV_CHROME         = UvRect.px(224, 0, 256, 32);
    static final UvRect UV_ALU_STEP       = UvRect.px(160, 32, 208, 64);
    static final UvRect UV_EXHAUST_MESH   = UvRect.px(208, 32, 232, 80);
    static final UvRect UV_RUBBER_DARK    = UvRect.px(232, 32, 256, 56);
    static final UvRect UV_TIRE_TREAD     = UvRect.px(96, 40, 128, 72);
    static final UvRect UV_WHEEL_RIM      = UvRect.px(128, 40, 160, 72);
    static final UvRect UV_HEADLIGHT      = UvRect.px(96, 72, 120, 88);
    static final UvRect UV_AMBER_LIGHT    = UvRect.px(120, 72, 136, 88);
    static final UvRect UV_TAILLIGHT      = UvRect.px(136, 72, 168, 88);
    static final UvRect UV_GLASS          = UvRect.px(168, 64, 208, 96);
    static final UvRect UV_INTERIOR_DARK  = UvRect.px(208, 80, 232, 96);
    static final UvRect UV_SEAT_FABRIC    = UvRect.px(232, 56, 256, 80);
    static final UvRect UV_DASH_GAUGES    = UvRect.px(232, 80, 256, 96);

    static final UvRect UV_TANK_STEEL     = UvRect.px(0, 96, 128, 128);
    static final UvRect UV_TANK_SIDE_L    = UvRect.exact(4, 136, 124, 167);
    static final UvRect UV_TANK_SIDE_R    = UvRect.exact(132, 136, 252, 167);
    static final UvRect UV_TANK_REAR      = UvRect.exact(0, 176, 64, 224);
    static final UvRect UV_TANK_FRONT     = UvRect.exact(64, 176, 128, 224);
    static final UvRect UV_BAFFLE_RING    = UvRect.px(128, 96, 168, 128);
    static final UvRect UV_ADR_PLATE      = UvRect.exact(128, 176, 168, 204);
    static final UvRect UV_FLAME_PLACARD  = UvRect.exact(168, 176, 200, 208);
    static final UvRect UV_CHEVRON_BAR    = UvRect.exact(128, 208, 224, 224);
    static final UvRect UV_PLATE_NUM      = UvRect.exact(200, 176, 248, 192);
    static final UvRect UV_BRASS          = UvRect.px(200, 192, 224, 208);
    static final UvRect UV_RED_SAFETY     = UvRect.px(224, 192, 248, 208);
    static final UvRect UV_YELLOW_CHOCK   = UvRect.px(224, 208, 248, 224);
    static final UvRect UV_HOSE_CABINET   = UvRect.exact(0, 224, 64, 256);
    static final UvRect UV_DIESEL_TANK    = UvRect.exact(64, 224, 128, 256);

    final List<Cube> cubes = new ArrayList<>();
    final double[][] wheelPivots = {
        {-14.6, 7.5, -34.5},
        { 14.6, 7.5, -34.5},
        {-13.8, 7.5,  19.5},
        { 13.8, 7.5,  19.5},
        {-13.8, 7.5,  37.5},
        { 13.8, 7.5,  37.5}
    };

    Cube box(String part, int emit, double x0, double y0, double z0, double x1, double y1, double z1, UvRect uv) {
        double[] f = {Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1)};
        double[] to = {Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)};
        double[] o = {(f[0] + to[0]) * 0.5, (f[1] + to[1]) * 0.5, (f[2] + to[2]) * 0.5};
        Cube c = new Cube(part, emit, f, to, o, new double[]{0, 0, 0}, uv);
        cubes.add(c);
        return c;
    }

    Cube rotBox(String part, int emit, double x0, double y0, double z0, double x1, double y1, double z1,
                double ox, double oy, double oz, double rx, double ry, double rz, UvRect uv) {
        double[] f = {Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1)};
        double[] to = {Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)};
        Cube c = new Cube(part, emit, f, to, new double[]{ox, oy, oz}, new double[]{rx, ry, rz}, uv);
        cubes.add(c);
        return c;
    }

    void buildGeometry() {
        buildWheels();
        buildChassisAndUnderbody();
        buildCabExterior();
        buildCabInterior();
        buildEllipticalCistern();
    }

    void buildWheels() {
        String[] names = {"wheel_fl", "wheel_fr", "wheel_rl", "wheel_rr", "wheel_rl2", "wheel_rr2"};
        double radius = 7.5;
        int segs = 12;
        double chord = 2.0 * radius * Math.tan(Math.PI / segs);

        for (int i = 0; i < 6; i++) {
            String p = names[i];
            double cx = wheelPivots[i][0], cy = wheelPivots[i][1], cz = wheelPivots[i][2];
            boolean left = cx < 0;
            boolean front = i < 2;

            if (front) {
                double x0 = cx - 2.3, x1 = cx + 2.3;
                for (int s = 0; s < segs / 2; s++) {
                    double ang = s * (180.0 / segs);
                    rotBox(p, 0, x0, cy - radius, cz - chord * 0.52, x1, cy + radius, cz + chord * 0.52,
                        cx, cy, cz, ang, 0, 0, UV_TIRE_TREAD)
                        .east(UV_RUBBER_DARK).west(UV_RUBBER_DARK);
                }
                double rimR = 4.4;
                for (int s = 0; s < 3; s++) {
                    rotBox(p, 0, cx - 2.45, cy - rimR, cz - rimR * 0.58, cx + 2.45, cy + rimR, cz + rimR * 0.58,
                        cx, cy, cz, s * 60.0, 0, 0, UV_WHEEL_RIM);
                }
                double hubOut = left ? cx - 2.75 : cx + 1.2;
                double hubIn  = left ? cx - 1.2  : cx + 2.75;
                box(p, 0, hubOut, cy - 1.9, cz - 1.9, hubIn, cy + 1.9, cz + 1.9, UV_CHROME);
            } else {
                double[][] bands = left
                    ? new double[][]{{cx - 3.3, cx - 0.4}, {cx + 0.3, cx + 3.2}}
                    : new double[][]{{cx + 0.4, cx + 3.3}, {cx - 3.2, cx - 0.3}};
                for (double[] b : bands) {
                    for (int s = 0; s < segs / 2; s++) {
                        double ang = s * (180.0 / segs);
                        rotBox(p, 0, b[0], cy - radius, cz - chord * 0.52, b[1], cy + radius, cz + chord * 0.52,
                            cx, cy, cz, ang, 0, 0, UV_TIRE_TREAD)
                            .east(UV_RUBBER_DARK).west(UV_RUBBER_DARK);
                    }
                }
                double rimR = 4.3;
                for (int s = 0; s < 3; s++) {
                    rotBox(p, 0, cx - 3.4, cy - rimR, cz - rimR * 0.58, cx + 3.4, cy + rimR, cz + rimR * 0.58,
                        cx, cy, cz, s * 60.0, 0, 0, UV_WHEEL_RIM);
                }
                double h0 = left ? cx - 3.7 : cx + 1.8;
                double h1 = left ? cx - 1.8 : cx + 3.7;
                box(p, 0, h0, cy - 2.1, cz - 2.1, h1, cy + 2.1, cz + 2.1, UV_CHARCOAL);
                double c0 = left ? cx - 3.85 : cx + 3.5;
                double c1 = left ? cx - 3.5  : cx + 3.85;
                box(p, 0, c0, cy - 1.2, cz - 1.2, c1, cy + 1.2, cz + 1.2, UV_CHROME);
            }
        }
    }

    void buildChassisAndUnderbody() {
        box("body", 0, -7.2, 7.8, -49.5, -5.2, 12.2, 54.0, UV_CHASSIS);
        box("body", 0,  5.2, 7.8, -49.5,  7.2, 12.2, 54.0, UV_CHASSIS);

        for (double z : new double[]{-46.0, -34.5, -16.0, -2.0, 12.0, 28.5, 46.0, 53.0}) {
            box("body", 0, -5.2, 8.4, z - 1.2, 5.2, 11.6, z + 1.2, UV_CHASSIS);
        }
        box("body", 0, -13.0, 6.8, -35.3, 13.0, 8.2, -33.7, UV_CHASSIS);
        box("body", 0, -11.5, 6.6,  18.5, 11.5, 8.5,  20.5, UV_CHASSIS);
        box("body", 0, -11.5, 6.6,  36.5, 11.5, 8.5,  38.5, UV_CHASSIS);
        box("body", 0, -2.6, 5.6, 17.6, 2.6, 9.6, 21.4, UV_CHASSIS);
        box("body", 0, -2.6, 5.6, 35.6, 2.6, 9.6, 39.4, UV_CHASSIS);
        box("body", 0, -1.0, 7.2, -28.0, 1.0, 8.8, 37.5, UV_CHARCOAL);
        for (double sx : new double[]{-8.4, 8.4}) {
            box("body", 0, sx - 0.8, 7.2, 16.5, sx + 0.8, 9.4, 40.5, UV_CHARCOAL);
        }

        box("body", 0, 7.4, 6.2, -12.5, 16.2, 13.4, 1.5, UV_DIESEL_TANK)
            .north(UV_TANK_STEEL).south(UV_TANK_STEEL).up(UV_TANK_STEEL);
        for (double sz : new double[]{-10.0, -5.5, -1.0}) {
            box("body", 0, 7.3, 6.0, sz - 0.45, 16.4, 13.6, sz + 0.45, UV_CHARCOAL);
        }
        box("body", 0, 13.2, 13.4, -10.8, 15.0, 14.4, -9.0, UV_CHROME);

        box("body", 0, 7.5, 6.0, 3.0, 16.5, 13.6, 12.8, UV_CHARCOAL)
            .east(UV_HOSE_CABINET);
        box("body", 0, 16.5, 9.2, 6.8, 16.9, 10.2, 9.0, UV_CHROME);

        box("body", 0, -16.0, 7.6, -12.5, -7.5, 13.4, -4.5, UV_CHARCOAL).up(UV_ALU_STEP);
        box("body", 0, -15.4, 5.2, -12.0, -11.8, 7.5, -5.0, UV_RED_SAFETY);
        box("body", 0, -11.4, 5.2, -12.0, -7.8,  7.5, -5.0, UV_CHARCOAL);

        box("body", 0, -16.5, 6.0, -2.5, -7.5, 13.6, 8.8, UV_CHARCOAL)
            .west(UV_HOSE_CABINET);
        box("body", 0, -16.9, 9.2, 2.0, -16.5, 10.2, 4.2, UV_CHROME);
        box("body", 0, -15.6, 6.2, 9.6, -12.8, 13.2, 12.4, UV_RED_SAFETY);
        box("body", 0, -14.8, 13.2, 10.4, -13.6, 14.3, 11.6, UV_BRASS);
        box("body", 0, -12.2, 6.5, 9.6, -9.2, 9.8, 12.6, UV_YELLOW_CHOCK);

        for (int side : new int[]{-1, 1}) {
            double xIn = side < 0 ? -17.2 : 9.8;
            double xOut = side < 0 ? -9.8 : 17.2;
            box("body", 0, xIn, 15.6, 11.8, xOut, 16.6, 45.5, UV_CHARCOAL).up(UV_ALU_STEP);
            rotBox("body", 0, xIn, 11.0, 10.8, xOut, 16.2, 12.0, (xIn + xOut) * 0.5, 16.0, 11.5, -24, 0, 0, UV_CHARCOAL);
            rotBox("body", 0, xIn, 10.5, 45.2, xOut, 16.2, 46.4, (xIn + xOut) * 0.5, 16.0, 45.6,  20, 0, 0, UV_CHARCOAL);
            box("body", 0, xIn + 0.2, 3.2, 46.2, xOut - 0.2, 11.2, 46.9, UV_RUBBER_DARK);
            box("body", 0, xIn + 0.6, 3.5, 46.85, xOut - 0.6, 4.5, 47.05, UV_CHROME);
        }

        for (int side : new int[]{-1, 1}) {
            double x0 = side < 0 ? -16.8 : 16.2;
            double x1 = side < 0 ? -16.2 : 16.8;
            box("body", 0, x0, 8.2, -12.8, x1, 9.3, 11.4, UV_CHROME);
            box("body", 0, x0, 10.8, -12.8, x1, 11.9, 11.4, UV_CHROME);
        }

        box("body", 0, -16.8, 6.2, 52.8, 16.8, 10.2, 55.2, UV_CHARCOAL)
            .south(UV_CHEVRON_BAR);
        box("body", 1, -16.4, 10.5, 53.0, -9.8, 13.3, 55.0, UV_CHARCOAL).south(UV_TAILLIGHT);
        box("body", 1,   9.8, 10.5, 53.0, 16.4, 13.3, 55.0, UV_CHARCOAL).south(UV_TAILLIGHT);
        box("body", 0, -4.5, 10.6, 53.2, 4.5, 12.8, 54.9, UV_CHARCOAL).south(UV_PLATE_NUM);
        box("body", 0, -6.5, 10.4, 49.0, 6.5, 14.6, 53.2, UV_CHARCOAL);
        for (double vx : new double[]{-4.0, 0.0, 4.0}) {
            box("body", 0, vx - 1.1, 11.0, 52.8, vx + 1.1, 13.2, 54.4, UV_BRASS);
        }
    }

    void buildCabExterior() {
        box("body", 0, -17.0, 4.6, -51.6, 17.0, 13.2, -47.2, UV_CHARCOAL);
        box("body", 0, -17.4, 5.0, -50.4, -16.6, 13.0, -44.0, UV_CHARCOAL);
        box("body", 0,  16.6, 5.0, -50.4,  17.4, 13.0, -44.0, UV_CHARCOAL);
        box("body", 1, -16.4, 7.6, -51.9, -10.4, 11.6, -51.2, UV_CHARCOAL).north(UV_HEADLIGHT);
        box("body", 1,  10.4, 7.6, -51.9,  16.4, 11.6, -51.2, UV_CHARCOAL).north(UV_HEADLIGHT);
        box("body", 1, -17.5, 8.0, -51.5, -16.2, 11.2, -49.2, UV_AMBER_LIGHT);
        box("body", 1,  16.2, 8.0, -51.5,  17.5, 11.2, -49.2, UV_AMBER_LIGHT);
        box("body", 0, -9.2, 5.4, -51.85, 9.2, 7.4, -51.3, UV_ALU_STEP);
        box("body", 0, -4.8, 7.8, -51.95, 4.8, 10.2, -51.4, UV_CHARCOAL).north(UV_PLATE_NUM);
        box("body", 0, -8.5, 5.2, -52.2, -7.2, 6.8, -51.4, UV_RED_SAFETY);
        box("body", 0,  7.2, 5.2, -52.2,  8.5, 6.8, -51.4, UV_RED_SAFETY);
        box("body", 0, -16.4, 11.8, -48.5, 16.4, 13.4, -15.0, UV_CHARCOAL);
        for (int s : new int[]{-1, 1}) {
            double xOut = s < 0 ? -17.3 : 14.5, xIn = s < 0 ? -14.5 : 17.3;
            box("body", 0, xOut, 6.2, -47.2, xIn, 7.2, -41.8, UV_ALU_STEP);
            box("body", 0, xOut, 9.8, -47.2, xIn, 10.8, -41.8, UV_ALU_STEP);
            box("body", 0, xOut - s * 0.2, 15.2, -41.2, xIn, 17.2, -27.5, UV_CHARCOAL);
            rotBox("body", 0, xOut, 11.0, -42.0, xIn, 16.0, -40.6, (xOut + xIn) * 0.5, 15.8, -41.2, 22, 0, 0, UV_CHARCOAL);
            rotBox("body", 0, xOut, 10.5, -28.2, xIn, 16.0, -26.8, (xOut + xIn) * 0.5, 15.8, -27.5, -22, 0, 0, UV_CHARCOAL);
            box("body", 0, xOut + 0.2, 3.6, -26.9, xIn - 0.2, 10.8, -26.2, UV_RUBBER_DARK);
        }
        box("body", 0, -16.6, 13.2, -51.0, 16.6, 22.8, -47.5, UV_CAB_ORANGE).north(UV_CAB_ORANGE);
        box("body", 0, -12.6, 13.8, -51.35, 12.6, 21.6, -50.6, UV_CHARCOAL).north(UV_GRILLE);
        box("body", 0, -12.2, 20.4, -51.55, 12.2, 21.2, -51.1, UV_CHROME);
        box("body", 0, -1.8, 19.6, -51.65, 1.8, 21.6, -51.15, UV_CHROME);
        rotBox("body", 0, -17.0, 13.4, -51.1, -15.2, 22.6, -48.5, -16.6, 18.0, -50.8, 0, 22, 0, UV_CAB_ORANGE);
        rotBox("body", 0,  15.2, 13.4, -51.1,  17.0, 22.6, -48.5,  16.6, 18.0, -50.8, 0, -22, 0, UV_CAB_ORANGE);
        box("body", 0, -16.8, 13.4, -48.0, -15.3, 22.8, -18.5, UV_CAB_ORANGE).west(UV_CAB_DOOR_L).east(UV_INTERIOR_DARK);
        box("body", 0,  15.3, 13.4, -48.0,  16.8, 22.8, -18.5, UV_CAB_ORANGE).east(UV_CAB_DOOR_R).west(UV_INTERIOR_DARK);
        box("body", 0, -17.2, 18.4, -26.5, -16.7, 19.3, -23.5, UV_CHROME);
        box("body", 0,  16.7, 18.4, -26.5,  17.2, 19.3, -23.5, UV_CHROME);
        box("body", 0, -17.3, 14.5, -20.2, -16.8, 25.5, -19.5, UV_CHROME);
        box("body", 0,  16.8, 14.5, -20.2,  17.3, 25.5, -19.5, UV_CHROME);
        box("body", 0, -16.8, 13.4, -18.8, -15.2, 37.0, -15.0, UV_CAB_ORANGE).east(UV_INTERIOR_DARK);
        box("body", 0,  15.2, 13.4, -18.8,  16.8, 37.0, -15.0, UV_CAB_ORANGE).west(UV_INTERIOR_DARK);
        box("body", 0, -15.4, 13.4, -16.4, 15.4, 26.5, -15.0, UV_CAB_ORANGE).north(UV_INTERIOR_DARK);
        box("body", 0, -15.4, 32.5, -16.4, 15.4, 37.0, -15.0, UV_CAB_ORANGE).north(UV_INTERIOR_DARK);
        box("body", 0, -15.4, 26.5, -16.4, -7.5, 32.5, -15.0, UV_CAB_ORANGE).north(UV_INTERIOR_DARK);
        box("body", 0,   7.5, 26.5, -16.4, 15.4, 32.5, -15.0, UV_CAB_ORANGE).north(UV_INTERIOR_DARK);
        box("glass", 0, -7.5, 26.5, -16.0, 7.5, 32.5, -15.4, UV_GLASS);
        rotBox("body", 0, -16.7, 22.4, -50.6, -14.8, 37.0, -48.8, -15.8, 22.6, -50.2, -15.0, 0, 0, UV_CAB_ORANGE);
        rotBox("body", 0,  14.8, 22.4, -50.6,  16.7, 37.0, -48.8,  15.8, 22.6, -50.2, -15.0, 0, 0, UV_CAB_ORANGE);
        box("body", 0, -12.5, 22.7, -51.1, -2.5, 23.3, -50.5, UV_CHARCOAL);
        box("body", 0,   1.5, 22.7, -51.1, 11.5, 23.3, -50.5, UV_CHARCOAL);
        rotBox("glass", 0, -14.8, 22.6, -50.2, 14.8, 36.4, -49.5, 0.0, 22.6, -50.0, -15.0, 0, 0, UV_GLASS);
        box("body", 0, -16.7, 35.6, -46.8, -15.3, 37.2, -18.5, UV_CAB_ORANGE);
        box("body", 0,  15.3, 35.6, -46.8,  16.7, 37.2, -18.5, UV_CAB_ORANGE);
        box("body", 0, -16.5, 22.8, -42.2, -15.6, 35.8, -41.3, UV_CHARCOAL);
        box("body", 0,  15.6, 22.8, -42.2,  16.5, 35.8, -41.3, UV_CHARCOAL);
        box("glass", 0, -16.25, 22.8, -47.2, -15.75, 35.6, -18.8, UV_GLASS);
        box("glass", 0,  15.75, 22.8, -47.2,  16.25, 35.6, -18.8, UV_GLASS);
        box("body", 0, -16.4, 36.8, -46.8, 16.4, 38.6, -15.0, UV_CAB_ROOF).up(UV_CAB_ROOF).down(UV_INTERIOR_DARK);
        box("body", 0, -14.2, 38.6, -44.0, 14.2, 39.5, -16.0, UV_CAB_ROOF);
        rotBox("body", 0, -16.2, 35.8, -50.4, 16.2, 37.8, -46.8, 0.0, 37.2, -47.0, 14.0, 0, 0, UV_CHARCOAL);
        for (double mx : new double[]{-12.8, -6.4, 0.0, 6.4, 12.8}) box("body", 1, mx - 1.1, 37.9, -47.6, mx + 1.1, 38.9, -46.4, UV_AMBER_LIGHT);
        for (double hx : new double[]{-11.5, 11.5}) {
            box("body", 0, hx - 0.8, 38.6, -39.5, hx + 0.8, 40.2, -31.0, UV_CHROME);
            box("body", 0, hx - 1.2, 38.9, -41.0, hx + 1.2, 40.6, -39.5, UV_CHROME);
        }
        box("body", 0, -5.5, 39.5, -33.5, 5.5, 40.1, -24.5, UV_CHARCOAL);
        for (int s : new int[]{-1, 1}) {
            double xCab = s * 16.6, xOut = s * 20.2;
            box("body", 0, Math.min(xCab, xOut), 33.8, -44.8, Math.max(xCab, xOut), 34.5, -44.0, UV_CHARCOAL);
            box("body", 0, Math.min(xCab, xOut), 23.6, -44.8, Math.max(xCab, xOut), 24.3, -44.0, UV_CHARCOAL);
            box("body", 0, xOut - 0.35, 23.6, -44.8, xOut + 0.35, 34.5, -44.0, UV_CHARCOAL);
            box("body", 0, xOut - 1.1, 26.8, -45.5, xOut + 1.1, 34.2, -43.5, UV_CHARCOAL).south(UV_CHROME);
            box("body", 0, xOut - 1.0, 23.8, -45.4, xOut + 1.0, 26.3, -43.6, UV_CHARCOAL).south(UV_CHROME);
        }
        box("body", 0, -15.2, 11.0, -14.6, -12.6, 16.0, -12.2, UV_CHARCOAL);
        box("body", 0, -15.0, 16.0, -14.5, -12.4, 38.5, -12.1, UV_EXHAUST_MESH);
        box("body", 0, -14.4, 38.5, -13.9, -13.0, 41.8, -12.5, UV_CHROME);
        rotBox("body", 0, -14.5, 41.4, -13.8, -12.9, 42.6, -11.4, -13.7, 41.6, -13.2, -28.0, 0, 0, UV_CHROME);
        box("body", 0, 11.8, 16.0, -14.6, 15.2, 35.5, -12.2, UV_CHARCOAL);
        box("body", 0, 11.2, 35.5, -15.0, 15.8, 38.2, -11.8, UV_CHARCOAL);
    }

    void buildCabInterior() {
        box("body", 0, -15.2, 18.0, -49.2, 15.2, 22.8, -42.8, UV_INTERIOR_DARK);
        box("body", 1, -11.8, 22.8, -47.8, -3.2, 25.2, -44.2, UV_INTERIOR_DARK).south(UV_DASH_GAUGES);
        box("body", 0, -2.5, 19.2, -47.5, 4.0, 24.2, -42.2, UV_CHARCOAL).south(UV_DASH_GAUGES);
        rotBox("body", 0, -8.2, 18.5, -44.5, -6.6, 24.4, -42.9, -7.4, 21.0, -43.7, 32.0, 0, 0, UV_CHARCOAL);
        rotBox("body", 0, -10.6, 24.0, -43.6, -4.2, 24.8, -37.2, -7.4, 24.4, -40.4, 26.0, 0, 0, UV_CHARCOAL);
        box("body", 0, -1.6, 13.4, -36.5, 0.8, 16.0, -34.0, UV_RUBBER_DARK);
        rotBox("body", 0, -0.8, 15.8, -35.6, 0.0, 21.4, -34.8, -0.4, 16.0, -35.2, -10.0, 0, 0, UV_CHARCOAL);
        box("body", 0, -1.1, 21.0, -36.2, 0.3, 22.4, -34.8, UV_CHROME);
        for (double sx : new double[]{-7.4, 7.4}) {
            box("body", 0, sx - 3.6, 13.4, -35.5, sx + 3.6, 16.4, -28.5, UV_RUBBER_DARK);
            box("body", 0, sx - 4.6, 16.4, -36.8, sx + 4.6, 18.8, -26.8, UV_SEAT_FABRIC);
            rotBox("body", 0, sx - 4.5, 18.4, -29.2, sx + 4.5, 30.2, -26.4, sx, 18.6, -27.8, -8.0, 0, 0, UV_SEAT_FABRIC);
            rotBox("body", 0, sx - 3.0, 29.8, -29.6, sx + 3.0, 33.8, -27.2, sx, 30.0, -28.4, -6.0, 0, 0, UV_CHARCOAL);
        }
    }

    void buildEllipticalCistern() {
        double cy = 26.6, rx = 16.5, ry = 12.2, zFront = -10.8, zRear = 52.2;
        box("body", 0, -8.2, 12.2, -10.5, -5.0, 15.2, 51.5, UV_CHARCOAL);
        box("body", 0,  5.0, 12.2, -10.5,  8.2, 15.2, 51.5, UV_CHARCOAL);
        double[] ringZ = {-6.5, 10.5, 27.5, 44.5};
        for (double rz : ringZ) {
            box("body", 0, -13.2, 12.2, rz - 1.4, 13.2, 16.8, rz + 1.4, UV_CHARCOAL);
            box("body", 0, -15.4, 15.2, rz - 1.2, 15.4, 20.5, rz + 1.2, UV_CHARCOAL);
        }
        for (int i = 0; i < 16; i++) {
            double a0 = (2.0 * Math.PI * i) / 16.0, a1 = (2.0 * Math.PI * (i + 1)) / 16.0, am = 0.5 * (a0 + a1);
            double x0 = rx * Math.cos(a0), y0 = cy + ry * Math.sin(a0);
            double x1 = rx * Math.cos(a1), y1 = cy + ry * Math.sin(a1);
            double mx = 0.5 * (x0 + x1), my = 0.5 * (y0 + y1), segW = Math.hypot(x1 - x0, y1 - y0) + 0.35;
            double degZ = Math.toDegrees(Math.atan2(-(Math.cos(am) / rx), Math.sin(am) / ry));
            rotBox("body", 0, mx - segW * 0.5, my - 1.9, zFront, mx + segW * 0.5, my, zRear, mx, my, (zFront + zRear) * 0.5, 0, 0, degZ, UV_TANK_STEEL);
            for (double rz : ringZ) rotBox("body", 0, mx - segW * 0.52, my - 0.4, rz - 0.85, mx + segW * 0.52, my + 0.65, rz + 0.85, mx, my, rz, 0, 0, degZ, UV_BAFFLE_RING);
        }
        for (int tier = 0; tier < 3; tier++) {
            double sc = 1.0 - tier * 0.16;
            double zf0 = zFront - 0.55 * (tier + 1), zf1 = zFront + 0.4 - 0.45 * tier;
            double zr0 = zRear - 0.4 + 0.45 * tier, zr1 = zRear + 0.55 * (tier + 1);
            for (int k = 0; k < 8; k++) {
                double yA = -ry * sc * Math.cos(k * Math.PI / 8.0), yB = -ry * sc * Math.cos((k + 1) * Math.PI / 8.0);
                double wHalf = rx * sc * Math.sin((k + 0.5) * Math.PI / 8.0);
                box("body", 0, -wHalf, cy + yA - 0.15, zf0, wHalf, cy + yB + 0.15, zf1, UV_TANK_STEEL).north(UV_TANK_FRONT);
                box("body", 0, -wHalf, cy + yA - 0.15, zr0, wHalf, cy + yB + 0.15, zr1, UV_TANK_STEEL).south(UV_TANK_REAR);
            }
        }
        box("body", 0, -6.8, cy - 2.6, zRear + 1.65, -1.6, cy + 1.4, zRear + 2.05, UV_CHARCOAL).south(UV_ADR_PLATE);
        box("body", 0,  1.8, cy - 2.8, zRear + 1.65,  6.6, cy + 2.0, zRear + 2.05, UV_CHARCOAL).south(UV_FLAME_PLACARD);
        box("body", 1, -11.4, cy + 7.2, zRear + 0.55, -9.2, cy + 8.5, zRear + 1.0, UV_RED_SAFETY);
        box("body", 1,   9.2, cy + 7.2, zRear + 0.55, 11.4, cy + 8.5, zRear + 1.0, UV_RED_SAFETY);
        box("body", 0, -16.85, cy - 4.2, zFront + 2.0, -16.25, cy + 4.2, zRear - 2.0, UV_TANK_STEEL).west(UV_TANK_SIDE_L);
        box("body", 0,  16.25, cy - 4.2, zFront + 2.0,  16.85, cy + 4.2, zRear - 2.0, UV_TANK_STEEL).east(UV_TANK_SIDE_R);
        box("body", 0, -17.15, cy - 2.6, 33.5, -16.75, cy + 1.2, 38.5, UV_CHARCOAL).west(UV_ADR_PLATE);
        box("body", 0, -17.15, cy - 2.8, 39.2, -16.75, cy + 1.8, 43.8, UV_CHARCOAL).west(UV_FLAME_PLACARD);
        box("body", 0,  16.75, cy - 2.6, 39.0,  17.15, cy + 1.2, 44.0, UV_CHARCOAL).east(UV_ADR_PLATE);
        box("body", 0,  16.75, cy - 2.8, 33.6,  17.15, cy + 1.8, 38.2, UV_CHARCOAL).east(UV_FLAME_PLACARD);
        for (double mz : new double[]{-4.0, 14.0, 32.0, 48.5}) {
            box("body", 1, -16.9, 16.8, mz - 0.8, -16.3, 17.8, mz + 0.8, UV_AMBER_LIGHT);
            box("body", 1,  16.3, 16.8, mz - 0.8,  16.9, 17.8, mz + 0.8, UV_AMBER_LIGHT);
        }
        box("body", 0, -16.2, 17.4, -9.5, -13.6, 20.0, 50.8, UV_CHROME).north(UV_BRASS).south(UV_BRASS);
        box("body", 0,  13.6, 17.4, -9.5,  16.2, 20.0, 50.8, UV_CHROME).north(UV_BRASS).south(UV_BRASS);
        box("body", 0, -7.8, 38.0, zFront + 1.0, -6.6, 40.2, zRear - 1.0, UV_TANK_STEEL);
        box("body", 0,  6.6, 38.0, zFront + 1.0,  7.8, 40.2, zRear - 1.0, UV_TANK_STEEL);
        box("body", 0, 1.6, 38.7, zFront + 1.5, 6.4, 39.5, zRear + 0.5, UV_ALU_STEP);
        box("body", 0, -7.5, 41.8, zFront + 2.0, -6.9, 42.4, zRear - 1.5, UV_CHROME);
        for (double pz : new double[]{-8.0, 6.0, 20.0, 34.0, 49.0}) box("body", 0, -7.5, 40.0, pz - 0.3, -6.9, 42.2, pz + 0.3, UV_CHROME);
        for (double dz : new double[]{1.5, 20.5, 39.5}) {
            box("body", 0, -5.2, 38.6, dz - 3.0, 0.8, 40.2, dz + 3.0, UV_CHARCOAL);
            box("body", 0, -4.4, 40.2, dz - 2.2, 0.0, 41.2, dz + 2.2, UV_CHROME);
            box("body", 0, -2.8, 41.2, dz - 0.6, -1.6, 42.1, dz + 0.6, UV_BRASS);
        }
        box("body", 0, 1.8, 13.5, 54.0, 2.5, 41.2, 54.8, UV_CHROME);
        box("body", 0, 5.7, 13.5, 54.0, 6.4, 41.2, 54.8, UV_CHROME);
        for (double ly : new double[]{16.0, 27.0, 38.0}) {
            box("body", 0, 1.8, ly - 0.35, 52.0, 2.5, ly + 0.35, 54.2, UV_CHARCOAL);
            box("body", 0, 5.7, ly - 0.35, 52.0, 6.4, ly + 0.35, 54.2, UV_CHARCOAL);
        }
        for (double ryRung = 15.5; ryRung <= 39.5; ryRung += 4.0) box("body", 0, 2.5, ryRung - 0.3, 54.1, 5.7, ryRung + 0.3, 54.7, UV_ALU_STEP);
    }

    String toJson() {
        StringBuilder sb = new StringBuilder(160_000);
        sb.append("{\"wheels\":[");
        for (int i = 0; i < wheelPivots.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vec3Json(wheelPivots[i]));
        }
        sb.append("],\"authoredWheelPivots\":true,\"cubes\":[");
        for (int i = 0; i < cubes.size(); i++) {
            if (i > 0) sb.append(',');
            Cube c = cubes.get(i);
            sb.append("{\"p\":\"").append(c.part).append("\",\"e\":").append(c.emit)
              .append(",\"f\":").append(vec3Json(c.f)).append(",\"to\":").append(vec3Json(c.to))
              .append(",\"o\":").append(vec3Json(c.o)).append(",\"r\":").append(vec3Json(c.r)).append(",\"uv\":{");
            for (int s = 0; s < 6; s++) {
                if (s > 0) sb.append(',');
                UvRect u = c.uvs[s];
                sb.append('"').append(SIDES[s]).append("\":[").append(fmt(u.u0)).append(',').append(fmt(u.v0))
                  .append(',').append(fmt(u.u1)).append(',').append(fmt(u.v1)).append(']');
            }
            sb.append("}}");
        }
        return sb.append("]}").toString();
    }

    static String vec3Json(double[] v) { return "[" + fmt(v[0]) + "," + fmt(v[1]) + "," + fmt(v[2]) + "]"; }
    static String fmt(double x) {
        double r = Math.rint(x * 1e5) / 1e5;
        if (r == (long) r) return Long.toString((long) r) + ".0";
        return String.format(Locale.ROOT, "%.5f", r).replaceAll("0+$", "").replaceAll("\\.$", ".0");
    }

    public static void main(String[] args) throws Exception {
        BuildFuelTanker gen = new BuildFuelTanker();
        gen.buildGeometry();
        BufferedImage atlas = TankerAtlas.paint();
        Path assets = Path.of("src/main/resources/assets/maniaccity");
        Files.createDirectories(assets.resolve("models/bbcar"));
        Files.createDirectories(assets.resolve("textures/entity/car"));
        Files.createDirectories(assets.resolve("textures/item"));
        Files.createDirectories(assets.resolve("models/item"));
        Files.writeString(assets.resolve("models/bbcar/fuel_tanker.json"), gen.toJson(), StandardCharsets.UTF_8);
        ImageIO.write(atlas, "PNG", assets.resolve("textures/entity/car/bb_fuel_tanker.png").toFile());
        BufferedImage icon = TankerRender.renderOrtho(gen, atlas, new double[]{-0.88, 0.46, -0.61}, 64, 64, 0.94, null);
        ImageIO.write(icon, "PNG", assets.resolve("textures/item/car_fuel_tanker.png").toFile());
        Files.writeString(assets.resolve("models/item/car_fuel_tanker.json"),
            "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": { \"layer0\": \"maniaccity:item/car_fuel_tanker\" }\n}\n", StandardCharsets.UTF_8);
        if (args.length > 0) TankerRender.writeSheet(gen, atlas, new File(args[0]));
        System.out.println("Generated fuel_tanker: " + gen.cubes.size() + " cubes.");
    }
}
