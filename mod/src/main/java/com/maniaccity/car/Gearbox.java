package com.maniaccity.car;

/**
 * Gearbox model. Gears: -1 reverse, 0 neutral, 1..5. Speeds are in blocks per tick (x72 = km/h).
 * Each gear has a top speed and an acceleration; rpm follows wheel speed in gear.
 */
public final class Gearbox {
    private Gearbox() {}

    public static final int REVERSE = -1, NEUTRAL = 0, TOP = 5;
    public static final double IDLE_RPM = 900.0D, REDLINE = 7000.0D;
    public static final double KMH = 72.0D;

    private static final double[] MAX = {0.0D, 0.42D, 0.82D, 1.28D, 1.78D, 2.35D};
    private static final double[] ACCEL = {0.0D, 0.032D, 0.028D, 0.024D, 0.020D, 0.017D};

    public static double max(int gear) { return gear == REVERSE ? 0.30D : MAX[Math.max(0, Math.min(TOP, gear))]; }

    public static double accel(int gear) { return gear == REVERSE ? 0.010D : ACCEL[Math.max(0, Math.min(TOP, gear))]; }

    /** Engine speed for the given gear and signed forward speed. */
    public static double rpm(int gear, double speed) {
        if (gear == NEUTRAL) return IDLE_RPM;
        double r = Math.min(1.1D, Math.abs(speed) / max(gear));
        return Math.min(7600.0D, IDLE_RPM + r * (REDLINE - IDLE_RPM));
    }

    /** Torque fades out near the top speed of a gear. */
    public static double torqueFactor(int gear, double speed) {
        double r = Math.abs(speed) / max(gear);
        if (r >= 1.0D) return 0.0D;
        return r < 0.90D ? 1.0D : (1.0D - r) / 0.10D;
    }

    /** Automatic gearbox: shift up smoothly while torque is still strong, down when the lower gear fits. */
    public static int autoGear(int gear, double speed, boolean gas) {
        if (gear < 1) return gear;
        if (gear < TOP && gas && speed > max(gear) * 0.72D) return gear + 1;
        if (gear > 1 && speed < max(gear - 1) * 0.45D) return gear - 1;
        return gear;
    }

    /** Manual gearbox without a clutch pedal: an engine labouring in a high gear, or held by the brakes in gear, stalls. */
    public static boolean lugging(int gear, double speed, boolean gas, boolean brake) {
        if (gear == NEUTRAL) return false;
        double a = Math.abs(speed);
        return (a < 0.015D && brake && !gas) || (gear >= 3 && gas && a / max(gear) < 0.10D);
    }

    public static String label(int gear) {
        return gear == REVERSE ? "R" : gear == NEUTRAL ? "N" : String.valueOf(gear);
    }
}
