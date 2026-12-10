package com.maniaccity.civic;

import com.maniaccity.civic.CivicData.City;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.GrowthMechanic;
import com.maniaccity.util.Levels;
import com.maniaccity.world.PlotBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the citizens go during an election (the street booths) and a rally (the square in front of the town hall).
 * CivicMechanic refreshes the sites every few seconds; CivicGoal asks {@link #taskFor} what a citizen should do.
 * Only the citizens that are loaded walk, the rest of the city is counted in bulk (see Elections).
 */
public final class CivicTasks {
    private CivicTasks() {}

    public static final int VOTE = 1, RALLY = 2;
    private static final String VOTED = "civic_voted", RALLY_TAG = "civic_rally";

    public record Task(int kind, BlockPos pos) {}

    private static final class Site {
        String dim = "";
        int ox, oz;
        long electionId;
        final List<BlockPos> booths = new ArrayList<>();
        final int[] turnout = new int[3];
        @Nullable BlockPos rally;
        int protestId, rallyLimit, joined;
    }

    private static final Map<String, Site> SITES = new HashMap<>();

    public static void clear() {
        SITES.clear();
    }

    public static BlockPos rallyPoint(CityInfo info, GrowthData.Growth g) {
        GrowthData.Plot th = g.townHall();
        if (th == null) return BlockPos.containing(info.center());
        return GrowthMechanic.pos(info, th, PlotBuilder.front(th.type, th.facing()));
    }

    /** Rebuilds the site of one city from its civic state. */
    public static void update(CityInfo info, GrowthData.Growth g, City c) {
        String key = Civic.key(info);
        boolean voting = c.election.phase == 2;
        CivicData.Protest pr = c.activeProtest();
        boolean rally = pr != null && pr.stage == 1;
        if (!voting && !rally) {
            SITES.remove(key);
            return;
        }
        Site s = SITES.computeIfAbsent(key, k -> new Site());
        s.dim = info.dim();
        s.ox = info.ox();
        s.oz = info.oz();
        s.booths.clear();
        if (voting) {
            s.electionId = c.election.id;
            for (long l : c.election.booths) s.booths.add(BlockPos.of(l));
            s.turnout[0] = Elections.turnoutPercent(c, Civic.POOR);
            s.turnout[1] = Elections.turnoutPercent(c, Civic.MIDDLE);
            s.turnout[2] = Elections.turnoutPercent(c, Civic.RICH);
        } else {
            s.electionId = -1;
        }
        if (rally) {
            if (s.protestId != pr.id) {
                s.protestId = pr.id;
                s.joined = 0;
            }
            s.rally = rallyPoint(info, g);
            s.rallyLimit = Math.max(4, Math.min(25, pr.size / 3));
        } else {
            s.rally = null;
            s.protestId = 0;
        }
    }

    private static boolean eligible(CitizenEntity c) {
        if (c.getProfession().isLaw() || c.isBound() || c.isTalking() || c.isManiac() || c.getBoss() != null) return false;
        if (c.getProfession().isFamous()) return false;
        if (c.getPersistentData().contains("MallKey")) return false; // mall visitors and staff keep to the mall
        return Civic.classOf(c) >= 0;
    }

    @Nullable
    private static Site siteOf(CitizenEntity c) {
        if (SITES.isEmpty() || !(c.level() instanceof ServerLevel level)) return null;
        String dim = Levels.dimOf(level);
        for (Site s : SITES.values()) {
            if (s.dim.equals(dim) && c.getX() >= s.ox - 12 && c.getX() < s.ox + CityInfo.SIZE + 12 && c.getZ() >= s.oz - 12 && c.getZ() < s.oz + CityInfo.SIZE + 12) return s;
        }
        return null;
    }

    /** What a citizen does right now for the city, or null. */
    @Nullable
    public static Task taskFor(CitizenEntity c) {
        Site s = siteOf(c);
        if (s == null || !eligible(c)) return null;
        int cls = Civic.classOf(c);
        if (!s.booths.isEmpty() && c.level().isDay() && c.getPersistentData().getLong(VOTED) != s.electionId) {
            int roll = Math.floorMod(c.getUUID().hashCode() ^ (int) s.electionId, 100);
            if (roll < s.turnout[cls]) {
                BlockPos best = null;
                double bd = 100.0D * 100.0D;
                for (BlockPos b : s.booths) {
                    double d = b.distSqr(c.blockPosition());
                    if (d < bd) {
                        bd = d;
                        best = b;
                    }
                }
                if (best != null) return new Task(VOTE, best);
            }
        }
        if (s.rally != null && cls != Civic.RICH) {
            if (c.getPersistentData().getInt(RALLY_TAG) == s.protestId) return new Task(RALLY, s.rally);
            int roll = Math.floorMod(c.getUUID().hashCode() * 31 + s.protestId, 100);
            if (roll < 40 && s.joined < s.rallyLimit && c.distanceToSqr(s.rally.getX(), s.rally.getY(), s.rally.getZ()) < 90.0D * 90.0D) {
                s.joined++;
                c.getPersistentData().putInt(RALLY_TAG, s.protestId);
                return new Task(RALLY, s.rally);
            }
        }
        return null;
    }

    public static boolean stillActive(CitizenEntity c, int kind) {
        Site s = siteOf(c);
        if (s == null) return false;
        if (kind == VOTE) return !s.booths.isEmpty() && c.getPersistentData().getLong(VOTED) != s.electionId;
        return s.rally != null && c.getPersistentData().getInt(RALLY_TAG) == s.protestId;
    }

    public static void markVoted(CitizenEntity c, long electionId) {
        c.getPersistentData().putLong(VOTED, electionId);
    }

    /** The rally is over: the people go home. When it was crushed with firearms, some of them do not. */
    public static void endRally(ServerLevel level, CityInfo info, GrowthData.Growth g, int kills, boolean shot) {
        BlockPos at = rallyPoint(info, g);
        List<CitizenEntity> crowd = level.getEntitiesOfClass(CitizenEntity.class, new net.minecraft.world.phys.AABB(at).inflate(40.0D, 12.0D, 40.0D),
            x -> x.isAlive() && x.getPersistentData().getInt(RALLY_TAG) > 0);
        int left = kills;
        if (shot) {
            for (int i = 0; i < 4; i++) {
                level.playSound(null, at, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 4.0F, 0.7F + 0.1F * i);
            }
            level.sendParticles(ParticleTypes.CRIT, at.getX() + 0.5D, at.getY() + 1.5D, at.getZ() + 0.5D, 30, 3.0D, 1.0D, 3.0D, 0.2D);
        }
        for (CitizenEntity x : crowd) {
            x.getPersistentData().remove(RALLY_TAG);
            x.gesture(CitizenEntity.GESTURE_FLEE, 100);
            if (left > 0 && shot) {
                left--;
                x.getPersistentData().putBoolean("civic_natural", true);
                x.hurt(level.damageSources().generic(), 1000.0F);
            }
        }
        Site s = SITES.get(Civic.key(info));
        if (s != null) {
            s.rally = null;
            s.protestId = 0;
        }
    }

    /** True when the entity is one of the citizens who joined the current rally. */
    public static boolean inRally(Entity e) {
        return e.getPersistentData().getInt(RALLY_TAG) > 0;
    }
}
