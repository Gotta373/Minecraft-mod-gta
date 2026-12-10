package com.maniaccity.util;

import com.maniaccity.Tuning;
import com.maniaccity.data.PlayerData;

/** Petrol price follows the city-wide stock: plenty of oil sold to stations makes it cheap, drivers drain it. */
public final class OilMarket {
    private OilMarket() {}

    public static int pricePerLiter(PlayerData pd) {
        float s = pd.fuelStock;
        return s < 50 ? 4 : s < 150 ? 3 : s < 300 ? 2 : 1;
    }

    /** What a station pays for one barrel. */
    public static int barrelPrice(PlayerData pd) {
        return pricePerLiter(pd) * Tuning.LITERS_PER_BARREL * 7 / 10;
    }

    public static void stockIn(PlayerData pd, int barrels) {
        pd.fuelStock = Math.min(1000.0F, pd.fuelStock + barrels * Tuning.LITERS_PER_BARREL);
        pd.setDirty();
    }

    public static void stockOut(PlayerData pd, int liters) {
        pd.fuelStock = Math.max(0.0F, pd.fuelStock - liters);
        pd.setDirty();
    }
}
