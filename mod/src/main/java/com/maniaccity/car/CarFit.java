package com.maniaccity.car;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks that a seated player fits inside a car: head, torso and arms are sampled and must lie inside the hull.
 * The player model sits upright, 0.703 blocks of torso above the hip and 0.469 of head on top (the model is scaled
 * 0.9375), arms hang forward at 36 degrees.
 */
public final class CarFit {
    private CarFit() {}

    public static final float TORSO = 0.703F, HEAD = 0.469F, HALF_BODY = 0.235F, HALF_DEPTH = 0.117F, ARM_OUT = 0.47F;

    /** Problems found for a car; empty means everybody fits. */
    public static List<String> check(CarDef d) {
        List<String> out = new ArrayList<>();
        CarMesh m = d.mesh();
        for (int i = 0; i < d.seats.length; i++) {
            float sx = d.seats[i][0], sz = d.seats[i][1], hip = d.seats[i][2];
            int bad;
            bad = outside(m, sx - HALF_BODY, sx + HALF_BODY, hip + TORSO, hip + TORSO + HEAD, sz - HALF_BODY, sz + HALF_BODY);
            if (bad > 0) out.add("seat " + i + ": head sticks out (" + bad + "/64 points)");
            bad = outside(m, sx - HALF_BODY, sx + HALF_BODY, hip, hip + TORSO, sz - HALF_DEPTH, sz + HALF_DEPTH);
            if (bad > 0) out.add("seat " + i + ": torso sticks out (" + bad + "/64 points)");
            bad = outside(m, sx - ARM_OUT, sx + ARM_OUT, hip + 0.15F, hip + TORSO, sz - HALF_DEPTH, sz + 0.40F);
            if (bad > 0) out.add("seat " + i + ": arms stick out (" + bad + "/64 points)");
        }
        return out;
    }

    private static int outside(CarMesh m, float x0, float x1, float y0, float y1, float z0, float z1) {
        int bad = 0;
        for (int a = 0; a < 4; a++) {
            for (int b = 0; b < 4; b++) {
                for (int c = 0; c < 4; c++) {
                    float x = x0 + (x1 - x0) * a / 3, y = y0 + (y1 - y0) * b / 3, z = z0 + (z1 - z0) * c / 3;
                    if (m.open) y = Math.max(0.3F, Math.min(0.8F, y)); // no roof: only the footprint counts
                    if (!m.contains(x, y, z)) bad++;
                }
            }
        }
        return bad;
    }

    /** Overall size of the geometry: {length, width, height}. */
    public static float[] size(CarMesh m) {
        float[] lo = {1e9F, 1e9F, 1e9F}, hi = {-1e9F, -1e9F, -1e9F};
        for (CarMesh.Part part : new CarMesh.Part[]{m.body, m.glass}) {
            for (int i = 0; i < part.count * 4; i++) {
                for (int k = 0; k < 3; k++) {
                    float v = part.pos[i * 3 + k];
                    lo[k] = Math.min(lo[k], v);
                    hi[k] = Math.max(hi[k], v);
                }
            }
        }
        return new float[]{hi[2] - lo[2], hi[0] - lo[0], hi[1]};
    }
}
