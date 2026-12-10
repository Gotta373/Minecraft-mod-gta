package com.maniaccity.world;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the shopping mall of a city stands. A new city uses {@link CityLayout#defaultMallSite}. A city that already
 * existed in a save from 0.15.2 or older keeps every block it has: its mall goes on a lot with no built chunk yet,
 * or the city gets no mall. That choice is made once, saved in {@link CityData}, and read here by the generator.
 */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class MallSites {
    private MallSites() {}

    /** Value: col * 16 + row, or -1 for "no mall". */
    private static final Map<String, Integer> CHOSEN = new ConcurrentHashMap<>();

    public static String key(CityInfo c) { return c.dim() + "|" + c.ox() + "|" + c.oz(); }

    static int[] siteFor(CityInfo info, CityLayout.LotKind[][] grid) {
        Integer chosen = CHOSEN.get(key(info));
        if (chosen == null) return CityLayout.defaultMallSite(info.seed(), grid);
        if (chosen < 0) return null;
        return new int[]{chosen / 16, chosen % 16};
    }

    /** Called while loading the city save. Cities missing from the saved table are from an older version. */
    public static void load(CityData data, CompoundTag tag) {
        CHOSEN.clear();
        boolean legacy = !tag.contains("MallSitesV1");
        CompoundTag saved = tag.getCompound("MallSitesV1");
        for (String k : saved.getAllKeys()) CHOSEN.put(k, saved.getInt(k));
        if (legacy) for (CityInfo city : data.cities) CHOSEN.put(key(city), legacyPick(city, data));
        CityLayout.clearCache();
    }

    public static void save(CityData data, CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        for (CityInfo city : data.cities) {
            Integer v = CHOSEN.get(key(city));
            if (v != null) saved.putInt(key(city), v);
        }
        tag.put("MallSitesV1", saved);
    }

    public static void reset() {
        CHOSEN.clear();
    }

    /** The default lot if none of its chunks is built yet, else another untouched candidate, else none. */
    private static int legacyPick(CityInfo city, CityData data) {
        CityLayout.LotKind[][] grid = CityLayout.baseOuter(city.seed());
        int[] first = CityLayout.defaultMallSite(city.seed(), grid);
        if (first == null) return -1;
        java.util.List<int[]> order = new java.util.ArrayList<>();
        order.add(first);
        for (int[] s : CityLayout.mallCandidates(grid)) if (s[0] != first[0] || s[1] != first[1]) order.add(s);
        for (int[] s : order) if (untouched(city, data, s[0], s[1])) return s[0] * 16 + s[1];
        return -1;
    }

    private static boolean untouched(CityInfo city, CityData data, int col, int row) {
        int x0 = city.ox() + CityLayout.rawX(col) - 4, z0 = city.oz() + CityLayout.rawZ(row) - 4;
        for (int cx = x0 >> 4; cx <= (x0 + 42) >> 4; cx++)
            for (int cz = z0 >> 4; cz <= (z0 + 42) >> 4; cz++)
                if (data.isChunkBuilt(city.dim() + "|" + cx + "|" + cz)) return false;
        return true;
    }

    /** Load the city save before the first chunk of a session is generated, so the generator sees the old choices. */
    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD
            && sl.getServer().getLevel(Level.OVERWORLD) != null) CityData.get(sl.getServer());
    }
}
