package com.maniaccity.world;

import com.maniaccity.block.CanteenCounterBlock;
import com.maniaccity.data.*;
import com.maniaccity.mechanic.GrowthMechanic;
import com.maniaccity.registry.*;
import com.maniaccity.util.Economy;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class NeighbourhoodTests {
    @GameTest(template="plot",batch="blocks13")
    public static void oldAndNewCanteens(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(5,7,5));
        var draft=new CityInfo("minecraft:overworld",0,0,p.getY(),19);
        var houses=CityLayout.of(draft).houses().stream().filter(Canteens::selected).toList();
        var gd=GrowthData.get(sl.getServer()); var cd=CityData.get(sl.getServer()); var pd=PlayerData.get(sl.getServer());
        for(boolean north:new boolean[]{true,false}) {
            var h=houses.stream().filter(v->(Canteens.streetZ(v)==v.z())==north).findFirst().orElseThrow();
            var city=new CityInfo(draft.dim(),p.getX()-h.x(),p.getZ()-h.z(),p.getY(),draft.seed());
            var canvas=new Canvas(sl,BoundingBox.fromCorners(p.offset(-1,-8,-1),p.offset(14,24,14)),city);
            var sign=p.offset(9,0,-1); var counter=p.offset(11,0,6);
            var key=PlayerData.propKey(city.dim(),sign);
            cd.cities.add(0,city);
            try {
                Extras.panelShell(canvas,h); canvas.flush();
                var owner=new PlayerData.Property(UUID.randomUUID(),"Tenant"); pd.properties.put(key,owner);
                t.assertTrue(Canteens.upgrade(sl,city,h) && pd.properties.get(key)==owner && !sl.getBlockState(counter).is(ModBlocks.CANTEEN_COUNTER.get()),"owned flat was altered");
                pd.properties.remove(key);
                var interior=p.offset(8,0,8); var old=sl.getBlockState(interior);
                sl.setBlock(interior,Blocks.DIAMOND_BLOCK.defaultBlockState(),Canvas.WRITE_FLAGS);
                t.assertTrue(Canteens.upgrade(sl,city,h) && sl.getBlockState(interior).is(Blocks.DIAMOND_BLOCK) && !sl.getBlockState(counter).is(ModBlocks.CANTEEN_COUNTER.get()),"rebuilt player interior");
                sl.setBlock(interior,old,Canvas.WRITE_FLAGS);
                var wall=p.offset(8,0,north?0:13); var previous=sl.getBlockState(wall);
                sl.setBlock(wall,Blocks.AIR.defaultBlockState(),Canvas.WRITE_FLAGS);
                t.assertTrue(Canteens.upgrade(sl,city,h) && sl.isEmptyBlock(wall) && !sl.getBlockState(counter).is(ModBlocks.CANTEEN_COUNTER.get()),"rebuilt a wall removed by the player");
                sl.setBlock(wall,previous,Canvas.WRITE_FLAGS);
                sl.setBlock(interior,Blocks.BARREL.defaultBlockState(),Canvas.WRITE_FLAGS);
                Container storage=(Container)sl.getBlockEntity(interior);
                storage.setItem(0,new ItemStack(Items.EMERALD));
                t.assertTrue(Canteens.upgrade(sl,city,h) && sl.getBlockEntity(interior)==storage && storage.getItem(0).is(Items.EMERALD) && !sl.getBlockState(counter).is(ModBlocks.CANTEEN_COUNTER.get()),"lost stored item on conversion");
                storage.clearContent();
                sl.setBlock(interior,old,Canvas.WRITE_FLAGS);
                Canteens.visit(sl,city,p);
                t.assertTrue(gd.of(city).canteensChecked.contains(p.asLong()),"not migrated on approach");
                var tenant=ModEntities.CITIZEN.get().create(sl); tenant.setHome(p.offset(6,0,6));
                Canteens.relocateResident(sl,tenant);
                t.assertTrue(tenant.getHome().equals(CityLayout.of(city).flatSpot(h,0)) && sl.isEmptyBlock(tenant.getHome()) && sl.isEmptyBlock(tenant.getHome().above()),"old tenant stranded in shop or wall");
                var saved=GrowthData.load(gd.save(new CompoundTag())).of(city);
                t.assertTrue(saved.relocatedFlats.contains(p.offset(6,0,6).asLong()) && saved.canteensChecked.contains(p.asLong()),"forgot migration");
                for(int i=0;i<2;i++) {
                    if(i==1) {Extras.khrushchyovka(canvas,h); canvas.flush();}
                    int street=north?0:13, yard=13-street;
                    t.assertTrue(sl.getBlockState(counter).is(ModBlocks.CANTEEN_COUNTER.get()) && sl.getBlockState(sign).is(ModBlocks.PROPERTY_SIGN.get()),"missing counter or deed");
                    t.assertTrue(sl.getBlockState(p.offset(8,0,street)).is(Blocks.OAK_DOOR) && sl.isEmptyBlock(p.offset(8,0,north?1:12))
                        && sl.getBlockState(p.offset(2,0,yard)).is(Blocks.SPRUCE_DOOR) && sl.isEmptyBlock(p.offset(2,0,north?12:1)),"wrong entrance");
                    t.assertTrue(sl.getBlockState(p.offset(1,0,1)).is(Blocks.STONE_BRICK_STAIRS) && sl.getBlockState(p.offset(1,-1,8)).is(Blocks.OAK_TRAPDOOR)
                        && sl.getBlockState(p.offset(1,-2,8)).is(Blocks.LADDER) && sl.getBlockState(p.offset(4,4,5)).is(Blocks.SPRUCE_DOOR),"stairs, flat door or cellar cut off");
                    for(int k=1;k<5;k++) for(int dx=5;dx<=7;dx++) for(int dz=4;dz<=6;dz++)
                        for(int y=0;y<2;y++) {
                            var walk=p.offset(dx,4*k+y,dz);
                            t.assertTrue(sl.getBlockState(walk).getCollisionShape(sl,walk).isEmpty(),"furniture blocks flat entry at "+walk);
                        }
                }
            } finally { pd.properties.remove(key); cd.cities.remove(city); gd.cities.remove(GrowthData.key(city)); }
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void counterPrices(GameTestHelper t) {
        var sl=t.getLevel(); var counter=t.absolutePos(new BlockPos(7,4,7));
        sl.setBlock(counter,ModBlocks.CANTEEN_COUNTER.get().defaultBlockState(),2);
        var p=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Diner"));
        p.moveTo(counter.getX()+1.5,counter.getY(),counter.getZ()+.5,0,0);
        Economy.takeUpTo(p,Long.MAX_VALUE); Economy.add(p,3);
        var menu=new CanteenCounterBlock.CounterMenu(1,p.getInventory(),counter);
        menu.clicked(2,0,ClickType.QUICK_MOVE,p); menu.clicked(2,0,ClickType.PICKUP,p); menu.clicked(5,0,ClickType.PICKUP,p);
        menu.clicked(6,0,ClickType.PICKUP,p);
        t.assertTrue(Economy.balance(p)==0 && p.getInventory().countItem(Items.BREAD)==1 && p.getInventory().countItem(Items.PUMPKIN_PIE)==1
            && p.getInventory().countItem(Items.RABBIT_STEW)==0 && menu.getCarried().isEmpty(),"wrong debit, food or samples");
        Economy.add(p,2); p.moveTo(counter.getX()+12,counter.getY(),counter.getZ(),0,0); menu.clicked(5,0,ClickType.PICKUP,p);
        t.assertTrue(Economy.balance(p)==2,"remote purchase");
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void hallEntrances(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(3,5,3));
        var city=new CityInfo("minecraft:overworld",p.getX(),p.getZ(),p.getY(),19);
        var hall=new GrowthData.Plot(); hall.custom=true; hall.type=PlotBuilder.TOWN_HALL;
        for(int side=0;side<4;side++) {
            hall.face=side;
            for(int stage=0;stage<4;stage++) PlotBuilder.stage(sl,city,hall,stage);
            var dir=new Direction[]{Direction.SOUTH,Direction.WEST,Direction.NORTH,Direction.EAST}[side];
            var throat=GrowthMechanic.pos(city,hall,PlotBuilder.front(hall.type,side)).relative(dir.getOpposite());
            var door=throat.relative(dir.getOpposite());
            t.assertTrue(sl.getBlockState(door).is(Blocks.DARK_OAK_DOOR) && sl.isEmptyBlock(throat) && sl.isEmptyBlock(throat.above()),"new hall blocked on side "+side);
            for(int y=0;y<5;y++) sl.setBlock(throat.above(y),Blocks.QUARTZ_PILLAR.defaultBlockState(),2);
            var custom=throat.relative(dir.getClockWise()); sl.setBlock(custom,Blocks.GOLD_BLOCK.defaultBlockState(),2);
            t.assertTrue(PlotBuilder.repairHallEntry(sl,city,hall) && sl.isEmptyBlock(throat) && sl.isEmptyBlock(throat.above(4))
                && sl.getBlockState(custom).is(Blocks.GOLD_BLOCK) && sl.getBlockState(door).is(Blocks.DARK_OAK_DOOR),"legacy hall entry on side "+side);
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void campusSignsDuringWorldgen(GameTestHelper t) {
        var p=t.absolutePos(new BlockPos(8,7,8)); var state=Blocks.OAK_WALL_SIGN.defaultBlockState();
        for (boolean nursery:new boolean[]{true,false}) {
            var sign=new net.minecraft.world.level.block.entity.SignBlockEntity(p,state);
            Campus.label(sign,nursery);
            var loaded=new net.minecraft.world.level.block.entity.SignBlockEntity(p,state);
            loaded.setLevel(t.getLevel()); loaded.load(sign.saveWithoutMetadata());
            var label=net.minecraft.network.chat.Component.translatable(nursery?"place.maniaccity.nursery":"place.maniaccity.school");
            t.assertTrue(loaded.getFrontText().getMessage(1,false).equals(label),"worldgen sign lost its campus name on load");
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void courtFromStreet(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(11,6,10));
        var city=new CityInfo(sl.dimension().location().toString(),p.getX()-CityLayout.lotX(2),p.getZ()-CityLayout.lotZ(0),p.getY(),19);
        int roadEdge=-3-CityLayout.ROAD; // lotX/lotZ start three blocks behind the sidewalk
        var c=new Canvas(sl,BoundingBox.fromCorners(p.offset(roadEdge,-3,roadEdge),p.offset(32,17,32)),city);
        CityBuilder.terrain(c); Streets.build(c); ServiceBuilder.court(c); c.flush();
        var hatch=p.offset(roadEdge+1,-1,20-3); var surface=sl.getBlockState(hatch);
        t.assertTrue(surface.is(Blocks.IRON_TRAPDOOR) && surface.getCollisionShape(sl,hatch).max(Direction.Axis.Y)==1,
            "expected flush street hatch at "+hatch+", got "+surface);
        for(int z=roadEdge+3;z<=22;z++) {
            var f=p.offset(17,0,z);
            t.assertTrue(sl.getBlockState(f).getCollisionShape(sl,f).isEmpty() && sl.getBlockState(f.above()).getCollisionShape(sl,f.above()).isEmpty()
                && !sl.getBlockState(f.below()).getCollisionShape(sl,f.below()).isEmpty(),"court aisle blocked at "+f);
        }
        t.assertTrue(sl.getBlockState(p.offset(5,3,12)).getLightEmission()>0 && sl.getBlockState(p.offset(9,7,12)).getLightEmission()>0
            && sl.getBlockState(p.offset(12,0,22)).is(Blocks.LECTERN),"court lighting or lectern missing");
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void ruralWellAndPocketMoney(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(2,7,2));
        var city=new CityInfo(sl.dimension().location().toString(),p.getX()-10,p.getZ()-10,p.getY(),19);
        var c=new Canvas(sl,BoundingBox.fromCorners(p.below(3),p.offset(36,8,36)),city); c.profile=null;
        VillageBuilder.build(c,1,city.seed()); c.flush();
        for(int x=32;x<=35;x++) for(int z=32;z<=35;z++) {
            var lid=p.offset(x,-1,z); var state=sl.getBlockState(lid);
            t.assertTrue(state.is(Blocks.IRON_TRAPDOOR) && !state.getValue(TrapDoorBlock.OPEN)
                && state.getCollisionShape(sl,lid).max(Direction.Axis.Y)==1 && sl.getBlockState(lid.below()).is(Blocks.WATER),"unsafe well at "+lid);
        }
        var crate=p.offset(10,0,8); var box=(net.minecraft.world.level.block.entity.ChestBlockEntity)sl.getBlockEntity(crate);
        int notes=box.countItem(ModItems.BANKNOTE.get()); t.assertTrue(notes>=1 && notes<=3,"no banknotes in generated drawer");
        box.clearContent(); box.setItem(0,new ItemStack(Items.DIAMOND));
        c.cashChest(20,0,18,Blocks.CHEST.defaultBlockState());
        t.assertTrue(box.countItem(ModItems.BANKNOTE.get())==0 && box.getItem(0).is(Items.DIAMOND),"refilled opened drawer");
        var visitor=new com.maniaccity.TestVisitor(sl,"Finder",crate.east()); var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        visitor.setItemInHand(hand,new ItemStack(ModItems.BANKNOTE.get(),3)); long money=Economy.balance(visitor);
        ModItems.BANKNOTE.get().use(sl,visitor,hand);
        visitor.setShiftKeyDown(true); ModItems.BANKNOTE.get().use(sl,visitor,hand);
        t.assertTrue(visitor.getMainHandItem().getCount()==3 && Economy.balance(visitor)==money,"old notes deposited away from an ATM");
        t.succeed();
    }

    @GameTest(template="plot",batch="blocks13")
    public static void constructionDrops(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(8,7,8));
        var city=new CityInfo("minecraft:overworld",p.getX(),p.getZ(),p.getY(),19);
        var c=new Canvas(sl,BoundingBox.fromCorners(p.below(2),p.offset(7,30,7)),city);
        for(int i=0;i<6;i++) {
            sl.setBlockAndUpdate(p.east(i),Blocks.GRASS_BLOCK.defaultBlockState());
            sl.setBlockAndUpdate(p.east(i).above(),(i%2==0?Blocks.POPPY:Blocks.GRASS).defaultBlockState());
        }
        sl.setBlockAndUpdate(p.south(),Blocks.FARMLAND.defaultBlockState());
        sl.setBlockAndUpdate(p.south().above(),Blocks.WHEAT.defaultBlockState());
        sl.setBlockAndUpdate(p.east(6).above(17),Blocks.LAVA.defaultBlockState());
        var gem=new ItemEntity(sl,p.getX()+2.5,p.getY()+2,p.getZ()+.5,new ItemStack(Items.DIAMOND));
        sl.addFreshEntity(gem);
        c.fill(0,0,0,7,0,7,Blocks.SMOOTH_STONE); c.fill(0,1,0,7,27,7,Canvas.air()); c.flush();
        c.set(6,4,4,Blocks.GRASS); c.set(7,3,4,Blocks.GRASS_BLOCK); c.set(7,4,4,Blocks.POPPY); c.flush();
        t.assertTrue(sl.isEmptyBlock(p.offset(6,4,4)) && sl.getBlockState(p.offset(7,4,4)).is(Blocks.POPPY),"cleanup kept floating grass or removed supported plant");
        t.runAfterDelay(8,()->{
            var drops=sl.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(10));
            t.assertTrue(drops.size()==1 && drops.get(0)==gem && sl.isEmptyBlock(p.east(6).above(17)),"building produced drops/liquid or deleted unrelated item");
            gem.discard(); t.succeed();
        });
    }
}
