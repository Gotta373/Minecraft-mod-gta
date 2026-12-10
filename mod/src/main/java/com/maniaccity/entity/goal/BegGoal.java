package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.EnumSet;

/** A homeless person shuffles up to a passer-by and asks for change (right click with an empty hand to give $5). */
public class BegGoal extends Goal {
    private final CitizenEntity bum;
    @Nullable private Player target;
    private int cooldown, asked;

    public BegGoal(CitizenEntity bum) {
        this.bum = bum;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (--cooldown > 0 || !(bum.level() instanceof ServerLevel level)) return false;
        cooldown = 40;
        target = level.getNearestPlayer(bum, 9.0D);
        return target != null && !target.isSpectator() && !target.isCreative() && bum.getRandom().nextInt(3) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && target.isAlive() && bum.distanceToSqr(target) < 144.0D && asked < 200;
    }

    @Override
    public void tick() {
        if (target == null) return;
        asked++;
        bum.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (bum.distanceToSqr(target) > 6.0D) {
            if (bum.tickCount % 10 == 0) bum.getNavigation().moveTo(target, 0.7D);
        } else {
            bum.getNavigation().stop();
            if (asked % 120 == 1 && target instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("msg.maniaccity.beg", bum.getBaseName()), true);
            }
        }
    }

    @Override
    public void stop() {
        asked = 0;
        target = null;
        cooldown = 400;
    }
}
