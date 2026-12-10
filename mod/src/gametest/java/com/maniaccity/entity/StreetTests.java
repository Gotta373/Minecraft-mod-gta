package com.maniaccity.entity;

import com.maniaccity.api.Profession;
import com.maniaccity.data.*;
import com.maniaccity.item.GunItem;
import com.maniaccity.library.*;
import com.maniaccity.registry.*;
import com.maniaccity.world.SidewalkRouter;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class StreetTests {
    private static void place(Entity e,BlockPos p) { e.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0); }
    private static CitizenEntity resident(ServerLevel sl,BlockPos p,Profession job,boolean ai) {
        var c=ModEntities.CITIZEN.get().create(sl); c.setProfession(job); c.setHome(p); c.setNoAi(!ai);
        c.setPersistenceRequired(); place(c,p); sl.addFreshEntity(c); return c;
    }
    private static FakePlayer observer(ServerLevel sl,String name,BlockPos p) {
        var player=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),name)); place(player,p); return player;
    }

    @GameTest(template="plot",batch="cleanup13")
    public static void cleanupWithTwoObservers(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(8,5,8)); var far=p.above(92);
        var a=observer(sl,"ObserverA",far); var b=observer(sl,"ObserverB",p.east(5));
        sl.addNewPlayer(a); sl.addNewPlayer(b);
        var body=ModEntities.CORPSE.get().create(sl); place(body,p); sl.addFreshEntity(body);
        var sample=new Evidence(UUID.randomUUID(),EvidenceTypes.CORPSE.id(),sl.dimension(),body.position(),sl.getGameTime());
        var data=CityData.get(sl.getServer()); data.addEvidence(sample); body.setEvidenceId(sample.id);
        var car=ModEntities.CAR.get().create(sl); place(car,p.south(2)); sl.addFreshEntity(car);
        try {
            body.tickCount=80-Math.floorMod(body.getId(),40); body.tick();
            t.assertTrue(!StreetCleanup.outOfSight(sl,car) && !body.isRemoved() && !sample.destroyed,"second observer lost a visible body or car");
            place(b,far); body.tick();
            t.assertTrue(body.isRemoved() && sample.destroyed && StreetCleanup.outOfSight(sl,car),"off-screen body or evidence survived");
            car.setOwner(a.getUUID()); t.assertFalse(car.canTow(),"personal car towed");
            car.setOwner(null); car.setShowroomTier(0); t.assertFalse(car.canTow(),"display car towed");
            car.setShowroomTier(-1); car.setAmbient(true);
            var driver=resident(sl,p,Professions.CIVILIAN,false); car.setTrafficDriver(driver); driver.startRiding(car,true);
            var passenger=resident(sl,p,Professions.MEDIC,false); passenger.startRiding(car,true);
            t.assertTrue(car.getPassengers().size()==2 && !car.canTow(),"rear passenger counted as disposable traffic");
            passenger.stopRiding(); t.assertTrue(car.canTow(),"abandoned traffic never cleared");
            car.tickCount=80-Math.floorMod(car.getId(),40); car.tick();
            t.assertTrue(car.isRemoved() && driver.isRemoved() && passenger.isAlive(),"removed the wrong traffic participants");
            passenger.discard();
        } finally {
            sl.removePlayerImmediately(a,Entity.RemovalReason.DISCARDED); sl.removePlayerImmediately(b,Entity.RemovalReason.DISCARDED);
            data.evidence.remove(sample.id);
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="people13",timeoutTicks=430)
    public static void medicFindsNextPatient(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(9,5,12));
        for(var v:BlockPos.betweenClosed(p.offset(-6,-1,-5),p.offset(19,-1,5))) sl.setBlock(v,Blocks.STONE.defaultBlockState(),2);
        var locked=p.east(4);
        for(var v:BlockPos.betweenClosed(locked.offset(-1,0,-1),locked.offset(1,3,1)))
            if (v.getX()!=locked.getX() || v.getZ()!=locked.getZ() || v.getY()==locked.getY()+3) sl.setBlock(v,Blocks.STONE_BRICKS.defaultBlockState(),2);
        var medic=resident(sl,p,Professions.MEDIC,true); var trapped=resident(sl,locked,Professions.CIVILIAN,false);
        var next=resident(sl,p.east(12),Professions.CIVILIAN,false);
        trapped.setHealth(3); next.setHealth(3);
        var faces=new java.util.HashSet<String>();
        for(int look=0;look<8;look++) {
            var load=ModEntities.CITIZEN.get().create(sl);
            var nbt=new CompoundTag(); medic.addAdditionalSaveData(nbt); nbt.putInt("Look",look);
            load.readAdditionalSaveData(nbt); faces.add(Skins.texture(load));
        }
        t.assertTrue(faces.size()==8,"saved medic faces collapsed to a single uniform");
        t.succeedWhen(()->{
            t.assertTrue(next.getHealth()>3 && trapped.getHealth()==3,"medic still treating an unreachable patient");
            medic.discard(); next.discard(); trapped.discard();
        });
    }

    @GameTest(template="plot",batch="return13",timeoutTicks=330)
    public static void residentWalksBackFromField(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(5,4,10));
        var city=new CityInfo("minecraft:overworld",p.getX()+9,p.getZ()-21,p.getY(),19);
        var cd=CityData.get(sl.getServer());
        for(var v:BlockPos.betweenClosed(p.offset(-3,-1,-5),p.offset(23,-1,5))) sl.setBlock(v,Blocks.GRASS_BLOCK.defaultBlockState(),2);
        cd.cities.add(0,city); sl.setDayTime(14000);
        var home=p.east(17); var c=resident(sl,home,Professions.PUPIL,true); place(c,p);
        t.assertTrue(c.homeCity()==city && !SidewalkRouter.inside(city,c.getX(),c.getZ()),"fixture must begin in the field");
        t.succeedWhen(()->{
            t.assertTrue(c.blockPosition().closerThan(home,3.5),"resident did not walk into town");
            t.assertFalse(c.getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,.8),"idle resident can choose a field destination");
            c.discard(); cd.cities.remove(city);
        });
    }

    @GameTest(template="plot",batch="glass13")
    public static void glassImpacts(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(10,5,10)); var pane=p.south(2).above();
        var target=ModEntities.CITIZEN.get().create(sl); place(target,p.south(5));
        var shooter=resident(sl,p,Professions.CIVILIAN,false);
        var player=observer(sl,"GlassTester",p);
        for(boolean npc:new boolean[]{true,false}) {
            if(!npc) shooter.discard();
            for(var block:new net.minecraft.world.level.block.Block[]{Blocks.GLASS,Blocks.BLUE_STAINED_GLASS_PANE,Blocks.TINTED_GLASS,Blocks.STONE}) {
                for(var item:new net.minecraft.world.item.Item[]{ModItems.MAKAROV_PISTOL.get(),ModItems.SUBMACHINE_GUN.get(),ModItems.SAWED_OFF.get()}) {
                    var state=block.defaultBlockState();
                    if (block instanceof net.minecraft.world.level.block.IronBarsBlock) state=state.setValue(net.minecraft.world.level.block.IronBarsBlock.EAST,true).setValue(net.minecraft.world.level.block.IronBarsBlock.WEST,true);
                    sl.setBlock(pane,state,com.maniaccity.world.Canvas.WRITE_FLAGS); var stack=new ItemStack(item);
                    ((GunItem)item).setAmmo(stack,2);
                    if(npc) { shooter.setItemInHand(InteractionHand.MAIN_HAND,stack); GunItem.fireNpc(sl,shooter,target,1,1,0); }
                    else { player.setItemInHand(InteractionHand.MAIN_HAND,stack); player.getCooldowns().removeCooldown(item); GunItem.tryFire(player); }
                    boolean shouldBreak=item==ModItems.SAWED_OFF.get() && block!=Blocks.STONE;
                    t.assertTrue(sl.isEmptyBlock(pane)==shouldBreak,"incorrect impact for "+item+" on "+block+" npc="+npc);
                }
            }
        }
        t.succeed();
    }
}
