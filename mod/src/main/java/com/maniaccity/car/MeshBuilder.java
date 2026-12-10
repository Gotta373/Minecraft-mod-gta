package com.maniaccity.car;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Procedural car modelling kit. Units are blocks, car space is x = left, y = up, z = forward (see {@link CarMesh}).
 *
 * <pre>
 * MeshBuilder b = new MeshBuilder();
 * Loft tub = b.loft(new float[][]{{z, halfWidthBottom, halfWidthTop, yBottom, yTop}, ...}).top(Mat.PAINT).done();
 * b.cabin(stations, new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).pillar(-0.2f, 0.12f));
 * b.wheels(tub, zFront, zRear, ...);
 * b.interior(seats, ...);
 * </pre>
 * Faces use materials from {@link Mat}. Glass goes to its own translucent pass automatically.
 */
public final class MeshBuilder {
    /** Roles of the cabin top faces: sloping glass in a frame, painted roof, plain painted top. */
    public static final int SLOPE = 0, ROOF = 1, SOLID = 2;

    private final CarMesh mesh = new CarMesh();

    public CarMesh build() { return mesh; }

    public MeshBuilder open() {
        mesh.open = true;
        return this;
    }

    // ------------------------------------------------------------------ low level

    public static float[] p(float x, float y, float z) { return new float[]{x, y, z}; }

    private static float[] mx(float[] a) { return new float[]{-a[0], a[1], a[2]}; }

    /**
     * One quad. The normal is computed from the corners and flipped to agree with the hint direction, so the
     * order of the corners does not matter.
     */
    public MeshBuilder quad(int mat, float[] a, float[] b, float[] c, float[] d, float hx, float hy, float hz) {
        emit(mat == Mat.NONE ? null : (Mat.translucent(mat) ? mesh.glass : mesh.body), mat, a, b, c, d, hx, hy, hz);
        return this;
    }

    private void emit(CarMesh.Part part, int mat, float[] a, float[] b, float[] c, float[] d, float hx, float hy, float hz) {
        if (part == null || mat == Mat.NONE) return;
        float[][] v = {a, b, c, d};
        float nx = 0, ny = 0, nz = 0;
        for (int i = 0; i < 4; i++) { // Newell's method: robust for quads that collapse to a triangle
            float[] u = v[i], w = v[(i + 1) % 4];
            nx += (u[1] - w[1]) * (u[2] + w[2]);
            ny += (u[2] - w[2]) * (u[0] + w[0]);
            nz += (u[0] - w[0]) * (u[1] + w[1]);
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6F) return;
        nx /= len;
        ny /= len;
        nz /= len;
        if (nx * hx + ny * hy + nz * hz < 0) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
            part.add(a, d, c, b, nx, ny, nz, mat);
        } else {
            part.add(a, b, c, d, nx, ny, nz, mat);
        }
    }

    /** A convex polygon as a fan of quads. */
    public MeshBuilder poly(int mat, float hx, float hy, float hz, float[]... pts) {
        for (int i = 1; i + 1 < pts.length; i++) quad(mat, pts[0], pts[i], pts[i + 1], pts[i + 1], hx, hy, hz);
        return this;
    }

    // ------------------------------------------------------------------ boxes

    /** Box with one material. x0 &lt; x1 etc. Left is +x, front is +z. */
    public MeshBuilder box(float x0, float x1, float y0, float y1, float z0, float z1, int mat) {
        return boxF(x0, x1, y0, y1, z0, z1, mat, mat, mat, mat, mat, mat);
    }

    /** Box and its mirror image across the car's middle. Give x0..x1 as positive numbers. */
    public MeshBuilder boxS(float x0, float x1, float y0, float y1, float z0, float z1, int mat) {
        return boxFS(x0, x1, y0, y1, z0, z1, mat, mat, mat, mat, mat, mat);
    }

    /** Box with a material per face. The "left" face is the +x side. Use {@link Mat#NONE} to skip a face. */
    public MeshBuilder boxF(float x0, float x1, float y0, float y1, float z0, float z1,
                            int top, int bottom, int left, int right, int front, int back) {
        quad(top, p(x1, y1, z1), p(x0, y1, z1), p(x0, y1, z0), p(x1, y1, z0), 0, 1, 0);
        quad(bottom, p(x1, y0, z1), p(x0, y0, z1), p(x0, y0, z0), p(x1, y0, z0), 0, -1, 0);
        quad(left, p(x1, y0, z1), p(x1, y1, z1), p(x1, y1, z0), p(x1, y0, z0), 1, 0, 0);
        quad(right, p(x0, y0, z1), p(x0, y1, z1), p(x0, y1, z0), p(x0, y0, z0), -1, 0, 0);
        quad(front, p(x1, y0, z1), p(x0, y0, z1), p(x0, y1, z1), p(x1, y1, z1), 0, 0, 1);
        quad(back, p(x1, y0, z0), p(x0, y0, z0), p(x0, y1, z0), p(x1, y1, z0), 0, 0, -1);
        return this;
    }

    /** Mirrored pair of {@link #boxF}; the copy on the right side swaps left and right materials. */
    public MeshBuilder boxFS(float x0, float x1, float y0, float y1, float z0, float z1,
                             int top, int bottom, int left, int right, int front, int back) {
        boxF(x0, x1, y0, y1, z0, z1, top, bottom, left, right, front, back);
        boxF(-x1, -x0, y0, y1, z0, z1, top, bottom, right, left, front, back);
        return this;
    }

    // ------------------------------------------------------------------ lofts

    public final class LoftB {
        private final float[][] st;
        private final int[] top, side;
        private int bottom = Mat.UNDER, front = Mat.PAINT, rear = Mat.PAINT;
        private boolean solid = true;

        private LoftB(float[][] st) {
            this.st = st;
            top = new int[Math.max(1, st.length - 1)];
            side = new int[Math.max(1, st.length - 1)];
            Arrays.fill(top, Mat.PAINT);
            Arrays.fill(side, Mat.PAINT);
        }

        /** Material of every top face. */
        public LoftB top(int m) { Arrays.fill(top, m); return this; }

        /** Material of the top face of segment i (between station i and i+1); Mat.NONE leaves the top open. */
        public LoftB topAt(int i, int m) { top[i] = m; return this; }

        public LoftB side(int m) { Arrays.fill(side, m); return this; }

        public LoftB sideAt(int i, int m) { side[i] = m; return this; }

        public LoftB bottom(int m) { bottom = m; return this; }

        public LoftB front(int m) { front = m; return this; }

        public LoftB rear(int m) { rear = m; return this; }

        /** Decoration only: not part of the volume used for the fit check. */
        public LoftB decor() { solid = false; return this; }

        public Loft done() {
            Loft l = new Loft(st);
            if (solid) mesh.solids.add(l);
            emitLoft(l, top, side, bottom, front, rear);
            return l;
        }
    }

    public LoftB loft(float[][] st) { return new LoftB(st); }

    private float[] tl(Loft l, int i) { return p(l.hwT[i], l.yT[i], l.z[i]); }

    private float[] tr(Loft l, int i) { return p(-l.hwT[i], l.yT[i], l.z[i]); }

    private float[] bl(Loft l, int i) { return p(l.hwB[i], l.yB[i], l.z[i]); }

    private float[] br(Loft l, int i) { return p(-l.hwB[i], l.yB[i], l.z[i]); }

    private void emitLoft(Loft l, int[] top, int[] side, int bottom, int front, int rear) {
        for (int i = 0; i + 1 < l.n; i++) {
            quad(top[i], tl(l, i), tr(l, i), tr(l, i + 1), tl(l, i + 1), 0, 1, 0);
            quad(bottom, bl(l, i), br(l, i), br(l, i + 1), bl(l, i + 1), 0, -1, 0);
            quad(side[i], bl(l, i), tl(l, i), tl(l, i + 1), bl(l, i + 1), 1, 0, 0);
            quad(side[i], br(l, i), tr(l, i), tr(l, i + 1), br(l, i + 1), -1, 0, 0);
        }
        int e = l.n - 1;
        quad(front, bl(l, 0), br(l, 0), tr(l, 0), tl(l, 0), 0, 0, 1);
        quad(rear, bl(l, e), br(l, e), tr(l, e), tl(l, e), 0, 0, -1);
    }

    // ------------------------------------------------------------------ cabin (greenhouse)

    /** How the greenhouse is dressed: top face roles, pillars, rails and the glass. */
    public static final class Cabin {
        final int[] roles;
        final float[] rails;
        float sill = 0.12F, slopeSide = 0.08F;
        int glass = Mat.GLASS;
        boolean glassRoof;
        final List<float[]> pillars = new ArrayList<>();

        /** One role per segment between the cabin's stations: SLOPE (glass), ROOF, SOLID. */
        public Cabin(int... roles) {
            this.roles = roles;
            this.rails = new float[roles.length];
            Arrays.fill(rails, 0.08F);
        }

        /** Thickness of the roof rail (and of the frame at the ends of sloped glass), per segment; the last value repeats. */
        public Cabin rails(float... r) {
            for (int i = 0; i < rails.length; i++) rails[i] = r[Math.min(i, r.length - 1)];
            return this;
        }

        public Cabin sill(float s) { sill = s; return this; }

        /** Width of the A and C pillar frames on sloped glass. */
        public Cabin slopeSide(float s) { slopeSide = s; return this; }

        /** A vertical pillar (B pillar) centred at z. */
        public Cabin pillar(float z, float w) { pillars.add(new float[]{z, w}); return this; }

        public Cabin glass(int m) { glass = m; return this; }

        /** Glass roof instead of a painted one. */
        public Cabin glassRoof() { glassRoof = true; return this; }
    }

    /**
     * The glass house of a car: sloped windscreen, roof, rear window, side windows between pillars and rails.
     * Stations are {z, halfWidthBelt, halfWidthRoof, yBelt, yRoof}. Part of the fit check volume.
     */
    public Loft cabin(float[][] st, Cabin c) {
        Loft l = new Loft(st);
        mesh.solids.add(l);
        int ns = l.n - 1;
        if (c.roles.length != ns) throw new IllegalArgumentException("cabin needs " + ns + " roles");
        for (int i = 0; i < ns; i++) {
            float[] a = tl(l, i), b = tr(l, i), cc = tr(l, i + 1), d = tl(l, i + 1);
            switch (c.roles[i]) {
                case SLOPE -> framedQuad(a, b, cc, d, c.slopeSide, c.rails[i], c.glass, Mat.PAINT, 0, 1, 0);
                case ROOF -> {
                    if (c.glassRoof) framedQuad(a, b, cc, d, 0.12F, 0.06F, c.glass, Mat.PAINT, 0, 1, 0);
                    else quad(Mat.PAINT, a, b, cc, d, 0, 1, 0);
                }
                default -> quad(Mat.PAINT, a, b, cc, d, 0, 1, 0);
            }
        }
        if (l.yT[0] - l.yB[0] > 0.02F) quad(Mat.PAINT, bl(l, 0), br(l, 0), tr(l, 0), tl(l, 0), 0, 0, 1);
        int e = l.n - 1;
        if (l.yT[e] - l.yB[e] > 0.02F) quad(Mat.PAINT, bl(l, e), br(l, e), tr(l, e), tl(l, e), 0, 0, -1);

        List<Float> zs = new ArrayList<>();
        for (float zz : l.z) zs.add(zz);
        for (float[] pl : c.pillars) {
            for (float zz : new float[]{pl[0] + pl[1] / 2, pl[0] - pl[1] / 2}) {
                if (zz < l.zMax() - 1e-3F && zz > l.zMin() + 1e-3F) zs.add(zz);
            }
        }
        zs.sort((x, y) -> Float.compare(y, x));
        for (int k = 0; k + 1 < zs.size(); k++) {
            float za = zs.get(k), zb = zs.get(k + 1);
            if (za - zb < 1e-3F) continue;
            float zm = (za + zb) / 2;
            int seg = l.segAt(zm);
            boolean pil = false;
            for (float[] pl : c.pillars) if (Math.abs(zm - pl[0]) < pl[1] / 2 + 1e-4F) pil = true;
            float rail = c.rails[Math.min(seg, c.rails.length - 1)];
            float yba = l.yBAt(za), yta = l.yTAt(za), ybb = l.yBAt(zb), ytb = l.yTAt(zb);
            float sa = Math.min(yta, yba + c.sill), sb = Math.min(ytb, ybb + c.sill);
            float ra = Math.max(yba, yta - rail), rb = Math.max(ybb, ytb - rail);
            boolean glass = !pil && (ra - sa > 0.03F || rb - sb > 0.03F) && ra >= sa - 1e-4F && rb >= sb - 1e-4F;
            for (int sg = 1; sg >= -1; sg -= 2) {
                if (pil || !glass) {
                    sideStrip(l, sg, za, zb, yba, yta, ybb, ytb, Mat.PAINT);
                } else {
                    sideStrip(l, sg, za, zb, yba, sa, ybb, sb, Mat.PAINT);
                    sideStrip(l, sg, za, zb, ra, yta, rb, ytb, Mat.PAINT);
                    sideStrip(l, sg, za, zb, sa, ra, sb, rb, c.glass);
                }
            }
        }
        return l;
    }

    /** A quad on the side of a loft between two z and between a low and a high height at each. */
    private void sideStrip(Loft l, int sg, float za, float zb, float loA, float hiA, float loB, float hiB, int mat) {
        quad(mat, p(sg * l.xAt(za, loA), loA, za), p(sg * l.xAt(za, hiA), hiA, za),
            p(sg * l.xAt(zb, hiB), hiB, zb), p(sg * l.xAt(zb, loB), loB, zb), sg, 0, 0);
    }

    /**
     * A quad with a frame: corners go left-front, right-front, right-rear, left-rear. The glass is inset by sideInset
     * on the left and right and by endInset at the front and rear; the frame is four painted strips.
     */
    public MeshBuilder framedQuad(float[] p0, float[] p1, float[] p2, float[] p3, float sideInset, float endInset,
                                  int glassMat, int frameMat, float hx, float hy, float hz) {
        float eu = (dist(p0, p1) + dist(p3, p2)) / 2, ev = (dist(p0, p3) + dist(p1, p2)) / 2;
        float du = eu < 1e-4F ? 0.5F : Math.min(0.45F, sideInset / eu), dv = ev < 1e-4F ? 0.5F : Math.min(0.45F, endInset / ev);
        float[] i00 = bil(p0, p1, p2, p3, du, dv), i10 = bil(p0, p1, p2, p3, 1 - du, dv);
        float[] i11 = bil(p0, p1, p2, p3, 1 - du, 1 - dv), i01 = bil(p0, p1, p2, p3, du, 1 - dv);
        quad(frameMat, p0, p1, i10, i00, hx, hy, hz);
        quad(frameMat, p1, p2, i11, i10, hx, hy, hz);
        quad(frameMat, p2, p3, i01, i11, hx, hy, hz);
        quad(frameMat, p3, p0, i00, i01, hx, hy, hz);
        quad(glassMat, i00, i10, i11, i01, hx, hy, hz);
        return this;
    }

    private static float dist(float[] a, float[] b) {
        float x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    private static float[] bil(float[] p0, float[] p1, float[] p2, float[] p3, float u, float v) {
        float[] r = new float[3];
        for (int i = 0; i < 3; i++) {
            float front = p0[i] + (p1[i] - p0[i]) * u, rear = p3[i] + (p2[i] - p3[i]) * u;
            r[i] = front + (rear - front) * v;
        }
        return r;
    }

    // ------------------------------------------------------------------ decals on the body

    /** A flat strip on both sides of a loft (livery stripes, door lines, handles, side vents). */
    public MeshBuilder sideDecal(Loft l, int mat, float z0, float z1, float y0, float y1) {
        for (int sg = 1; sg >= -1; sg -= 2) {
            quad(mat, p(sg * (l.xAt(z0, y0) + 0.006F), y0, z0), p(sg * (l.xAt(z0, y1) + 0.006F), y1, z0),
                p(sg * (l.xAt(z1, y1) + 0.006F), y1, z1), p(sg * (l.xAt(z1, y0) + 0.006F), y0, z1), sg, 0, 0);
        }
        return this;
    }

    /** A strip lying on the top of a loft between two z and x0..x1 (racing stripes, hood vents, roof marks). */
    public MeshBuilder topDecal(Loft l, int mat, float z0, float z1, float x0, float x1) {
        float ya = l.yTAt(z0) + 0.006F, yb = l.yTAt(z1) + 0.006F;
        return quad(mat, p(x1, ya, z0), p(x0, ya, z0), p(x0, yb, z1), p(x1, yb, z1), 0, 1, 0);
    }

    // ------------------------------------------------------------------ round things

    /** A disc facing +z (dir = 1) or -z (dir = -1) at (cx, cy, z). */
    public MeshBuilder discZ(float cx, float cy, float z, float r, int sides, int mat, int dir) {
        float[][] ring = new float[sides][];
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            ring[i] = p(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, z);
        }
        return poly(mat, 0, 0, dir, ring);
    }

    /** A cylinder along z from z0 to z1 (z0 &lt; z1). */
    public MeshBuilder cylZ(float cx, float cy, float z0, float z1, float r, int sides, int mat, int capMat) {
        for (int i = 0; i < sides; i++) {
            double a0 = Math.PI * 2 * i / sides, a1 = Math.PI * 2 * (i + 1) / sides;
            float x0 = cx + (float) Math.cos(a0) * r, y0 = cy + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r, y1 = cy + (float) Math.sin(a1) * r;
            float am = (float) ((a0 + a1) / 2);
            quad(mat, p(x0, y0, z0), p(x0, y0, z1), p(x1, y1, z1), p(x1, y1, z0), (float) Math.cos(am), (float) Math.sin(am), 0);
        }
        if (capMat != Mat.NONE) {
            discZ(cx, cy, z1, r, sides, capMat, 1);
            discZ(cx, cy, z0, r, sides, capMat, -1);
        }
        return this;
    }

    // ------------------------------------------------------------------ wheels

    /**
     * Four wheels plus dark arch discs on the body sides. The wheels sit so that their outer face is just proud of
     * the body at their height. spokes: number of rim spokes (they make the spinning visible).
     */
    public MeshBuilder wheels(Loft tub, float zF, float zR, float rF, float rR, float wF, float wR, int spokes, float rimFrac) {
        wheelMesh(mesh.wheelFront, rF, wF, spokes, rimFrac);
        wheelMesh(mesh.wheelRear, rR, wR, spokes, rimFrac);
        mesh.wheelRadiusFront = rF;
        mesh.wheelRadiusRear = rR;
        float[] zs = {zF, zF, zR, zR};
        float[] rs = {rF, rF, rR, rR};
        float[] ws = {wF, wF, wR, wR};
        for (int i = 0; i < 4; i++) {
            int sg = i % 2 == 0 ? 1 : -1;
            float x = tub.xAt(zs[i], rs[i]) - ws[i] / 2 + 0.03F;
            mesh.wheelPos[i * 3] = sg * x;
            mesh.wheelPos[i * 3 + 1] = rs[i];
            mesh.wheelPos[i * 3 + 2] = zs[i];
        }
        arch(tub, zF, rF, rF + 0.05F);
        arch(tub, zR, rR, rR + 0.05F);
        return this;
    }

    private void arch(Loft tub, float z, float yc, float rad) {
        int sides = 10;
        for (int sg = 1; sg >= -1; sg -= 2) {
            float[][] ring = new float[sides + 1][];
            for (int i = 0; i <= sides; i++) {
                double a = Math.PI * 2 * i / sides;
                float zz = z + (float) Math.cos(a) * rad, yy = yc + (float) Math.sin(a) * rad;
                float top = tub.yTAt(zz) - 0.03F;
                if (yy > top) yy = top;
                if (yy < tub.yBAt(zz) + 0.0F) yy = tub.yBAt(zz);
                ring[i] = p(sg * (tub.xAt(zz, yy) + 0.004F), yy, zz);
            }
            poly(Mat.UNDER, sg, 0, 0, ring);
        }
    }

    private void wheelMesh(CarMesh.Part part, float r, float w, int spokes, float rimFrac) {
        MeshBuilder tmp = new MeshBuilder();
        int sides = 12;
        float hw = w / 2, rim = r * rimFrac;
        for (int i = 0; i < sides; i++) {
            double a0 = Math.PI * 2 * i / sides, a1 = Math.PI * 2 * (i + 1) / sides;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float am = (float) ((a0 + a1) / 2);
            tmp.quad(Mat.TIRE, p(-hw, r * c0, r * s0), p(hw, r * c0, r * s0), p(hw, r * c1, r * s1), p(-hw, r * c1, r * s1),
                0, (float) Math.cos(am), (float) Math.sin(am));
            for (int sg = 1; sg >= -1; sg -= 2) {
                tmp.quad(Mat.TIRE, p(sg * hw, rim * c0, rim * s0), p(sg * hw, r * c0, r * s0), p(sg * hw, r * c1, r * s1),
                    p(sg * hw, rim * c1, rim * s1), sg, 0, 0);
                float x = sg * (hw + 0.004F);
                tmp.quad(Mat.RIM, p(x, 0, 0), p(x, rim * c0, rim * s0), p(x, rim * c1, rim * s1), p(x, rim * c1, rim * s1), sg, 0, 0);
            }
        }
        for (int k = 0; k < spokes; k++) {
            double a = Math.PI * 2 * k / spokes + 0.3, ca = Math.cos(a), sa = Math.sin(a);
            float hwid = rim * 0.13F;
            float py = (float) -sa * hwid, pz = (float) ca * hwid; // perpendicular to the spoke inside the wheel plane
            float iy = (float) ca * rim * 0.12F, iz = (float) sa * rim * 0.12F, oy = (float) ca * rim * 0.96F, oz = (float) sa * rim * 0.96F;
            for (int sg = 1; sg >= -1; sg -= 2) {
                float x = sg * (hw + 0.009F);
                tmp.quad(Mat.DKGRAY, p(x, iy + py, iz + pz), p(x, oy + py, oz + pz), p(x, oy - py, oz - pz), p(x, iy - py, iz - pz), sg, 0, 0);
            }
        }
        for (int sg = 1; sg >= -1; sg -= 2) {
            float x = sg * (hw + 0.013F);
            float[][] hub = new float[8][];
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8;
                hub[i] = p(x, (float) Math.cos(a) * rim * 0.22F, (float) Math.sin(a) * rim * 0.22F);
            }
            tmp.poly(Mat.CHROME, sg, 0, 0, hub);
        }
        CarMesh.Part src = tmp.mesh.body;
        for (int i = 0; i < src.count; i++) {
            int o = i * 12;
            part.add(Arrays.copyOfRange(src.pos, o, o + 3), Arrays.copyOfRange(src.pos, o + 3, o + 6),
                Arrays.copyOfRange(src.pos, o + 6, o + 9), Arrays.copyOfRange(src.pos, o + 9, o + 12),
                src.nrm[i * 3], src.nrm[i * 3 + 1], src.nrm[i * 3 + 2], src.mat[i]);
        }
    }

    // ------------------------------------------------------------------ interior

    /**
     * Floor, door cards, dashboard, steering wheel and the seats. seats are {x, z, hipY} exactly as in the car definition;
     * the cabin runs from zRear to zFront, hw is the half width at belt height.
     */
    public MeshBuilder interior(float[][] seats, float zFront, float zRear, float hw, float floorY, float beltY) {
        float in = hw - 0.04F;
        quad(Mat.DASH, p(in, floorY, zFront), p(-in, floorY, zFront), p(-in, floorY, zRear), p(in, floorY, zRear), 0, 1, 0);
        for (int sg = 1; sg >= -1; sg -= 2) {
            quad(Mat.DASH, p(sg * in, floorY, zFront), p(sg * in, beltY, zFront), p(sg * in, beltY, zRear), p(sg * in, floorY, zRear), -sg, 0, 0);
        }
        float dashTop = beltY - 0.04F;
        box(-in, in, dashTop - 0.34F, dashTop, zFront - 0.62F, zFront - 0.03F, Mat.DASH);
        box(-in, in, dashTop, dashTop + 0.05F, zFront - 0.30F, zFront - 0.06F, Mat.DASH); // instrument hood
        float minHip = 9;
        for (float[] s : seats) minHip = Math.min(minHip, s[2]);
        for (int i = 0; i < seats.length; i++) {
            float sx = seats[i][0], sz = seats[i][1], hip = seats[i][2];
            box(sx - 0.24F, sx + 0.24F, hip - 0.20F, hip - 0.02F, sz - 0.30F, sz + 0.30F, Mat.SEAT);
            box(sx - 0.24F, sx + 0.24F, hip - 0.02F, hip + 0.78F, sz - 0.37F, sz - 0.25F, Mat.SEAT);
            box(sx - 0.14F, sx + 0.14F, hip + 0.74F, hip + 1.0F, sz - 0.36F, sz - 0.27F, Mat.SEAT);
        }
        float[] d = seats[0];
        float wx = d[0], wy = d[2] + 0.30F, wz = d[1] + 0.52F;
        float[] ux = {1, 0, 0}, vy = {0, 0.91F, 0.42F};
        for (int i = 0; i < 8; i++) {
            double a0 = Math.PI * 2 * i / 8, a1 = Math.PI * 2 * (i + 1) / 8;
            float[] o0 = ring(wx, wy, wz, ux, vy, (float) a0, 0.20F), o1 = ring(wx, wy, wz, ux, vy, (float) a1, 0.20F);
            float[] n0 = ring(wx, wy, wz, ux, vy, (float) a0, 0.15F), n1 = ring(wx, wy, wz, ux, vy, (float) a1, 0.15F);
            quad(Mat.BLACK, o0, o1, n1, n0, 0, 0.42F, -0.91F);
        }
        return this;
    }

    private static float[] ring(float cx, float cy, float cz, float[] u, float[] v, float a, float r) {
        float c = (float) Math.cos(a) * r, s = (float) Math.sin(a) * r;
        return p(cx + u[0] * c + v[0] * s, cy + u[1] * c + v[1] * s, cz + u[2] * c + v[2] * s);
    }
}
