package com.maniaccity.mechanic;

import com.maniaccity.TestVisitor;
import com.maniaccity.civic.*;
import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.net.ServerHooks;
import com.maniaccity.registry.*;
import com.maniaccity.util.Economy;
import com.maniaccity.world.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class AccessTests {
    @GameTest(template="plot",batch="hall131",timeoutTicks=600)
    public static void guardedHallFromStreet(GameTestHelper t) {
        var sl=t.getLevel();var p=t.absolutePos(new BlockPos(2,7,2));
        var chunks=net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(p.offset(-2,0,-4)),
            new net.minecraft.world.level.ChunkPos(p.offset(30,0,26))).toList();
        var held=chunks.stream().filter(c->sl.setChunkForced(c.x,c.z,true)).toList();
        for(var c:chunks)sl.getChunk(c.x,c.z);
        t.startSequence().thenWaitUntil(()->t.assertTrue(chunks.stream().allMatch(c->sl.isPositionEntityTicking(c.getMiddleBlockPosition(p.getY()))&&sl.areEntitiesLoaded(c.toLong())),"waiting for the civic entrance"))
            .thenExecute(()->{try{exerciseHall(t,p);}finally{for(var c:held)sl.setChunkForced(c.x,c.z,false);}}).thenSucceed();
    }
    private static void exerciseHall(GameTestHelper t,BlockPos p) {
        var sl=t.getLevel();var s=sl.getServer();var towns=CityData.get(s);var gd=GrowthData.get(s);var dim=sl.dimension().location().toString();
        for(boolean military:new boolean[]{false,true}) {
            CityInfo city; long seed=19;
            do {city=new CityInfo(dim,p.getX()-CityLayout.lotX(1)-14,p.getZ()-CityLayout.lotZ(1)-4,p.getY(),seed++);}
            while(military!=CityProfile.of(city).policeState() || (!military && CityProfile.of(city).tier!=2));
            towns.cities.add(0,city);
            try {
                var canvas=new Canvas(sl,BoundingBox.fromCorners(p.offset(-2,-10,-4),p.offset(30,22,26)),city);
                CityBuilder.terrain(canvas); Streets.build(canvas); CityBuilder.park(canvas); CityBuilder.club(canvas); canvas.flush();
                var g=gd.of(city); var growth=new GrowthMechanic();
                for(int n=0;n<5;n++) growth.onServerTick(s,17);
                var h=g.townHall();
                t.assertTrue(h!=null && h.stage==4 && g.guardPosts==3,"central hall or its two posts unfinished");
                var front=GrowthMechanic.pos(city,h,PlotBuilder.front(h.type,h.facing())); var door=front.west(2);
                var road=new BlockPos(city.ox()+CityLayout.lotX(1)+CityLayout.LOT,city.gy(),door.getZ());
                t.assertTrue(door.distToCenterSqr(city.center())<35*35 && road.getX()-door.getX()<14,"hall not by central street");
                for(BlockPos f=door.east();f.getX()<=road.getX();f=f.east())
                    t.assertTrue(sl.isEmptyBlock(f) && sl.isEmptyBlock(f.above()) &&
                        !sl.getBlockState(f.below()).getCollisionShape(sl,f.below()).isEmpty(),"unwalkable hall approach at "+f);
                var guards=sl.getEntitiesOfClass(CitizenEntity.class,new AABB(front).inflate(12),c->c.getPersistentData().contains("HallGuardPost"));
                t.assertTrue(guards.size()==2 && guards.stream().map(CitizenEntity::getHome).distinct().count()==2 && guards.stream().allMatch(c->
                    c.isCustomNameVisible() && c.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.ARMY_JACKET.get())
                     && c.getMainHandItem().is(military?ModItems.SUBMACHINE_GUN.get():ModItems.MAKAROV_PISTOL.get())),"wrong staff at civic entrance: military="+military+" guards="+guards);
                var desk=GrowthMechanic.pos(city,h,PlotBuilder.inside(h.type,h.facing()));
                t.assertTrue(sl.getBlockState(desk).is(ModBlocks.MAYOR_DESK.get()) &&
                    sl.getBlockState(desk.above(9)).is(military?Blocks.RED_BANNER:Blocks.GOLD_BLOCK),"missing desk or profile-specific roof");
                var v=new TestVisitor(sl,"Applicant",front); Economy.takeUpTo(v,Long.MAX_VALUE);
                var ordinary=v.click(door.above()); HallAccess.door(ordinary);
                t.assertTrue(ordinary.isCanceled() && !sl.getBlockState(door).getValue(DoorBlock.OPEN),"ordinary visitor admitted");
                v.setShiftKeyDown(true); HallAccess.door(v.click(door));
                t.assertTrue(!sl.getBlockState(door).getValue(DoorBlock.OPEN),"admitted without passport fee");
                int fee=Elections.passportFee(CityProfile.of(city)); Economy.add(v,fee); HallAccess.door(v.click(door.above()));
                t.assertTrue(sl.getBlockState(door).getValue(DoorBlock.OPEN),"eligible applicant refused");
                v.stand(desk.east()); var request=new CompoundTag(); request.putString("id","passport"); request.putString("tab","pass");
                CivicService.act(v,request);
                t.assertTrue(Civic.person(s,v.getUUID()).city.equals(Civic.key(city)) && Economy.balance(v)==0,"admitted but could not obtain passport");
            } finally {
                for(var c:sl.getEntitiesOfClass(CitizenEntity.class,new AABB(p).inflate(36))) c.discard();
                towns.cities.remove(city); gd.cities.remove(GrowthData.key(city));
            }
        }
    }

    @GameTest(template="plot",batch="lock131",timeoutTicks=140)
    public static void tenantAndLockpick(GameTestHelper t) {
        var sl=t.getLevel(); var s=sl.getServer(); var towns=CityData.get(s); var pd=PlayerData.get(s);
        var p=t.absolutePos(new BlockPos(4,7,5));
        var draft=new CityInfo(sl.dimension().location().toString(),0,0,p.getY(),19);
        var h=CityLayout.of(draft).houses().stream().filter(Canteens::selected).findFirst().orElseThrow();
        var city=new CityInfo(draft.dim(),p.getX()-h.x(),p.getZ()-h.z(),p.getY(),draft.seed());
        var layout=CityLayout.of(city); towns.cities.add(0,city);
        var c=new Canvas(sl,BoundingBox.fromCorners(p.offset(-1,-8,-1),p.offset(14,24,14)),city);
        Extras.khrushchyovka(c,h); c.flush();
        var door=p.offset(4,4,5); var v=new TestVisitor(sl,"Neighbour",door.west()); var owner=new TestVisitor(sl,"Tenant",door.west());
        var key=PlayerData.propKey(city.dim(),layout.propertySign(h));
        pd.properties.put(key,new PlayerData.Property(owner.getUUID(),"Tenant"));
        for (var pos:new BlockPos[]{door,door.above()}) {
            var blocked=v.click(pos); ApartmentLocks.use(blocked); var allowed=owner.click(pos); ApartmentLocks.use(allowed);
            t.assertTrue(blocked.isCanceled() && !allowed.isCanceled() && !v.prompts.containsKey("flat_lock"),"incorrect deed on "+pos);
        }
        int street=Canteens.streetZ(h)-h.z();
        for(var pos:new BlockPos[]{p.offset(8,0,street),p.offset(2,0,13-street)}) {
            var e=v.click(pos); ApartmentLocks.use(e);
            t.assertTrue(sl.getBlockState(pos).getBlock() instanceof DoorBlock && !e.isCanceled(),"public entrance locked");
        }
        v.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ModItems.LOCKPICK.get(),3));
        ApartmentLocks.use(v.click(door.above())); var prompt=v.prompts.get("flat_lock");
        t.assertTrue(prompt!=null && prompt.getIntArray("keys").length==4,"no four-symbol puzzle on offhand use");
        ServerHooks.handle(v,"flat_answer",prompt); // client cannot reply during the reveal
        t.assertTrue(!sl.getBlockState(door).getValue(DoorBlock.OPEN),"opened too early");
        ApartmentLocks.use(v.click(door));
        t.runAfterDelay(ApartmentLocks.REVEAL+2,()->{
            var wrong=v.prompts.get("flat_lock").copy(); wrong.putIntArray("keys",new int[]{-1,-1,-1,-1});
            ServerHooks.handle(v,"flat_answer",wrong);
            t.assertTrue(!sl.getBlockState(door).getValue(DoorBlock.OPEN),"wrong answer opened door");
            ApartmentLocks.use(v.click(door.above()));
            t.runAfterDelay(ApartmentLocks.REVEAL+2,()->{
                ServerHooks.handle(v,"flat_answer",v.prompts.get("flat_lock"));
                t.assertTrue(sl.getBlockState(door).getValue(DoorBlock.OPEN) && sl.getBlockState(door.above()).getValue(DoorBlock.OPEN)
                    && towns.suspicionOf(v.getUUID())==0,"correct unseen attempt was denied or reported");
                pd.properties.remove(key); towns.cities.remove(city); t.succeed();
            });
        });
    }
}
