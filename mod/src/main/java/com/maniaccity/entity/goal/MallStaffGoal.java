package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mall.MallService;
import com.maniaccity.world.Mall;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

/** Sellers stand at their counter; guards walk their rounds. Both go home at closing time. */
public class MallStaffGoal extends MallGoalBase {
    private int wait;
    private int[] round;

    public MallStaffGoal(CitizenEntity c) { super(c); }

    @Override
    public void tick() {
        if (closed()) { goHome(); return; }
        resetLeave();
        String role = c.getPersistentData().getString(MallService.ROLE);
        if (role.startsWith("shop:")) seller(Integer.parseInt(role.substring(5)));
        else guard();
    }

    private void seller(int i) {
        if (i < 0 || i >= Mall.SHOPS.size()) return;
        Mall.Shop s = Mall.SHOPS.get(i);
        BlockPos stand = pt(s.x(), s.y(), s.z());
        double dx = c.getX() - (stand.getX() + 0.5D), dz = c.getZ() - (stand.getZ() + 0.5D);
        if (dx * dx + dz * dz > 0.64D || Math.abs(c.getY() - stand.getY()) > 0.6D) { // pushed or climbed onto the counter
            c.getNavigation().stop();
            c.moveTo(stand.getX() + 0.5D, stand.getY(), stand.getZ() + 0.5D, s.yaw(), 0.0F);
            c.setDeltaMovement(0, 0, 0);
            return;
        }
        c.getNavigation().stop();
        Player p = c.level().getNearestPlayer(c, 4.0D);
        if (p != null) c.getLookControl().setLookAt(p, 30.0F, 30.0F);
        else face(s.yaw());
    }

    private void guard() {
        if (round == null) {
            int g = 0;
            String role = c.getPersistentData().getString(MallService.ROLE);
            try { g = Integer.parseInt(role.substring(role.indexOf(':') + 1)); } catch (RuntimeException ignored) { }
            int[][] posts = role.startsWith("police:") ? Mall.POLICE_POSTS : Mall.GUARD_POSTS;
            round = posts[Math.floorMod(g, posts.length)];
        }
        BlockPos to = pt(round);
        if (!arrived(to, 1.0D) && walkTicks < 500) { walkTo(to, 0.8D); return; }
        c.getNavigation().stop();
        if (wait <= 0) wait = 80 + c.getRandom().nextInt(120);
        if (--wait <= 0) {
            round = Mall.PATROL[c.getRandom().nextInt(Mall.PATROL.length)];
            target = null;
        }
    }
}
