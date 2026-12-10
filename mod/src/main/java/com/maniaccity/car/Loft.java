package com.maniaccity.car;

/**
 * A body section described by cross-sections ("stations") along the car. Each station is
 * {z, halfWidthBottom, halfWidthTop, yBottom, yTop}. Stations are stored front (largest z) first.
 * Between two stations everything is linear, so a car is a handful of numbers and still has a real silhouette.
 */
public final class Loft {
    public final int n;
    public final float[] z, hwB, hwT, yB, yT;

    public Loft(float[][] st) {
        float[][] s = st.clone();
        if (s.length > 1 && s[0][0] < s[s.length - 1][0]) {
            float[][] r = new float[s.length][];
            for (int i = 0; i < s.length; i++) r[i] = s[s.length - 1 - i];
            s = r;
        }
        n = s.length;
        z = new float[n];
        hwB = new float[n];
        hwT = new float[n];
        yB = new float[n];
        yT = new float[n];
        for (int i = 0; i < n; i++) {
            if (s[i].length != 5) throw new IllegalArgumentException("station needs 5 numbers");
            z[i] = s[i][0];
            hwB[i] = s[i][1];
            hwT[i] = s[i][2];
            yB[i] = s[i][3];
            yT[i] = s[i][4];
            if (i > 0 && z[i] >= z[i - 1]) throw new IllegalArgumentException("stations must have distinct z");
        }
    }

    public float zMax() { return z[0]; }

    public float zMin() { return z[n - 1]; }

    /** Index of the segment (station i to i+1) that holds zz, clamped. */
    public int segAt(float zz) {
        for (int i = 0; i < n - 1; i++) if (zz >= z[i + 1]) return i;
        return Math.max(0, n - 2);
    }

    private float lerpAt(float[] a, float zz) {
        if (n == 1) return a[0];
        int i = segAt(zz);
        float t = (z[i] - zz) / (z[i] - z[i + 1]);
        t = Math.max(0.0F, Math.min(1.0F, t));
        return a[i] + (a[i + 1] - a[i]) * t;
    }

    public float yBAt(float zz) { return lerpAt(yB, zz); }

    public float yTAt(float zz) { return lerpAt(yT, zz); }

    public float hwBAt(float zz) { return lerpAt(hwB, zz); }

    public float hwTAt(float zz) { return lerpAt(hwT, zz); }

    /** Half width of the section at height y (the sides lean between bottom and top). */
    public float xAt(float zz, float y) {
        float b = yBAt(zz), t = yTAt(zz);
        float f = t - b < 1e-5F ? 0.0F : Math.max(0.0F, Math.min(1.0F, (y - b) / (t - b)));
        float hb = hwBAt(zz), ht = hwTAt(zz);
        return hb + (ht - hb) * f;
    }

    public boolean contains(float x, float y, float zz) {
        if (zz > z[0] || zz < z[n - 1]) return false;
        if (y < yBAt(zz) || y > yTAt(zz)) return false;
        return Math.abs(x) <= xAt(zz, y);
    }
}
