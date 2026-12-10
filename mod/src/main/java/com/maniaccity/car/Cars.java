package com.maniaccity.car;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * === CAR LIBRARY ===
 * Every model lives in one of the CarsEconomy / CarsStandard / CarsBusiness / CarsPremium / CarsSuper / CarsService
 * files as a short definition. Registration order is the catalogue order (cheap to expensive, services last).
 */
public final class Cars {
    private Cars() {}
    public static final String SCRAP = "scrap_buggy";
    public static final String FUEL_TANKER = "fuel_tanker";

    private static final List<CarDef> ALL = new ArrayList<>();

    static {
        CarsEconomy.register();
        CarsStandard.register();
        CarsBusiness.register();
        CarsPremium.register();
        CarsSuper.register();
        CarsService.register();
        CarsEconomy.registerScrap(); // Append: existing worlds store model indices.
        registerFuelTanker();
    }

    private static void registerFuelTanker() {
        add(CarDef.of(FUEL_TANKER, CarClass.STANDARD).bb(FUEL_TANKER)
            .names("Бензовоз", "Fuel Tanker").price(3800)
            .colors(0xE86A14, 0xD89A16, 0xC62828, 0x24589C, 0x2E6B40, 0xD8DCE0).accent(0x2B2F36).seatColor(0x3A3D42)
            .seats2(0.46F, 1.96F, 1.04F).hit(2.58F).perf(0.86F, 1.05F, 1.65F, 180F).limit(110).wheel(0.47F)
            .cockpit(0x23262C, 0xFF8F00, 0x525760, CarDef.HUD_TRUCK)
            .mesh(Cars::fuelTankerHull));
    }

    private static CarMesh fuelTankerHull() {
        MeshBuilder b = new MeshBuilder();
        b.loft(new float[][]{{3.22F, 1.06F, 1.06F, 0.28F, 1.42F}, {0.92F, 1.06F, 1.06F, 0.28F, 1.42F},
            {-0.65F, 1.06F, 1.06F, 0.36F, 2.42F}, {-3.44F, 1.06F, 1.06F, 0.36F, 2.42F}}).done();
        b.loft(new float[][]{{3.16F, 1.04F, 0.98F, 0.84F, 1.42F}, {2.92F, 1.04F, 0.98F, 0.84F, 2.38F},
            {1.00F, 1.04F, 0.98F, 0.84F, 2.38F}, {0.92F, 1.04F, 0.98F, 0.84F, 1.42F}}).done();
        return b.build();
    }

    static void add(CarDef d) {
        for (CarDef o : ALL) if (o.id.equals(d.id) || o.itemId.equals(d.itemId)) throw new IllegalStateException("duplicate car " + d.id);
        d.index = ALL.size();
        ALL.add(d);
    }

    public static List<CarDef> all() { return Collections.unmodifiableList(ALL); }

    public static int count() { return ALL.size(); }

    public static CarDef byIndex(int i) { return ALL.get(Math.max(0, Math.min(ALL.size() - 1, i))); }

    public static CarDef byId(String id) {
        for (CarDef d : ALL) if (d.id.equals(id)) return d;
        return null;
    }

    public static CarDef byItemId(String itemId) {
        for (CarDef d : ALL) if (d.itemId.equals(itemId)) return d;
        return null;
    }

    /** Cars a dealer sells: every class except services, cheap classes first, each class by price. */
    public static List<CarDef> sellable() {
        List<CarDef> out = new ArrayList<>();
        for (CarDef d : ALL) if (d.cls != CarClass.SERVICE && !d.id.equals(SCRAP)) out.add(d);
        out.sort((a, b) -> a.cls != b.cls ? a.cls.compareTo(b.cls) : Integer.compare(a.price, b.price));
        return out;
    }

    /** How many entries of {@link #sellable()} a dealer in a city of this tier (0 poor, 1 middle, 2 rich) offers. */
    public static int dealerCount(int tier) {
        int n = 0;
        for (CarDef d : sellable()) if (d.cls.minTier <= tier) n++;
        return n;
    }

    /** A car for street traffic or a parking space: the richer the city, the dearer the cars. */
    public static CarDef randomFor(Random r, int tier) {
        int[] w = switch (Math.max(0, Math.min(2, tier))) {
            case 0 -> new int[]{80, 18, 2, 0, 0};
            case 1 -> new int[]{38, 40, 17, 4, 1};
            default -> new int[]{10, 28, 32, 20, 10};
        };
        int total = 0;
        for (int x : w) total += x;
        int roll = r.nextInt(total), k = 0;
        while (k < w.length - 1 && roll >= w[k]) roll -= w[k++];
        CarClass cls = CarClass.values()[k];
        List<CarDef> pool = new ArrayList<>();
        for (CarDef d : ALL) if (d.cls == cls && !d.id.equals(SCRAP) && !d.id.equals(FUEL_TANKER)) pool.add(d);
        return pool.get(r.nextInt(pool.size()));
    }

    /** The service vehicles: "police", "ambulance", "fire_truck". */
    public static CarDef service(String id) {
        CarDef d = byId(id);
        if (d == null) throw new IllegalArgumentException("no service car " + id);
        return d;
    }
}
