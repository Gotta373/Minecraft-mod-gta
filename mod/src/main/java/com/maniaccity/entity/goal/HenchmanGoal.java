package com.maniaccity.entity.goal;

import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.UUID;

/**
 * A hired henchman: sticks to the boss, hits whoever hurt the boss, and scrubs blood off the ground nearby.
 * Dismissed (or unpaid) henchmen are released when the crew list no longer contains them.
 */
public class HenchmanGoal extends Goal {
    private final CitizenEntity c;
    @Nullable private ServerPlayer boss;
    @Nullable private BlockPos blood;
    private int clock;

    public HenchmanGoal(CitizenEntity c) {
        this.c = c;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        UUID b = c.getBoss();
        if (b == null || !(c.level() instanceof ServerLevel sl) || c.isPassenger()) return false;
        boss = sl.getServer().getPlayerList().getPlayer(b);
        return boss != null && boss.isAlive() && boss.level() == c.level();
    }

    @Override
    public boolean canContinueToUse() {
        return c.getBoss() != null && boss != null && boss.isAlive() && boss.level() == c.level() && !c.isPassenger();
    }

    @Override
    public void tick() {
        if (boss == null || !(c.level() instanceof ServerLevel sl)) return;
        if (++clock % 100 == 0) { // still on the payroll?
            if (!PlayerData.get(sl.getServer()).profile(boss.getUUID()).crew.contains(c.getUUID())) {
                c.setBoss(null);
                return;
            }
        }
        double d2 = c.distanceToSqr(boss);
        if (d2 > 1600.0D) {
            c.getNavigation().stop();
            c.moveTo(boss.getX() + 1.5D, boss.getY(), boss.getZ() + 1.5D);
            return;
        }
        // protect the boss
        LivingEntity foe = boss.getLastHurtByMob();
        if (foe != null && foe.isAlive() && foe != c && !(foe instanceof Player) && c.distanceToSqr(foe) < 400.0D
            && boss.tickCount - boss.getLastHurtByMobTimestamp() < 200) {
            if (c.distanceToSqr(foe) < 6.25D) {
                c.getNavigation().stop();
                if (clock % 15 == 0) foe.hurt(sl.damageSources().mobAttack(c), 4.0F);
            } else if (clock % 10 == 0) {
                c.getNavigation().moveTo(foe, 1.25D);
            }
            return;
        }
        // clean up blood near the boss
        if (clock % 20 == 0 && blood == null) blood = findBlood(sl);
        if (blood != null) {
            if (!sl.getBlockState(blood).is(ModBlocks.BLOOD.get())) {
                blood = null;
            } else if (c.distanceToSqr(blood.getX() + 0.5D, blood.getY(), blood.getZ() + 0.5D) < 6.0D) {
                sl.removeBlock(blood, false);
                blood = null;
            } else if (clock % 10 == 0) {
                c.getNavigation().moveTo(blood.getX() + 0.5D, blood.getY(), blood.getZ() + 0.5D, 1.0D);
            }
            return;
        }
        // follow
        if (d2 > 36.0D) {
            if (clock % 10 == 0) c.getNavigation().moveTo(boss, d2 > 144.0D ? 1.3D : 1.0D);
        } else if (d2 < 9.0D) {
            c.getNavigation().stop();
        }
    }

    @Nullable
    private BlockPos findBlood(ServerLevel sl) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        BlockPos o = boss.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-8, -2, -8), o.offset(8, 2, 8))) {
            if (sl.getBlockState(p).is(ModBlocks.BLOOD.get())) {
                double d = p.distSqr(c.blockPosition());
                if (d < bd) { bd = d; best = p.immutable(); }
            }
        }
        return best;
    }

    @Override
    public void stop() {
        c.getNavigation().stop();
        blood = null;
    }
}
