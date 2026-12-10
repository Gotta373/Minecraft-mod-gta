package com.maniaccity.alcohol;

/** Single reference avatar. BAC is estimated in per mille, not beverage ABV. Game tuning, not a health calculator. */
public final class AlcoholModel {
    private static final double AVATAR_KG = 75.0;
    private static final double DISTRIBUTION = 0.68;
    private static final double ETHANOL_GRAMS_PER_ML = 0.789;
    private static final double ABSORPTION_PER_STEP = 1.0 - Math.pow(0.5, 1.0 / 22.0);
    private static final double ELIMINATION_PER_STEP = 0.15 / 90.0;
    public static final double VOMIT_AT = 2.2;
    public static final double TOXIC_AT = 3.0;
    public static final double EPSILON = 0.01;
    private AlcoholModel() {}

    public record State(double pendingGrams, double bac) {}

    public static State drink(State state, int sipMl, double abvPercent) {
        double grams = sipMl * abvPercent / 100.0 * ETHANOL_GRAMS_PER_ML;
        return new State(Math.min(750.0, state.pendingGrams() + grams), state.bac());
    }

    /** One step per second of play. Absorption and elimination run simultaneously. */
    public static State step(State state) {
        double absorbed = state.pendingGrams() * ABSORPTION_PER_STEP;
        double remaining = state.pendingGrams() - absorbed;
        double bac = Math.max(0.0, state.bac() + absorbed / (AVATAR_KG * DISTRIBUTION) - ELIMINATION_PER_STEP);
        return new State(remaining < EPSILON ? 0.0 : remaining, bac < EPSILON && remaining < EPSILON ? 0.0 : bac);
    }

    /** Vomiting can remove some alcohol still in the stomach, not alcohol already absorbed. */
    public static State vomit(State state) {
        return new State(state.pendingGrams() * 0.70, state.bac());
    }

    public static int band(double bac) {
        if (bac >= TOXIC_AT) return 4;
        if (bac >= VOMIT_AT) return 3;
        if (bac >= 1.2) return 2;
        if (bac >= 0.65) return 1;
        if (bac >= 0.15) return 0;
        return -1;
    }
}
