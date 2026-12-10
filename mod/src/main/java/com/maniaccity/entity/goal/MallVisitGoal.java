package com.maniaccity.entity.goal;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mall.MallService;
import com.maniaccity.registry.ModItems;
import com.maniaccity.world.Mall;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * A mall visitor: strolls, shops at the counters, fills a cart in the hypermarket, sits down at the food court to eat
 * and goes home when the visit is over or the mall closes. Family members and partners follow their leader and sit
 * down at the same table.
 */
public class MallVisitGoal extends MallGoalBase {
    private enum Mode { IDLE, SHOP, STROLL, REST, LEAVE }

    private Mode mode = Mode.IDLE;
    private BlockPos spot;
    private float spotYaw;
    private int stay, seat = -1, aisleStops;
    private boolean stayed;

    public MallVisitGoal(CitizenEntity c) { super(c); }

    @Override
    public void stop() {
        super.stop();
        if (mode == Mode.REST) mode = Mode.IDLE;
        stayed = false;
    }

    @Override
    public void tick() {
        CompoundTag d = c.getPersistentData();
        if (d.hasUUID(MallService.LEADER)) {
            CitizenEntity leader = leader(d);
            if (leader != null) { follow(leader, d); return; }
            d.remove(MallService.LEADER); // lost the group: go home alone
            d.putLong(MallService.UNTIL, 0L);
        }
        if (mode != Mode.LEAVE && (closed() || c.level().getGameTime() > d.getLong(MallService.UNTIL))) {
            mode = Mode.LEAVE;
            d.remove(MallService.TABLE);
        }
        if (mode == Mode.LEAVE) { goHome(); return; }
        if (mode == Mode.IDLE) choose();
        act(d);
    }

    // ------------------------------------------------------------------ leader

    private void choose() {
        stayed = false;
        var r = c.getRandom();
        int roll = r.nextInt(100);
        boolean cart = c.getMallCart() > 0;
        if (cart && c.getMallCart() < 4 && roll < 70) {
            mode = Mode.SHOP;
            if (aisleStops < 3) { int[] a = Mall.AISLES[r.nextInt(Mall.AISLES.length)]; spot = pt(a); spotYaw = c.getYRot(); aisleStops++; }
            else { checkout(); aisleStops = 0; }
            stay = 60 + r.nextInt(80);
        } else if (roll < (cart ? 85 : 45)) {
            mode = Mode.SHOP;
            Mall.Shop s = Mall.SHOPS.get(r.nextInt(Mall.SHOPS.size()));
            spot = pt(s.cx(), s.cy(), s.cz());
            spotYaw = s.cyaw();
            stay = 80 + r.nextInt(120);
        } else if (roll < (cart ? 95 : 72)) {
            mode = Mode.STROLL;
            spot = pt(Mall.STROLL[r.nextInt(Mall.STROLL.length)]);
            spotYaw = r.nextFloat() * 360.0F;
            stay = 40 + r.nextInt(100);
        } else {
            seat = freeSeat();
            if (seat < 0) { mode = Mode.STROLL; spot = pt(Mall.STROLL[r.nextInt(Mall.STROLL.length)]); stay = 60; return; }
            Mall.Seat s = Mall.SEATS.get(seat);
            mode = Mode.REST;
            spot = pt(s.x(), s.y(), s.z());
            spotYaw = s.yaw();
            stay = 300 + r.nextInt(400);
        }
    }

    private void checkout() {
        Mall.Shop s = Mall.SHOPS.get(0);
        spot = pt(s.cx(), s.cy(), s.cz());
        spotYaw = s.cyaw();
    }

    private void act(CompoundTag d) {
        if (spot == null) { mode = Mode.IDLE; return; }
        if (!stayed) {
            if (arrived(spot, mode == Mode.REST ? 0.7D : 1.1D)) {
                stayed = true;
                c.getNavigation().stop();
                if (mode == Mode.REST) {
                    Mall.Seat s = Mall.SEATS.get(seat);
                    if (s.table() >= 0) d.putInt(MallService.TABLE, seat); else d.remove(MallService.TABLE);
                    if (c.getMainHandItem().isEmpty() && s.table() >= 0) c.setItemSlot(EquipmentSlot.MAINHAND, snack());
                }
            } else {
                walkTo(spot, mode == Mode.LEAVE ? 1.0D : 0.85D);
                if (walkTicks > 400) { mode = Mode.IDLE; target = null; }
                return;
            }
        }
        if (mode == Mode.REST) sit(); else face(spotYaw);
        if (mode == Mode.SHOP && stay == 20) {
            c.swing(InteractionHand.MAIN_HAND);
            if (c.getMallCart() > 0 && c.getMallCart() < 4) c.setMallCart(c.getMallCart() + 1);
        }
        if (mode == Mode.REST && c.getMainHandItem().isEdible() && c.tickCount % 50 == 0) c.swing(InteractionHand.MAIN_HAND);
        if (--stay <= 0) {
            if (mode == Mode.REST) {
                c.setMallSitting(false);
                d.remove(MallService.TABLE);
                if (c.getMainHandItem().isEdible()) c.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            mode = Mode.IDLE;
            target = null;
        }
    }

    private void sit() {
        Mall.Seat s = Mall.SEATS.get(seat);
        BlockPos p = pt(s.x(), s.y(), s.z());
        c.setPos(p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D);
        c.setDeltaMovement(0, 0, 0);
        face(s.yaw());
        if (!c.isMallSitting()) c.setMallSitting(true);
    }

    private ItemStack snack() {
        var foods = ModItems.MALL_FOODS;
        return new ItemStack(foods.get(c.getRandom().nextInt(foods.size())).get());
    }

    /** A free seat: a whole free table for a group, any free seat for somebody alone. */
    private int freeSeat() {
        boolean group = hasFollowers();
        int n = Mall.SEATS.size();
        int start = c.getRandom().nextInt(n);
        for (int k = 0; k < n; k++) {
            int i = (start + k) % n;
            Mall.Seat s = Mall.SEATS.get(i);
            if (group) {
                if (s.table() < 0 || i % 4 != 0) continue;
                boolean free = true;
                for (int j = 0; j < 4; j++) if (taken(i + j)) { free = false; break; }
                if (free) return i;
            } else if (!taken(i)) return i;
        }
        return -1;
    }

    private boolean taken(int i) {
        Mall.Seat s = Mall.SEATS.get(i);
        BlockPos p = pt(s.x(), s.y(), s.z());
        return !c.level().getEntitiesOfClass(CitizenEntity.class, new AABB(p).inflate(0.2D, 1.0D, 0.2D),
            o -> o != c && (o.isMallSitting() || o.getPersistentData().contains(MallService.TABLE))).isEmpty();
    }

    private boolean hasFollowers() {
        return !c.level().getEntitiesOfClass(CitizenEntity.class, c.getBoundingBox().inflate(24.0D),
            o -> o.getPersistentData().hasUUID(MallService.LEADER)
                && c.getUUID().equals(o.getPersistentData().getUUID(MallService.LEADER))).isEmpty();
    }

    // ------------------------------------------------------------------ follower

    private CitizenEntity leader(CompoundTag d) {
        if (!(c.level() instanceof ServerLevel sl)) return null;
        Entity e = sl.getEntity(d.getUUID(MallService.LEADER));
        return e instanceof CitizenEntity l && l.isAlive() && l.distanceToSqr(c) < 48.0D * 48.0D ? l : null;
    }

    private void follow(CitizenEntity leader, CompoundTag d) {
        CompoundTag ld = leader.getPersistentData();
        if (leader.isMallSitting() && ld.contains(MallService.TABLE)) {
            int lead = ld.getInt(MallService.TABLE);
            int mine = lead - lead % 4 + Math.min(3, Math.max(1, d.getInt(MallService.MEMBER)));
            if (mine >= 0 && mine < Mall.SEATS.size()) {
                seat = mine;
                Mall.Seat s = Mall.SEATS.get(mine);
                BlockPos p = pt(s.x(), s.y(), s.z());
                if (c.isMallSitting() || arrived(p, 0.7D)) {
                    sit();
                    if (c.getMainHandItem().isEmpty()) c.setItemSlot(EquipmentSlot.MAINHAND, snack());
                    if (c.tickCount % 60 == 0) c.swing(InteractionHand.MAIN_HAND);
                } else walkTo(p, 1.0D);
                return;
            }
        }
        if (c.isMallSitting()) {
            c.setMallSitting(false);
            if (c.getMainHandItem().isEdible()) c.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (c.distanceToSqr(leader) > 2.6D * 2.6D) {
            target = null;
            if (c.tickCount % 15 == 0 || c.getNavigation().isDone())
                c.getNavigation().moveTo(leader, leader.getNavigation().isInProgress() ? 1.05D : 0.95D);
        } else {
            c.getNavigation().stop();
            c.getLookControl().setLookAt(leader, 30.0F, 30.0F);
        }
        // the leader went home (despawned) right next to us: so do we
        if (leader.isRemoved()) MallService.despawn(c);
    }

}
