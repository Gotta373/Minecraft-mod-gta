package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.world.PedestrianService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.UUID;

/**
 * A street pedestrian. A leader (or a person alone) walks from sidewalk spot to sidewalk spot, stops now and then to look
 * around or chat, and eventually wanders off. Companions keep beside their leader and stop when the leader stops.
 * Everybody disappears when no player is near.
 */
public class PedestrianGoal extends Goal {
    private static final double[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final CitizenEntity c;
    private BlockPos dest;
    private int walkTicks, pause, legs, repath, age;

    public PedestrianGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return c.getPersistentData().contains(PedestrianService.KEY) && !c.isBound() && !c.isTalking();
    }

    @Override
    public boolean canContinueToUse() { return c.isAlive() && !c.isBound() && !c.isTalking(); }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void stop() { c.getNavigation().stop(); }

    @Override
    public void tick() {
        age++;
        if (age % 40 == 0) {
            Player near = c.level().getNearestPlayer(c, 120.0D);
            if (near == null) { PedestrianService.despawn(c); return; }
        }
        if (follow()) return;
        if (pause > 0) { pause--; idle(); return; }
        if (dest == null) {
            if (legs >= 4 + c.getRandom().nextInt(4) && c.level().getNearestPlayer(c, 40.0D) == null) {
                PedestrianService.despawn(c);
                return;
            }
            dest = pick();
            walkTicks = 0;
            repath = 0;
            if (dest == null) { pause = 40; return; }
        }
        walkTicks++;
        double dx = c.getX() - (dest.getX() + 0.5D), dz = c.getZ() - (dest.getZ() + 0.5D);
        if (dx * dx + dz * dz < 2.5D || walkTicks > 700) {
            dest = null;
            legs++;
            c.getNavigation().stop();
            pause = c.getRandom().nextInt(100) < 35 ? 60 + c.getRandom().nextInt(160) : 8 + c.getRandom().nextInt(25);
            return;
        }
        if (--repath <= 0 || c.getNavigation().isDone()) {
            repath = 30;
            c.getNavigation().moveTo(dest.getX() + 0.5D, dest.getY(), dest.getZ() + 0.5D, 0.85D);
        }
    }

    /** Companion behaviour. Returns true when this NPC follows somebody (and so does nothing else). */
    private boolean follow() {
        var d = c.getPersistentData();
        if (!d.hasUUID(PedestrianService.LEADER)) return false;
        UUID id = d.getUUID(PedestrianService.LEADER);
        Entity e = c.level() instanceof ServerLevel sl ? sl.getEntity(id) : null;
        if (!(e instanceof CitizenEntity lead) || !lead.isAlive()) {
            d.remove(PedestrianService.LEADER); // the leader is gone: walk on alone
            return false;
        }
        double dist = c.distanceTo(lead);
        if (dist > 40.0D) { // lost the leader
            d.remove(PedestrianService.LEADER);
            return false;
        }
        if (dist > 2.6D) {
            if (--repath <= 0 || c.getNavigation().isDone()) {
                repath = 12;
                c.getNavigation().moveTo(lead, dist > 7.0D ? 1.15D : 0.9D);
            }
        } else {
            c.getNavigation().stop();
            c.getLookControl().setLookAt(lead, 30.0F, 30.0F);
        }
        return true;
    }

    private void idle() {
        c.getNavigation().stop();
        Player p = c.level().getNearestPlayer(c, 5.0D);
        if (p != null) c.getLookControl().setLookAt(p, 20.0F, 20.0F);
    }

    /** A sidewalk spot 10 to 46 blocks along a street (north, south, east or west). */
    private BlockPos pick() {
        if (!(c.level() instanceof ServerLevel sl)) return null;
        var r = c.getRandom();
        for (int i = 0; i < 12; i++) {
            double[] dir = DIRS[r.nextInt(DIRS.length)];
            int dist = 10 + r.nextInt(37);
            int x = (int) Math.floor(c.getX() + dir[0] * dist), z = (int) Math.floor(c.getZ() + dir[1] * dist);
            BlockPos p = PedestrianService.sidewalkAt(sl, x, z);
            if (p != null) return p;
        }
        return null;
    }
}
