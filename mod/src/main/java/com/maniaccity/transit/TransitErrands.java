package com.maniaccity.transit;

import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.phone.Coverage;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** One address at a time, backed by the player's saved profile. The destination box stamps a delivery once. */
public final class TransitErrands {
    private TransitErrands(){}
    public static Component ask(ServerPlayer p,CitizenEntity c){
        var sl=p.serverLevel();var data=PlayerData.get(p.server);var profile=data.profile(p.getUUID());var order=profile.transitErrand;
        if(order.isEmpty()){
            var city=c.homeCity();if(city==null||c.isYouth()||p.isSpectator()||sl.getGameTime()<profile.nextTransitErrand)
                return Component.translatable("transit.errand.none");
            var path=TransitNetwork.get(sl).line(city).local;var choices=new ArrayList<RunPath.Stop>();
            int start=LocalCommute.closest(path,c.position());
            for(int step=1;step<path.stops.size();step++){
                var s=path.stops.get((start+step)%path.stops.size());
                if(s.platform().distToCenterSqr(p.position())>96*96)choices.add(s);
            }
            if(choices.isEmpty())return Component.translatable("transit.errand.none");
            var s=choices.get(Math.floorMod((int)(sl.getDayTime()/24000)+c.getUUID().hashCode(),choices.size()));
            order.putString("Dim",city.dim());order.putLong("Post",s.platform().asLong());
            order.putString("Name",Component.Serializer.toJson(s.name()));order.putInt("Pay",12+2*BusFleet.fare(city));
            order.putBoolean("Flyer",(c.getUUID().hashCode()&1)==0);data.setDirty();
        }
        var at=BlockPos.of(order.getLong("Post"));var name=Component.Serializer.fromJson(order.getString("Name"));
        int dx=at.getX()-p.getBlockX(),dz=at.getZ()-p.getBlockZ();
        var line=Component.translatable(order.getBoolean("Flyer")?"transit.errand.flyer":"transit.errand.sheet",
            name==null?Component.empty():name,order.getInt("Pay"),Math.round(Math.hypot(dx,dz)),Component.translatable("gui.maniaccity.dir."+Coverage.dir8(dx,dz)));
        p.sendSystemMessage(line);return line;
    }
    public static boolean deliver(ServerPlayer p,BlockPos at){
        var data=PlayerData.get(p.server);var profile=data.profile(p.getUUID());var order=profile.transitErrand;
        if(order.isEmpty()||p.isSpectator()||!p.level().dimension().location().toString().equals(order.getString("Dim"))
            ||at.asLong()!=order.getLong("Post")||at.distToCenterSqr(p.position())>36||!p.level().getBlockState(at).is(ModBlocks.BUS_STOP.get()))return false;
        int pay=order.getInt("Pay");profile.transitErrand=new net.minecraft.nbt.CompoundTag();profile.nextTransitErrand=p.level().getGameTime()+1600;
        Economy.addIncome(p,pay);p.sendSystemMessage(Component.translatable("transit.errand.done",pay));return true;
    }
}
