package com.maniaccity.transit;

import com.maniaccity.TestVisitor;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.dialog.DialogService;
import com.maniaccity.library.Professions;
import com.maniaccity.library.Shops;
import com.maniaccity.phone.ShopService;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class TradeBusRegressionTests {
    // Deliberately exercise first access even when another test has already opened a shop.
    private static void coldCatalog() throws ReflectiveOperationException {
        for(String name:List.of("SHOPS","CASES","booted")){
            var f=Shops.class.getDeclaredField(name);f.setAccessible(true);
            if(name.equals("booted"))f.setBoolean(null,false);
            else if(f.get(null) instanceof Map<?,?> map)map.clear();
            else if(f.get(null) instanceof List<?> list)list.clear();
        }
    }

    @GameTest(template="plot",batch="tradebus_regression")
    public static void coldSurvivalVendorShowsAndSellsGoods(GameTestHelper t) throws ReflectiveOperationException {
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(8,4,8));
        var p=new TestVisitor(sl,"ColdBuyer",at.east());p.setGameMode(GameType.SURVIVAL);
        var c=Objects.requireNonNull(ModEntities.CITIZEN.get().create(sl));
        c.setNoAi(true);c.setPos(Vec3.atBottomCenterOf(at));sl.addFreshEntity(c);
        try{
            coldCatalog();
            t.assertTrue(Shops.offersFor(Professions.FOOD_SELLER.id())!=null,"first catalog lookup returned no goods");
            coldCatalog();
            t.assertTrue(!p.isCreative(),"test buyer is not in survival");
            for(var profession:List.of(Professions.FOOD_SELLER,Professions.BARTENDER,Professions.MALL_GROCER,
                Professions.CLOTHES_SELLER,Professions.CAR_DEALER)){
                c.setProfession(profession);DialogService.open(p,c);
                var dialog=p.prompts.get("dialog");
                t.assertTrue(dialog!=null&&dialog.getList("options",Tag.TAG_COMPOUND).stream()
                    .anyMatch(o->"trade".equals(((CompoundTag)o).getString("id"))),"missing trade option: "+profession.id());
                var command=new CompoundTag();command.putString("id",c.getStringUUID());command.putString("opt","trade");
                DialogService.act(p,command);
                var catalog=p.prompts.get(profession==Professions.CAR_DEALER?"dealer":"shop");
                t.assertTrue(catalog!=null&&!catalog.getList("offers",Tag.TAG_COMPOUND).isEmpty(),"empty vendor packet");
                for(var entry:catalog.getList("offers",Tag.TAG_COMPOUND))
                    t.assertTrue(!ItemStack.of(((CompoundTag)entry).getCompound("item")).isEmpty(),"empty sale item");
            }
            c.setProfession(Professions.CIVILIAN);t.assertTrue(!ShopService.canTrade(c),"ordinary resident became a seller");
            c.setProfession(Professions.FOOD_SELLER);
            var account=PlayerData.get(sl.getServer()).profile(p.getUUID());account.money=100;account.cents=0;
            ShopService.buy(p,c.getId(),0);
            t.assertTrue(p.getInventory().countItem(Items.BREAD)==1&&Economy.balance(p)==97,"survival purchase or debit failed");
            account.money=0;account.cents=0;ShopService.buy(p,c.getId(),0);
            t.assertTrue(p.getInventory().countItem(Items.BREAD)==1,"unfunded purchase granted goods");
        }finally{c.discard();Shops.bootstrap();}
        t.succeed();
    }

    private static Vec3 pad(GameTestHelper t){
        var at=t.absolutePos(new BlockPos(16,4,10));
        for(int x=-7;x<=7;x++)for(int z=-6;z<=31;z++)for(int y=-1;y<=3;y++)
            t.getLevel().setBlock(at.offset(x,y,z),y<0?Blocks.GRAY_CONCRETE.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        return Vec3.atBottomCenterOf(at);
    }

    /** No city generation or ticket fixtures: exercise the actual coach tick at motorway speed. */
    private static BusEntity coach(ServerLevel sl,Vec3 at){
        var h=new HighwayData.Highway();h.xs=new int[101];h.zs=new int[101];h.ys=new int[101];
        h.done=new long[]{-1L,-1L};
        for(int i=0;i<=100;i++){h.xs[i]=(int)Math.round(at.x*16);h.zs[i]=(int)Math.round((at.z-20+i)*16);h.ys[i]=(int)at.y;}
        var path=new RunPath();var f=new Vec3(0,0,1);
        for(int i=0;i<=100;i++){
            var pos=at.add(0,0,i-20);path.point(pos,h,i==100?99:i,null);
            if(i==0||i==100)path.stop(new RunPath.Stop(pos,f,BlockPos.containing(pos),BlockPos.containing(pos),Component.literal("test"),null));
        }
        path.point(at.add(20,0,80),(com.maniaccity.data.CityInfo)null);
        path.point(at.add(20,0,-20),(com.maniaccity.data.CityInfo)null);
        path.point(at.add(0,0,-20),(com.maniaccity.data.CityInfo)null);
        var bus=Objects.requireNonNull(ModEntities.BUS.get().create(sl));
        bus.origin=BlockPos.containing(at);bus.path=path;bus.target=1;bus.distance=20;bus.prepared=1000;bus.speed=1.96;
        bus.setPos(at);sl.addFreshEntity(bus);return bus;
    }

    private static void drive(GameTestHelper t,BusEntity bus,AABB obstacle){
        double start=bus.distance;
        t.assertTrue(Double.isFinite(bus.laneClearance(t.getLevel(),1.988)),"coach did not detect obstacle");
        for(int i=0;i<60;i++){
            // Keep this synchronous check away from unrelated driver/ticket/worldgen maintenance.
            bus.tickCount=2;bus.tick();
            t.assertTrue(!bus.intersectsWalker(obstacle,bus.position(),new Vec3(0,0,1),-.001),"coach rammed obstacle");
        }
        t.assertTrue(bus.distance>start&&bus.speed==0,"coach failed to brake to a halt");
    }

    private static void resumes(GameTestHelper t,BusEntity bus){
        t.assertTrue(Double.isInfinite(bus.laneClearance(t.getLevel(),1.388)),"removed obstacle still blocks coach");
        double stopped=bus.distance;bus.tickCount=2;bus.tick();
        t.assertTrue(bus.distance>stopped&&bus.speed>0,"coach did not resume after lane cleared");
    }

    @GameTest(template="plot",batch="tradebus_regression")
    public static void coachStopsForCarsAndBothKindsOfBus(GameTestHelper t){
        var sl=t.getLevel();var at=pad(t);
        for(int kind=0;kind<3;kind++){
            var bus=coach(sl,at);Entity obstacle=kind==0?ModEntities.CAR.get().create(sl):ModEntities.BUS.get().create(sl);
            Objects.requireNonNull(obstacle);obstacle.setPos(at.add(0,0,16));
            if(kind==2){var lead=(BusEntity)obstacle;lead.path=bus.path;lead.distance=bus.distance+16;}
            sl.addFreshEntity(obstacle);
            try{drive(t,bus,obstacle.getBoundingBox());obstacle.discard();resumes(t,bus);}
            finally{obstacle.discard();bus.discard();}
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="tradebus_regression")
    public static void coachStopsForPlayerButNotPavementOrSpectator(GameTestHelper t){
        var sl=t.getLevel();var at=pad(t);var bus=coach(sl,at);
        var p=new TestVisitor(sl,"RoadWalker",BlockPos.containing(at.add(4,0,16)));p.setGameMode(GameType.SURVIVAL);sl.addNewPlayer(p);
        try{
            t.assertTrue(Double.isInfinite(bus.laneClearance(sl,1.988)),"pavement bystander blocked coach");
            p.setPos(at.add(0,0,16));p.setGameMode(GameType.SPECTATOR);
            t.assertTrue(Double.isInfinite(bus.laneClearance(sl,1.988)),"spectator blocked coach");
            p.setGameMode(GameType.SURVIVAL);
            drive(t,bus,p.getBoundingBox());p.setPos(at.add(4,0,16));resumes(t,bus);
        }finally{sl.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);bus.discard();}
        t.succeed();
    }

    @GameTest(template="plot",batch="tradebus_regression")
    public static void coachStopsForWallAndLowCollisionShape(GameTestHelper t){
        var sl=t.getLevel();var at=pad(t);
        for(var block:List.of(Blocks.STONE,Blocks.STONE_SLAB,Blocks.OAK_FENCE)){
            var bus=coach(sl,at);var wall=BlockPos.containing(at.add(0,0,16));
            sl.setBlock(wall,block.defaultBlockState(),2);
            try{drive(t,bus,new AABB(wall));sl.removeBlock(wall,false);resumes(t,bus);}
            finally{sl.removeBlock(wall,false);bus.discard();}
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="tradebus_regression")
    public static void steppedRoadIsNotAnObstacleUnderSmoothedCoachPath(GameTestHelper t){
        var sl=t.getLevel();var at=pad(t);var bus=coach(sl,at);var h=bus.path.nodes.get(0).road();
        try{
            for(int i=0;i<=100;i++)h.ys[i]=(int)at.y+(i>=34?1:0);
            var graded=new RunPath();
            for(int i=0;i<=100;i++){
                double y=0;for(int k=-3;k<=3;k++)y+=h.ys[Math.max(0,Math.min(100,i+k))]/7.;
                graded.point(new Vec3(at.x,y,at.z+i-20),h,Math.min(99,i),null);
            }
            // Only clearance is queried here; the loop and stops are immaterial this far from its ends.
            bus.path=graded;
            for(int z=14;z<=31;z++)for(int x=-2;x<=2;x++)
                sl.setBlock(BlockPos.containing(at.add(x,0,z)),Blocks.GRAY_CONCRETE.defaultBlockState(),2);
            t.assertTrue(Double.isInfinite(bus.laneClearance(sl,1.988)),"smoothed route mistook its road step for a wall");
            var obstacle=BlockPos.containing(at.add(0,1,18));sl.setBlock(obstacle,Blocks.STONE.defaultBlockState(),2);
            t.assertTrue(Double.isFinite(bus.laneClearance(sl,1.988)),"wall on a road grade was ignored");
        }finally{bus.discard();}
        t.succeed();
    }
}
