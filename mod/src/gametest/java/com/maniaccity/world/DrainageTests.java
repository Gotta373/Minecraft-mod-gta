package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class DrainageTests {
    @GameTest(template="plot",batch="vegetation154") public static void lateTreeAndGrassAreCleared(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(4,8,4));
        int x=CityLayout.lotX(1)+23,z=CityLayout.lotZ(1)+23;
        var city=new CityInfo(sl.dimension().location().toString(),at.getX()-x,at.getZ()-z,at.getY(),19);
        var log=at.above(12);var leaf=log.above();var grass=log.north();
        sl.setBlock(log,Blocks.OAK_LOG.defaultBlockState(),Canvas.WRITE_FLAGS);
        sl.setBlock(leaf,Blocks.OAK_LEAVES.defaultBlockState(),Canvas.WRITE_FLAGS);
        sl.setBlock(grass,Blocks.GRASS.defaultBlockState(),Canvas.WRITE_FLAGS);
        for(var p:List.of(log,leaf,grass))CityDrainage.repair(sl,city,sl.getChunkAt(p));
        t.assertTrue(sl.isEmptyBlock(log)&&sl.isEmptyBlock(leaf)&&sl.isEmptyBlock(grass),"unplanned floating vegetation survived");
        t.succeed();
    }
    @GameTest(template="plot",batch="drainage15") public static void clearSpringsAndPortalButKeepCityWater(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(5,8,5));
        int x=CityLayout.lotX(1)+24,z=CityLayout.lotZ(1)+24;
        var city=new CityInfo(sl.dimension().location().toString(),at.getX()-x,at.getZ()-z,at.getY(),19);
        var water=at.above(3);var lava=at.east().above();var frame=at.north().above();
        sl.setBlock(at.below(),Blocks.WATER.defaultBlockState(),2);
        sl.setBlock(water,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,8),2);
        sl.setBlock(lava,Blocks.LAVA.defaultBlockState(),2);sl.setBlock(frame,Blocks.CRYING_OBSIDIAN.defaultBlockState(),2);
        var templates=sl.getStructureManager();var id=new ResourceLocation("minecraft","ruined_portal/portal_1");
        var template=templates.get(id).orElseThrow();var local=template.filterBlocks(BlockPos.ZERO,new StructurePlaceSettings(),Blocks.OBSIDIAN).get(0).pos();
        var piece=new RuinedPortalPiece(templates,frame.subtract(local),RuinedPortalPiece.VerticalPlacement.ON_LAND_SURFACE,
            new RuinedPortalPiece.Properties(),id,template,Rotation.NONE,Mirror.NONE,BlockPos.ZERO);
        var type=sl.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.RUINED_PORTAL_STANDARD);
        var chunk=sl.getChunkAt(frame);var cp=chunk.getPos();var start=new StructureStart(type,cp,0,new PiecesContainer(List.of(piece)));
        var saved=new HashMap<>(chunk.getAllStarts());boolean hadRef=chunk.getReferencesForStructure(type).contains(cp.toLong());
        chunk.setStartForStructure(type,start);chunk.addReferenceForStructure(type,cp.toLong());
        var keep=new BlockPos(frame.getX(),piece.getBoundingBox().maxY()+1,frame.getZ());
        sl.setBlock(keep,Blocks.OBSIDIAN.defaultBlockState(),2);
        try{
            for(var p:List.of(water,lava,frame,keep))CityDrainage.repair(sl,city,sl.getChunkAt(p));
            t.assertTrue(sl.isEmptyBlock(water)&&sl.isEmptyBlock(lava)&&sl.isEmptyBlock(frame),"spill or registered portal survived");
            t.assertTrue(sl.getBlockState(at.below()).is(Blocks.WATER)&&sl.getBlockState(keep).is(Blocks.OBSIDIAN),"pond or player obsidian in portal fringe destroyed");
        }finally{chunk.setAllStarts(saved);if(!hadRef)chunk.getReferencesForStructure(type).remove(cp.toLong());}
        List<int[]> lots;long seed=0;
        do{seed+=982451653L;lots=CityLayout.of(new CityInfo(city.dim(),0,0,64,seed)).lotsOf(CityLayout.LotKind.DOWNTOWN);}while(lots.isEmpty());
        var lot=lots.get(0);var fountain=at.east(5).above(2);var flow=fountain.east().below();
        var plaza=new CityInfo(city.dim(),fountain.getX()-CityLayout.rawX(lot[0])-17,fountain.getZ()-CityLayout.rawZ(lot[1])-19,at.getY(),seed);
        sl.setBlock(fountain,Blocks.WATER.defaultBlockState(),2);sl.setBlock(flow,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,1),2);
        for(var p:List.of(flow,fountain))CityDrainage.repair(sl,plaza,sl.getChunkAt(p));
        t.assertTrue(sl.getBlockState(flow).is(Blocks.WATER)&&sl.getBlockState(fountain).is(Blocks.WATER),"fountain drained");
        var plot=new com.maniaccity.data.GrowthData.Plot();plot.type=PlotBuilder.FOUNTAIN;plot.custom=true;
        plot.cx=x-PlotBuilder.PLOT/2;plot.cz=z-PlotBuilder.PLOT/2;
        var plots=com.maniaccity.data.GrowthData.get(sl.getServer()).of(city).plots;plots.add(plot);
        try{
            var cascade=at.above(3);sl.setBlock(cascade,Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,8),2);
            sl.setBlock(lava,Blocks.LAVA.defaultBlockState(),2);CityDrainage.repair(sl,city,sl.getChunkAt(cascade));
            CityDrainage.repair(sl,city,sl.getChunkAt(lava));
            t.assertTrue(sl.getBlockState(cascade).is(Blocks.WATER)&&sl.isEmptyBlock(lava),"planned fountain flow or lava treated as the wrong liquid");
        }finally{plots.remove(plot);}
        t.succeed();
    }
}
