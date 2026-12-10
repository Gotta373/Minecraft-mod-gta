package com.maniaccity.world;

import com.maniaccity.data.*;
import com.maniaccity.market.MarketTrader;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.*;
import java.util.ArrayList;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class MarketMigrationTests {
    private static CityInfo cityAt(ServerLevel sl,BlockPos site){
        var dim=sl.dimension().location().toString();var origin=MarketHall.corner(new CityInfo(dim,0,0,0,19));
        return new CityInfo(dim,site.getX()-origin.getX(),site.getZ()-origin.getZ(),site.getY(),19);
    }
    @GameTest(template="plot",batch="marketSite15")
    public static void occupiedParkKeepsItsBuildingAndStorage(GameTestHelper t){
        var sl=t.getLevel();var site=t.absolutePos(new BlockPos(2,7,3));
        var city=cityAt(sl,site);
        var clip=BoundingBox.fromCorners(site.below(),site.offset(12,6,8));CityBuilder.park(new Canvas(sl,clip,city));
        var gd=GrowthData.get(sl.getServer());var cd=CityData.get(sl.getServer());var keys=new ArrayList<String>();
        for(var cp:ChunkPos.rangeClosed(new ChunkPos(site),new ChunkPos(site.offset(12,0,8))).toList()){
            String key=city.dim()+"|"+cp.x+"|"+cp.z;if(cd.builtChunks.add(key))keys.add(key);
        }
        try{
            var counter=site.offset(9,0,5);sl.setBlock(counter,Blocks.BARREL.defaultBlockState(),2);
            var box=(BarrelBlockEntity)sl.getBlockEntity(counter);box.setItem(0,new ItemStack(Items.EMERALD,7));
            MarketHall.visit(sl,city,site);MarketHall.visit(sl,city,site);
            t.assertTrue(GrowthData.load(gd.save(new CompoundTag())).of(city).marketStalls<0 &&
                sl.getBlockEntity(counter)==box&&box.getItem(0).getCount()==7&&sl.getBlockState(site.below()).is(Blocks.GRASS_BLOCK)
                &&!sl.getBlockState(site.offset(10,0,1)).is(ModBlocks.ATM.get()),"market replaced part of a player's building");
        }finally{cd.builtChunks.removeAll(keys);gd.cities.remove(GrowthData.key(city));}
        t.succeed();
    }

    @GameTest(template="plot",batch="marketSite15")
    public static void oldTurfNextToNewAtmFinishesOnce(GameTestHelper t){
        var sl=t.getLevel();var start=t.absolutePos(new BlockPos(2,9,3));
        var site=start.east(Math.floorMod(8-start.getX(),16));
        var city=cityAt(sl,site);var end=site.offset(12,6,8);
        CityBuilder.park(new Canvas(sl,BoundingBox.fromCorners(site.below(),end),city));
        sl.setBlock(site.offset(3,-1,2),Blocks.DIRT.defaultBlockState(),2); // turf under the old oak/birch trunk
        MarketHall.build(new Canvas(sl,BoundingBox.fromCorners(site.offset(8,-1,0),end),city));
        var cd=CityData.get(sl.getServer());var gd=GrowthData.get(sl.getServer());
        var keys=ChunkPos.rangeClosed(new ChunkPos(site),new ChunkPos(end)).map(cp->city.dim()+"|"+cp.x+"|"+cp.z).toList();
        var unchanged=keys.stream().filter(cd::isChunkBuilt).toList();
        try{
            cd.builtChunks.addAll(keys);cd.builtChunks.remove(keys.get(0));
            MarketHall.visit(sl,city,site);
            t.assertTrue(sl.getBlockState(site.below()).is(Blocks.GRASS_BLOCK)&&gd.of(city).marketStalls==0,"wrote before all slices were built");
            cd.builtChunks.addAll(keys);MarketHall.visit(sl,city,site);MarketHall.visit(sl,city,site);
            var traders=sl.getEntitiesOfClass(MarketTrader.class,new AABB(site,end));
            t.assertTrue(gd.of(city).marketStalls==15&&traders.size()==4&&traders.stream().map(MarketTrader::trade).distinct().count()==4
                &&sl.getBlockState(site.offset(3,0,2)).isAir()&&sl.getBlockState(site.offset(10,0,1)).is(ModBlocks.ATM.get()),
                "mixed park slices left an incomplete market or duplicate buyers");
            traders.forEach(MarketTrader::discard);
        }finally{cd.builtChunks.removeAll(keys);cd.builtChunks.addAll(unchanged);gd.cities.remove(GrowthData.key(city));}
        t.succeed();
    }
}
