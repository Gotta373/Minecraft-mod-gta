package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** How far each city has grown, who rules it, its budget, stock of materials and road projects. */
public class GrowthData extends SavedData {
    private static final String NAME = "maniaccity_growth";

    public static class Plot {
        public int ring = 1, side, k, type, stage;
        /** True when placed freely on the planner map at (cx, cz) relative to city origin. */
        public boolean custom;
        public int cx, cz;
        /** 0 ruin, 1 cheap, 2 standard (default), 3 renovated: how the finished building looks, see Weathering. */
        public int quality = 2;
        /** Direction the front door looks (0..3, like side); -1 = towards the road of the side. Set in the planner map. */
        public int face = -1;

        public int facing() { return face >= 0 ? face : side; }
        public long stageAt, startedAt;
        @Nullable public UUID builder;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Ring", ring); t.putInt("Side", side); t.putInt("K", k); t.putInt("Type", type); t.putInt("Stage", stage); t.putInt("Q", quality); t.putInt("Face", face);
            if (custom) { t.putBoolean("Custom", true); t.putInt("CX", cx); t.putInt("CZ", cz); }
            t.putLong("At", stageAt); t.putLong("Start", startedAt);
            if (builder != null) t.putUUID("B", builder);
            return t;
        }

        static Plot load(CompoundTag t) {
            Plot p = new Plot();
            p.ring = t.contains("Ring") ? t.getInt("Ring") : 1;
            p.side = t.getInt("Side"); p.k = t.getInt("K"); p.type = t.getInt("Type"); p.stage = t.getInt("Stage");
            p.quality = t.contains("Q") ? t.getInt("Q") : 2;
            p.face = t.contains("Face") ? t.getInt("Face") : -1;
            p.custom = t.getBoolean("Custom"); p.cx = t.getInt("CX"); p.cz = t.getInt("CZ");
            p.stageAt = t.getLong("At"); p.startedAt = t.getLong("Start");
            if (t.hasUUID("B")) p.builder = t.getUUID("B");
            return p;
        }
    }

    public static class Growth {
        public int lastDay = -1;
        public final List<Plot> plots = new ArrayList<>();
        // government
        @Nullable public UUID ruler;           // the NPC at the head of the state
        @Nullable public UUID playerRuler;     // a player who took over
        public boolean vacant;
        public int vacantDay;
        public long treasury = -1;
        public int tax = 10;
        // economy
        public int bricks = 150, planks = 100, steel = 10;
        public int builders = 2;
        public final int[] zones = {-1, -1, -1, -1};
        public int roadMask;
        /** Unpaved chunks of the first road outside the town hall. Old cities already paved it. */
        public final List<Long> hallFrontage = new ArrayList<>();
        /** Class of the ring roads of new districts: 0 destroyed .. 3 premium (2 = like the streets). */
        public int roadClass = 2;
        /** Player-drawn custom roads: {x1, z1, x2, z2, quality} relative to city origin. */
        public final List<int[]> customRoads = new ArrayList<>();
        public final List<String> queue = new ArrayList<>();
        public long lastStart = -1000000L;
        // road to a neighbour
        @Nullable public String roadTarget;
        public int roadTx, roadTz, roadProgress, roadLength;
        public boolean roadDone;
        /** Rich cities automatically generate a connected suburb once. */
        public boolean suburbBuilt;
        // Replacements are owed only for actual losses; unloading a unit never creates a vacancy.
        public final int[] vacancies = new int[4];
        public final long[] recruitAt = new long[4];
        public long nextRaid;
        public boolean hallEntryChecked;
        public int guardPosts;
        public final java.util.Set<Long> canteensChecked = new java.util.HashSet<>();
        public int marketStalls;
        public final java.util.Set<Long> drainedChunks = new java.util.HashSet<>();
        /** Earlier full cleanup already ran here; upgrading these chunks must only repair vegetation. */
        public final java.util.Set<Long> priorDrainageChunks = new java.util.HashSet<>();
        public final java.util.Set<Long> relocatedFlats = new java.util.HashSet<>();

        @Nullable public Plot active() {
            for (Plot p : plots) if (p.stage < 4) return p;
            return null;
        }

        public int activeCount() {
            int n = 0;
            for (Plot p : plots) if (p.stage < 4) n++;
            return n;
        }

        public int count(int type) {
            int n = 0;
            for (Plot p : plots) if (p.type == type && p.stage >= 4) n++;
            return n;
        }

        @Nullable public Plot townHall() {
            for (Plot p : plots) if (p.type == 10) return p;
            return null;
        }
    }

    public final Map<String, Growth> cities = new HashMap<>();

    public static GrowthData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GrowthData::load, GrowthData::new, NAME);
    }

    public static String key(CityInfo i) {
        return i.dim() + "|" + i.ox() + "|" + i.oz();
    }

    public Growth of(CityInfo info) {
        return cities.computeIfAbsent(key(info), k -> new Growth());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        cities.forEach((k, g) -> {
            CompoundTag t = new CompoundTag();
            t.putString("K", k); t.putInt("Day", g.lastDay);
            ListTag pl = new ListTag();
            for (Plot p : g.plots) pl.add(p.save());
            t.put("Plots", pl);
            if (g.ruler != null) t.putUUID("Ruler", g.ruler);
            if (g.playerRuler != null) t.putUUID("PRuler", g.playerRuler);
            t.putBoolean("Vacant", g.vacant); t.putInt("VacantDay", g.vacantDay);
            t.putLong("Treasury", g.treasury); t.putInt("Tax", g.tax);
            t.putInt("Bricks", g.bricks); t.putInt("Planks", g.planks); t.putInt("Steel", g.steel);
            t.putInt("Builders", g.builders);
            t.putIntArray("Zones", g.zones);
            t.putInt("RoadMask", g.roadMask); t.putInt("RoadClass", g.roadClass); t.putLong("LastStart", g.lastStart);
            if (!g.hallFrontage.isEmpty()) t.putLongArray("HallFrontage", g.hallFrontage);
            ListTag cr = new ListTag();
            for (int[] seg : g.customRoads) cr.add(new net.minecraft.nbt.IntArrayTag(seg));
            t.put("CustomRoads", cr);
            ListTag q = new ListTag();
            for (String s : g.queue) q.add(StringTag.valueOf(s));
            t.put("Queue", q);
            if (g.roadTarget != null) t.putString("RoadTarget", g.roadTarget);
            t.putInt("RTx", g.roadTx); t.putInt("RTz", g.roadTz); t.putInt("RProg", g.roadProgress); t.putInt("RLen", g.roadLength);
            t.putBoolean("RDone", g.roadDone);
            t.putBoolean("Suburb", g.suburbBuilt);
            t.putIntArray("Vacancies", g.vacancies);
            t.putLongArray("RecruitAt", g.recruitAt);
            t.putLong("NextRaid", g.nextRaid);
            t.putBoolean("HallEntry13", g.hallEntryChecked);
            t.putInt("GuardPosts", g.guardPosts);
            t.putLongArray("Canteens13", new ArrayList<>(g.canteensChecked));
            t.putInt("Market15",g.marketStalls);
            t.putLongArray("Drainage15",new ArrayList<>(g.priorDrainageChunks));
            t.putLongArray("Drainage155",new ArrayList<>(g.drainedChunks));
            t.putLongArray("RelocatedFlats13", new ArrayList<>(g.relocatedFlats));
            list.add(t);
        });
        tag.put("Cities", list);
        return tag;
    }

    public static GrowthData load(CompoundTag tag) {
        GrowthData d = new GrowthData();
        for (Tag x : tag.getList("Cities", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Growth g = new Growth();
            g.lastDay = t.getInt("Day");
            int[] vacancies = t.getIntArray("Vacancies");
            long[] recruits = t.getLongArray("RecruitAt");
            System.arraycopy(vacancies, 0, g.vacancies, 0, Math.min(4, vacancies.length));
            System.arraycopy(recruits, 0, g.recruitAt, 0, Math.min(4, recruits.length));
            g.nextRaid = t.getLong("NextRaid");
            g.hallEntryChecked = t.getBoolean("HallEntry13");
            g.guardPosts = t.getInt("GuardPosts");
            g.marketStalls=t.getInt("Market15");
            // Revisit old Drainage15 chunks once, without repeating their liquid/portal cleanup.
            for(long key:t.getLongArray("Drainage15"))g.priorDrainageChunks.add(key);
            for(long key:t.getLongArray("Drainage155"))g.drainedChunks.add(key);
            for (long key : t.getLongArray("Canteens13")) g.canteensChecked.add(key);
            for (long key : t.getLongArray("RelocatedFlats13")) g.relocatedFlats.add(key);
            for (Tag p : t.getList("Plots", Tag.TAG_COMPOUND)) g.plots.add(Plot.load((CompoundTag) p));
            if (t.hasUUID("Ruler")) g.ruler = t.getUUID("Ruler");
            if (t.hasUUID("PRuler")) g.playerRuler = t.getUUID("PRuler");
            g.vacant = t.getBoolean("Vacant"); g.vacantDay = t.getInt("VacantDay");
            g.treasury = t.contains("Treasury") ? t.getLong("Treasury") : -1;
            g.tax = t.contains("Tax") ? t.getInt("Tax") : 10;
            g.bricks = t.contains("Bricks") ? t.getInt("Bricks") : 150;
            g.planks = t.contains("Planks") ? t.getInt("Planks") : 100;
            g.steel = t.contains("Steel") ? t.getInt("Steel") : 10;
            g.builders = t.contains("Builders") ? t.getInt("Builders") : 2;
            int[] z = t.getIntArray("Zones");
            for (int i = 0; i < 4 && i < z.length; i++) g.zones[i] = z[i];
            g.roadMask = t.getInt("RoadMask"); g.roadClass = t.contains("RoadClass") ? t.getInt("RoadClass") : 2; g.lastStart = t.contains("LastStart") ? t.getLong("LastStart") : -1000000L;
            for (long chunk : t.getLongArray("HallFrontage")) g.hallFrontage.add(chunk);
            for (Tag s : t.getList("CustomRoads", Tag.TAG_INT_ARRAY)) {
                int[] arr = ((net.minecraft.nbt.IntArrayTag) s).getAsIntArray();
                if (arr.length >= 5) g.customRoads.add(arr);
            }
            for (Tag s : t.getList("Queue", Tag.TAG_STRING)) g.queue.add(s.getAsString());
            if (t.contains("RoadTarget")) g.roadTarget = t.getString("RoadTarget");
            g.roadTx = t.getInt("RTx"); g.roadTz = t.getInt("RTz"); g.roadProgress = t.getInt("RProg"); g.roadLength = t.getInt("RLen");
            g.roadDone = t.getBoolean("RDone");
            g.suburbBuilt = t.getBoolean("Suburb");
            d.cities.put(t.getString("K"), g);
        }
        return d;
    }
}
