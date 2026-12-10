package com.maniaccity.mechanic;

import com.maniaccity.civic.Civic;
import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModItems;
import com.maniaccity.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A staffed entrance. The visitor asks for a passport by sneaking and using the door. */
@Mod.EventBusSubscriber(modid="maniaccity")
public final class HallAccess {
    private HallAccess() {}
    private static final String POST="HallGuardPost", PASS="HallPassCity", UNTIL="HallPassUntil";

    static void staff(ServerLevel sl, CityInfo city, GrowthData.Plot hall, GrowthData.Growth g) {
        var front=GrowthMechanic.pos(city,hall,PlotBuilder.front(hall.type,hall.facing()));
        var across=PlotBuilder.toRoad(hall.facing()).getClockWise();
        boolean military=CityProfile.of(city).policeState();
        for(int i=0;i<2;i++) {
            if ((g.guardPosts & (1<<i))!=0) continue;
            BlockPos post=front.relative(across,i==0?-2:2);
            CitizenEntity c=sl.getEntitiesOfClass(CitizenEntity.class,new AABB(front).inflate(16),
                e -> e.getProfession()==Professions.SOLDIER && front.equals(e.getHome()) && !e.getPersistentData().contains(POST))
                .stream().findFirst().orElse(null);
            if (c==null) c=GrowthMechanic.spawn(sl,post,Professions.SOLDIER,post,null);
            if (c==null) continue;
            c.setHome(post);
            c.getPersistentData().putLong(POST,post.asLong());
            c.setCustomName(Component.translatable(military?"npc.maniaccity.hall_sentry":"npc.maniaccity.hall_guard"));
            c.setCustomNameVisible(true);
            ItemStack uniform=new ItemStack(ModItems.ARMY_JACKET.get());
            ((DyeableLeatherItem)uniform.getItem()).setColor(uniform,military?0x525B41:0x203452);
            c.setItemSlot(EquipmentSlot.CHEST,uniform);
            c.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(military?ModItems.SUBMACHINE_GUN.get():ModItems.MAKAROV_PISTOL.get()));
            g.guardPosts |= 1<<i;
        }
    }

    private record Entry(CityInfo city, GrowthData.Growth growth, BlockPos front, BlockPos door, int[] box, int[] origin) {}

    private static Entry near(ServerPlayer p) {
        var sl=p.serverLevel();
        var city=Government.cityAt(sl,p.position(),CityInfo.SIZE);
        if(city==null || !(CityProfile.of(city).tier==2 || CityProfile.of(city).policeState())) return null;
        var g=GrowthData.get(sl.getServer()).cities.get(GrowthData.key(city));
        var h=g==null?null:g.townHall();
        if(h==null || h.stage<4 || p.getUUID().equals(g.playerRuler)) return null;
        BlockPos front=GrowthMechanic.pos(city,h,PlotBuilder.front(h.type,h.facing()));
        if (!p.blockPosition().closerThan(front,23)) return null;
        var guards=sl.getEntitiesOfClass(CitizenEntity.class,new AABB(front).inflate(14),
            c -> c.isAlive() && !c.isBound() && c.getPersistentData().contains(POST) && c.getHome()!=null && c.getHome().closerThan(front,5));
        return guards.isEmpty()?null:new Entry(city,g,front,front.relative(PlotBuilder.toRoad(h.facing()).getOpposite(),2),
            PlotBuilder.box(h.type,h.facing()),PlotBuilder.plotOrigin(city,h));
    }

    private static boolean admitted(ServerPlayer p, Entry e) {
        var tag=p.getPersistentData();
        return tag.getString(PASS).equals(GrowthData.key(e.city)) && tag.getLong(UNTIL)>p.level().getGameTime();
    }
    private static boolean inside(ServerPlayer p, Entry e) {
        int x=p.getBlockX()-e.origin[0], z=p.getBlockZ()-e.origin[1], y=p.getBlockY()-e.city.gy();
        return x>e.box[0] && x<e.box[2] && z>e.box[1] && z<e.box[3] && y>=0 && y<=4;
    }

    @SubscribeEvent public static void door(PlayerInteractEvent.RightClickBlock ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || p.isSpectator()
            || !(ev.getLevel().getBlockState(ev.getPos()).getBlock() instanceof DoorBlock)) return;
        var e=near(p);
        if(e==null || !(ev.getPos().equals(e.door)||ev.getPos().equals(e.door.above())) || admitted(p,e) || inside(p,e)) return;
        String denial=p.isShiftKeyDown()?com.maniaccity.civic.CivicService.passportDenial(p,e.city):"msg.maniaccity.hall_closed";
        if(denial==null) {
            p.getPersistentData().putString(PASS,GrowthData.key(e.city));
            p.getPersistentData().putLong(UNTIL,p.level().getGameTime()+2400);
            p.displayClientMessage(Component.translatable("msg.maniaccity.hall_pass"),true);
            var s=p.level().getBlockState(e.door);
            if (s.getBlock() instanceof DoorBlock d) d.setOpen(p,p.level(),s,e.door,true);
        } else p.displayClientMessage(Component.translatable(denial),true);
        ev.setCanceled(true); ev.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent public static void entrance(TickEvent.PlayerTickEvent ev) {
        if (ev.phase!=TickEvent.Phase.END || !(ev.player instanceof ServerPlayer p) || p.isSpectator() || p.tickCount%10!=0) return;
        var e=near(p);
        if (e==null || admitted(p,e) || !inside(p,e)) return;
        var sl=p.serverLevel();
        if (!sl.noCollision(p,p.getBoundingBox().move(e.front.getX()+.5-p.getX(),e.front.getY()-p.getY(),e.front.getZ()+.5-p.getZ()))) return;
        p.teleportTo(e.front.getX()+.5,e.front.getY(),e.front.getZ()+.5);
        p.displayClientMessage(Component.translatable("msg.maniaccity.hall_closed"),true);
    }
}
