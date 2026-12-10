package com.maniaccity.mechanic;

import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.net.Net;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.LosHelper;
import com.maniaccity.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** A private entrance uses the same deed as its sale sign. Landings and civic doors have no deed. */
@Mod.EventBusSubscriber(modid="maniaccity")
public final class ApartmentLocks {
    private ApartmentLocks() {}
    static final int REVEAL = 35;
    private record Attempt(ServerLevel level, BlockPos door, InteractionHand hand, long nonce, long start, int[] pattern) {}
    private static final Map<UUID,Attempt> attempts = new HashMap<>();

    public static BlockPos deed(ServerLevel sl, BlockPos door) {
        var dim=sl.dimension().location().toString();
        for (var city:CityData.get(sl.getServer()).cities) {
            int x=door.getX()-city.ox(), z=door.getZ()-city.oz(), y=door.getY()-city.gy();
            if (!city.dim().equals(dim) || x<0 || z<0 || x>=CityInfo.SIZE || z>=CityInfo.SIZE || y<0 || y%4!=0) continue;
            var l=CityLayout.of(city);
            int floor = l.skyscraperFloorAt(door, 0);
            if (floor > 0 && !Skyscrapers.residentFloor(floor)) return door.above(Skyscrapers.FLAT_SIGN_Y);
            if (y>16) continue;
            for (var h:l.houses()) {
                if (x<h.x() || x>=h.x()+h.w() || z<h.z() || z>=h.z()+h.d()) continue;
                if (h.style()==Homes.PANEL) {
                    // Converted canteens have a solid partition here and a separate public street door.
                    if (x==h.x()+4 && z==h.z()+5) return l.propertySign(h);
                } else if (h.style()!=Homes.ABANDONED && y==0 && z==h.z() && x==Homes.frontDoorX(city,h))
                    return l.propertySign(h);
            }
        }
        return null;
    }

    static boolean locked(ServerPlayer p, BlockPos door) {
        var sign=deed(p.serverLevel(),door);
        if (sign==null) return false;
        var property=PlayerData.get(p.server).properties.get(PlayerData.propKey(p.level().dimension().location().toString(),sign));
        return property==null || !property.owner().equals(p.getUUID());
    }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock ev) {
        if (!(ev.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        var s=p.level().getBlockState(ev.getPos());
        if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.OPEN)) return;
        var low=s.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER ? ev.getPos().below() : ev.getPos();
        if (!locked(p,low)) return;
        ev.setCanceled(true); ev.setCancellationResult(InteractionResult.SUCCESS);
        p.connection.send(new ClientboundBlockUpdatePacket(p.level(),low));
        p.connection.send(new ClientboundBlockUpdatePacket(p.level(),low.above()));
        InteractionHand hand=p.getItemInHand(ev.getHand()).is(ModItems.LOCKPICK.get())?ev.getHand():InteractionHand.OFF_HAND;
        if (!p.getItemInHand(hand).is(ModItems.LOCKPICK.get())) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.flat_locked"),true); return;
        }
        var sl=p.serverLevel();
        int[] pattern=new int[4];
        for (int i=0;i<pattern.length;i++) pattern[i]=sl.random.nextInt(4);
        var a=new Attempt(sl,low,hand,sl.random.nextLong(),sl.getGameTime(),pattern);
        attempts.put(p.getUUID(),a);
        var t=new CompoundTag(); t.putLong("id",a.nonce); t.putIntArray("keys",pattern); t.putInt("show",REVEAL);
        Net.send(p,"flat_lock",t);
    }

    public static void finish(ServerPlayer p, CompoundTag t) {
        var a=attempts.get(p.getUUID());
        if (a==null || a.nonce!=t.getLong("id")) return;
        attempts.remove(p.getUUID());
        long age=p.level().getGameTime()-a.start;
        if (age<REVEAL || age>400 || p.serverLevel()!=a.level || !p.isAlive() || p.isSpectator()
            || !p.getItemInHand(a.hand).is(ModItems.LOCKPICK.get()) || p.distanceToSqr(Vec3.atCenterOf(a.door))>25
            || !a.level.isLoaded(a.door) || !locked(p,a.door)) return;
        var s=a.level.getBlockState(a.door);
        if (!(s.getBlock() instanceof DoorBlock door) || s.getValue(DoorBlock.OPEN)) return;
        boolean ok=Arrays.equals(a.pattern,t.getIntArray("keys"));
        if (ok) door.setOpen(p,a.level,s,a.door,true);
        else if (!p.getAbilities().instabuild && a.level.random.nextInt(3)==0) p.getItemInHand(a.hand).shrink(1);
        p.displayClientMessage(Component.translatable(ok?"msg.maniaccity.flat_open":"msg.maniaccity.flat_failed"),true);
        if (!a.level.getEntitiesOfClass(CitizenEntity.class,p.getBoundingBox().inflate(12),
            c->c.isAlive() && !c.isSleeping() && !c.isBound() && LosHelper.canSee(c,p.getEyePosition(),12)).isEmpty())
            CityData.get(p.server).addSuspicion(p.getUUID(),6f);
    }

    @SubscribeEvent public static void logout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) { attempts.remove(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e) { attempts.clear(); }
}
