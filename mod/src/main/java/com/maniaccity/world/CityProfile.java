package com.maniaccity.world;

import com.maniaccity.data.CityInfo;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What kind of city this is: how rich, who rules it and which era it lives in. Fully derived from the city seed,
 * so the generator, the runtime and the growth code all agree without extra saved data.
 */
public final class CityProfile {
    public enum Era { MEDIEVAL, EARLY_1900, MODERN, STEAMPUNK, FUTURE }

    /** Architecture and street culture. GERMAN: half-timbered houses, red roofs, church and market square. */
    public enum Culture { GENERIC, GERMAN }

    /** Head of state: DEMOCRACY mayor, REPUBLIC president, MONARCHY king, DICTATORSHIP leader of a fictional police state. */
    public enum Regime { DEMOCRACY, REPUBLIC, MONARCHY, DICTATORSHIP, ANARCHY }

    public final int tier;            // 0 poor, 1 middle, 2 rich
    public final boolean capital;     // a rich capital has no bad districts at all
    public final Regime regime;
    public final Era era;
    public final Culture culture;
    /** Glass skyscrapers downtown. Not every city: never medieval or steampunk, rare in 1900s cities. */
    public final boolean skyline;
    private final int[][] lots = new int[CityLayout.GRID][CityLayout.GRID];

    private static final Map<Long, CityProfile> CACHE = new ConcurrentHashMap<>();

    public static void clearCache() { CACHE.clear(); }

    public int trafficCapacity(){
        return 28+tier*8+(capital?8:0)+(era==Era.FUTURE?4:era==Era.MEDIEVAL?-4:0)-(lawless()?3:0);
    }

    public static CityProfile of(CityInfo info) {
        return CACHE.computeIfAbsent(info.seed(), s -> new CityProfile(s));
    }

    private CityProfile(long seed) {
        Random r = new Random(seed ^ 0x50524F46494C45L);
        int t = r.nextInt(100);
        int tier0 = t < 25 ? 0 : t < 70 ? 1 : 2;
        int rg = r.nextInt(100);
        Regime reg = rg < 38 ? Regime.DEMOCRACY : rg < 56 ? Regime.REPUBLIC : rg < 70 ? Regime.MONARCHY : rg < 82 ? Regime.DICTATORSHIP : Regime.ANARCHY;
        if (reg == Regime.ANARCHY) tier0 = 0;
        int e = r.nextInt(100);
        Era era0 = e < 40 ? Era.MODERN : e < 70 ? Era.EARLY_1900 : e < 80 ? Era.MEDIEVAL : e < 90 ? Era.STEAMPUNK : Era.FUTURE;
        if (reg == Regime.DICTATORSHIP) {
            // a police state keeps everything under control: never poor on the surface, never exotic
            tier0 = Math.max(1, tier0);
            era0 = e < 60 ? Era.MODERN : Era.EARLY_1900;
        }
        int cu = r.nextInt(100);
        Culture cul = cu < 30 ? Culture.GERMAN : Culture.GENERIC;
        if (cul == Culture.GERMAN && reg == Regime.DICTATORSHIP) {
            // the fictional police state has nothing to do with any real country: a German-style city is a republic or a democracy
            reg = r.nextBoolean() ? Regime.REPUBLIC : Regime.DEMOCRACY;
        }
        this.tier = tier0;
        this.regime = reg;
        this.era = era0;
        this.culture = cul;
        this.capital = tier == 2 && r.nextInt(100) < 35;
        // a separate random stream: adding the skyline flag must not change anything else of an existing seed
        Random sky = new Random(seed ^ 0x534B594C494E45L);
        int skyChance = switch (era0) { case FUTURE -> 90; case MODERN -> 55; case EARLY_1900 -> 15; default -> 0; };
        if (tier0 == 0) skyChance /= 2;
        if (this.capital && skyChance > 0) skyChance = Math.max(skyChance, 85);
        if (reg == Regime.ANARCHY) skyChance = 0;
        this.skyline = sky.nextInt(100) < skyChance;
        int mid = CityLayout.GRID / 2;
        for (int row = 0; row < CityLayout.GRID; row++) {
            for (int col = 0; col < CityLayout.GRID; col++) {
                double d = Math.hypot(col - mid, row - mid);
                int w;
                if (d <= 2.15D) {
                    w = tier == 0 ? 1 : 2;                               // bustling downtown core
                } else if (d <= 3.15D) {
                    w = tier == 0 ? (r.nextInt(100) < 40 ? 0 : 1) : (tier == 2 && r.nextInt(100) < 55 ? 2 : 1);
                } else if (d <= 3.95D) {
                    w = tier == 2 && capital ? 1 : (tier == 0 ? 0 : (r.nextInt(100) < 65 ? 0 : 1));
                } else {
                    w = (capital && r.nextInt(100) < 50) ? 1 : 0;        // outer ghetto / slums
                }
                if (reg == Regime.DICTATORSHIP) w = Math.max(1, w);
                if (reg == Regime.ANARCHY) w = 0;
                lots[row][col] = w;
            }
        }
    }

    /** Wealth of a lot (raw grid index 0..4): 0 slum or ghetto, 1 ordinary, 2 rich. */
    public int lotWealth(int col, int row) {
        int m = CityLayout.GRID - 1;
        return lots[Math.max(0, Math.min(m, row))][Math.max(0, Math.min(m, col))];
    }

    public boolean german() { return culture == Culture.GERMAN; }

    public boolean policeState() { return regime == Regime.DICTATORSHIP; }

    public boolean lawless() { return regime == Regime.ANARCHY; }

    /** Fire station and hospital only exist in districts that can afford them (never in lawless cities). */
    public boolean hasFire() { return !lawless() && lotWealth(4, 5) > 0; }
    public boolean hasHospital() { return !lawless() && lotWealth(6, 5) > 0; }

    public String key() { return regime.name().toLowerCase() + "." + era.name().toLowerCase() + "." + tier; }
}
