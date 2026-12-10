package com.maniaccity.civic;

import com.maniaccity.Tuning;
import com.maniaccity.data.*;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.mechanic.EconomyMechanic;
import com.maniaccity.util.Economy;
import com.maniaccity.world.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class CivicLifeTests {
    @GameTest(template="plot")
    public static void municipalBudgetAndRepairs(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(5,3,5)); var q=p.east();
        var info=new CityInfo("minecraft:overworld",0,0,p.getY(),713);
        var city=new CivicData.City(); var g=new GrowthData.Growth();
        var orig=Blocks.GRAY_CONCRETE.defaultBlockState(); var hole=Blocks.GRAVEL.defaultBlockState();
        sl.setBlockAndUpdate(p.below(),Blocks.STONE.defaultBlockState()); sl.setBlockAndUpdate(q.below(),Blocks.STONE.defaultBlockState());
        sl.setBlockAndUpdate(p,orig); sl.setBlockAndUpdate(q,orig);
        Decay.damage(sl,city,CivicData.ROADS,p,hole); Decay.damage(sl,city,CivicData.ROADS,q,hole);
        city=CivicData.City.load(city.save()); g.treasury=0;
        Rules.budget(CityProfile.of(info),g,city,150,0,0); Decay.repair(sl,city,p);
        t.assertTrue(city.roadRepairs==0 && city.damage.size()==2 && sl.getBlockState(p).equals(hole), "unpaid road repairs");
        g.treasury=100000; Rules.budget(CityProfile.of(info),g,city,150,0,0);
        int credits=city.roadRepairs;
        sl.setBlockAndUpdate(q,Blocks.LAPIS_BLOCK.defaultBlockState()); Decay.repair(sl,city,p); Decay.repair(sl,city,p);
        t.assertTrue(city.damage.isEmpty() && sl.getBlockState(p).equals(orig) && sl.getBlockState(q).is(Blocks.LAPIS_BLOCK) && city.roadRepairs==credits-1, "repair lost player edit or spent the wrong budget"); t.succeed();
    }

    @GameTest(template="plot")
    public static void hospitalLaw(GameTestHelper t) {
        var sl=t.getLevel(); var data=CityData.get(sl.getServer()); var origin=t.absolutePos(new BlockPos(8,3,8));
        // Move the artificial city's centre away from all other fixtures.
        CityInfo info; long seed=0;
        do {info=new CityInfo("minecraft:overworld",origin.getX()+1800,origin.getZ()-2000,origin.getY(),seed++ * 982451653L);} while(!CityProfile.of(info).hasHospital());
        var c=Civic.city(sl.getServer(),info); var mech=new EconomyMechanic();
        var p=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Patient")) {
            // Forge's dummy connection discards teleport packets. Capture the real respawn destination.
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel world,double x,double y,double z,float yaw,float pitch) {
                t.assertTrue(world==sl,"hospital in wrong dimension"); moveTo(x,y,z,yaw,pitch);
            }
        };
        Economy.add(p,1000); data.cities.add(info);
        try {
            var l=CityLayout.of(info); var home=l.abs(CityLayout.lotX(1)+10,0,CityLayout.lotZ(1)+10);
            for(boolean free:new boolean[]{false,true}) {
                if(free) c.laws|=CivicData.L_FREE_MED; else c.laws&=~CivicData.L_FREE_MED;
                p.moveTo(home.getX()+0.5,home.getY(),home.getZ()+0.5,0,0); long before=Economy.balance(p);
                t.assertTrue(info.equals(Civic.districtAt(p)),"city district not found at "+home);
                mech.onDeath(new LivingDeathEvent(p,p.damageSources().generic())); mech.onRespawn(new PlayerEvent.PlayerRespawnEvent(p,false));
                t.assertTrue(p.blockPosition().equals(l.serviceSpot(DispatchType.MEDIC)),"wrong hospital location: "+p.blockPosition());
                t.assertTrue(before-Economy.balance(p)==(free?0:Tuning.HOSPITAL_BILL),"wrong hospital bill (free="+free+")");
            }
        } finally {data.cities.remove(info);}
        t.succeed();
    }
}
