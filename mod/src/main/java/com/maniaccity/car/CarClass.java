package com.maniaccity.car;

/** Budget classes of the car catalogue, cheapest first. minTier: the poorest city tier whose dealer sells the class. */
public enum CarClass {
    ECONOMY("economy", 0, 0.5F),
    STANDARD("standard", 0, 1.0F),
    BUSINESS("business", 1, 1.5F),
    PREMIUM("premium", 2, 2.5F),
    SUPER("super", 2, 5.0F),
    /** Police, ambulance, fire engine: not for sale. */
    SERVICE("service", 99, 1.0F);

    public final String key;
    public final int minTier;
    /** Workshop prices (tuning, repaint, repair) are multiplied by this. */
    public final float garageMult;

    CarClass(String key, int minTier, float garageMult) {
        this.key = key;
        this.minTier = minTier;
        this.garageMult = garageMult;
    }
}
