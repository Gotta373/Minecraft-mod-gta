package com.maniaccity.car;

import java.util.ArrayList;
import java.util.List;

/**
 * The finished geometry of one car: flat quad lists (opaque body, translucent glass, one front and one rear wheel
 * centred on the origin) plus the solid volumes used to check that a seated player fits inside.
 * Car space: x = to the left of the car, y = up (0 is the road), z = forward.
 */
public final class CarMesh {
    /** Quads: 12 floats of corners, 3 of normal and one material each. */
    public static final class Part {
        public float[] pos = new float[48];
        public float[] nrm = new float[12];
        public int[] mat = new int[4];
        public int count;

        void add(float[] a, float[] b, float[] c, float[] d, float nx, float ny, float nz, int m) {
            if (count == mat.length) {
                pos = java.util.Arrays.copyOf(pos, pos.length * 2);
                nrm = java.util.Arrays.copyOf(nrm, nrm.length * 2);
                mat = java.util.Arrays.copyOf(mat, mat.length * 2);
            }
            int p = count * 12;
            float[][] v = {a, b, c, d};
            for (int i = 0; i < 4; i++) {
                pos[p + i * 3] = v[i][0];
                pos[p + i * 3 + 1] = v[i][1];
                pos[p + i * 3 + 2] = v[i][2];
            }
            nrm[count * 3] = nx;
            nrm[count * 3 + 1] = ny;
            nrm[count * 3 + 2] = nz;
            mat[count] = m;
            count++;
        }
    }

    public final Part body = new Part(), glass = new Part(), wheelFront = new Part(), wheelRear = new Part();
    /** Wheel centres: front left, front right, rear left, rear right (x, y, z each). */
    public final float[] wheelPos = new float[12];
    public float wheelRadiusFront = 0.34F, wheelRadiusRear = 0.34F;
    public final List<Loft> solids = new ArrayList<>();
    /** True for convertibles and open cabs: no roof to bump the head on. */
    public boolean open;

    /** Is the point inside the car's hull (any solid loft)? */
    public boolean contains(float x, float y, float z) {
        for (Loft l : solids) if (l.contains(x, y, z)) return true;
        return false;
    }

    public int quadCount() { return body.count + glass.count; }

    private float bMinX, bMaxX, bMinZ, bMaxZ;
    private boolean measured;

    private synchronized void measure() {
        if (measured) return;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (int j = 0; j < body.count * 4; j++) {
            float x = body.pos[j * 3], z = body.pos[j * 3 + 2];
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (z < minZ) minZ = z;
            if (z > maxZ) maxZ = z;
        }
        if (body.count == 0) { minX = -0.9F; maxX = 0.9F; minZ = -2.0F; maxZ = 2.0F; }
        bMinX = minX; bMaxX = maxX; bMinZ = minZ; bMaxZ = maxZ;
        measured = true;
    }

    /** Half the width of the body (x), measured from the geometry. */
    public float halfWidth() { measure(); return Math.max(Math.abs(bMinX), Math.abs(bMaxX)); }

    /** Half the length of the body (z). */
    public float halfLength() { measure(); return (bMaxZ - bMinZ) * 0.5F; }

    /** Offset of the body's middle from the entity position along z (forward). */
    public float centerZ() { measure(); return (bMaxZ + bMinZ) * 0.5F; }
}
