package com.maniaccity.car;

import java.util.function.Supplier;

/**
 * Everything about one car model: class, price, colours, seats, performance and the geometry.
 * Pure data (no Minecraft classes); the geometry is built lazily so the server never builds it.
 */
public final class CarDef {
    public static final int HUD_STANDARD = 0, HUD_POLICE = 1, HUD_AMBULANCE = 2, HUD_FIRE = 3, HUD_SPORT = 4,
        HUD_LUXURY = 5, HUD_CLASSIC = 6, HUD_TRUCK = 7;

    public final String id, itemId, bbId;
    public final CarClass cls;
    public final String ru, en;
    public final int price, limitKmh;
    /** Body paint colours the garage cycles through (RGB). */
    public final int[] palette;
    /** Colour of the accent parts (roof, stripes), RGB. */
    public final int accent;
    /** Seat upholstery, RGB. */
    public final int seatColor;
    /** Seats: {x (+ is left), z, hipY}; seat 0 is the driver. */
    public final float[][] seats;
    public final float hitHeight;
    /** Top speed factor, engine power factor, fuel use factor, tank size in litres. */
    public final float speed, power, thirst, tank;
    public final float wheelRadius;
    /** Cockpit colours and style for the first-person view. */
    public final int dash, trim, lining, hud;
    public final boolean open;
    int index;
    private final Supplier<CarMesh> factory;
    private CarMesh mesh;

    private CarDef(Builder b) {
        id = b.id;
        itemId = b.itemId == null ? "car_" + b.id : b.itemId;
        bbId = b.bbId;
        cls = b.cls;
        ru = b.ru;
        en = b.en;
        price = b.price;
        limitKmh = b.limitKmh;
        palette = b.palette;
        accent = b.accent;
        seatColor = b.seatColor;
        seats = b.seats;
        hitHeight = b.hit;
        speed = b.speed;
        power = b.power;
        thirst = b.thirst;
        tank = b.tank;
        wheelRadius = b.wheel;
        dash = b.dash;
        trim = b.trim;
        lining = b.lining;
        hud = b.hud;
        open = b.open;
        factory = b.factory;
    }

    public int index() { return index; }

    public synchronized CarMesh mesh() {
        if (mesh == null) mesh = factory.get();
        return mesh;
    }

    /** Top speed in km/h at the top gear, before tuning. */
    public int topKmh() { return Math.min(limitKmh, Math.round((float) (Gearbox.max(Gearbox.TOP) * speed * Gearbox.KMH))); }

    public double driveScale(double vx, double vz) {
        if (limitKmh == Integer.MAX_VALUE) return 1;
        double kmh = Math.hypot(vx, vz) * Gearbox.KMH;
        return kmh > limitKmh ? limitKmh / kmh : 1;
    }

    public static Builder of(String id, CarClass cls) { return new Builder(id, cls); }

    public static final class Builder {
        final String id;
        final CarClass cls;
        String itemId, bbId, ru = "?", en = "?";
        int price = 500, accent = 0x111111, seatColor = 0x2A2A2E, dash = 0x2B2B2B, trim = 0xC62828, lining = 0x6B6B6B, hud = HUD_STANDARD;
        int[] palette = {0xC62828};
        float[][] seats = {{0.42F, 0.1F, 0.40F}, {-0.42F, 0.1F, 0.40F}};
        float hit = 1.9F, speed = 1.0F, power = 1.0F, thirst = 1.0F, tank = 50.0F, wheel = 0.34F;
        boolean open;
        int limitKmh = Integer.MAX_VALUE;
        Supplier<CarMesh> factory;

        Builder(String id, CarClass cls) {
            this.id = id;
            this.cls = cls;
        }

        public Builder item(String itemId) { this.itemId = itemId; return this; }
        public Builder bb(String bbId) { this.bbId = bbId; return this; }

        public Builder names(String ru, String en) { this.ru = ru; this.en = en; return this; }

        public Builder price(int p) { price = p; return this; }
        public Builder limit(int kmh) { limitKmh = kmh; return this; }

        public Builder colors(int... c) { palette = c; return this; }

        public Builder accent(int c) { accent = c; return this; }

        public Builder seatColor(int c) { seatColor = c; return this; }

        /** Two seats at x = +-x, hip height hip. */
        public Builder seats2(float x, float z, float hip) {
            seats = new float[][]{{x, z, hip}, {-x, z, hip}};
            return this;
        }

        /** Four seats: front pair at zf, rear pair at zr. */
        public Builder seats4(float x, float zf, float zr, float hipF, float hipR) {
            seats = new float[][]{{x, zf, hipF}, {-x, zf, hipF}, {x, zr, hipR}, {-x, zr, hipR}};
            return this;
        }

        /** Height of the hit box (about the roof height). */
        public Builder hit(float h) { hit = h; return this; }

        /** speed: top speed factor, power: acceleration factor, thirst: fuel use factor, tank: litres. */
        public Builder perf(float speed, float power, float thirst, float tank) {
            this.speed = speed;
            this.power = power;
            this.thirst = thirst;
            this.tank = tank;
            return this;
        }

        public Builder wheel(float r) { wheel = r; return this; }

        public Builder cockpit(int dash, int trim, int lining, int hud) {
            this.dash = dash;
            this.trim = trim;
            this.lining = lining;
            this.hud = hud;
            return this;
        }

        public Builder open() { open = true; return this; }

        public CarDef mesh(Supplier<CarMesh> f) {
            factory = f;
            return new CarDef(this);
        }
    }
}
