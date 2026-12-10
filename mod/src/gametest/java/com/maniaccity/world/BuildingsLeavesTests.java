package com.maniaccity.world;

import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class BuildingsLeavesTests {
    @GameTest(template="plot",batch="buildingsLeaves155")
    public static void lateLeavesRestoreOnlyVegetationCandidates(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(6,8,6));
        // MarketHall replaces the old NW tree (4,4); use the intact east-side park tree.
        int x=CityLayout.lotX(1)+28,z=CityLayout.lotZ(1)+6;
        var city=new CityInfo(sl.dimension().location().toString(),base.getX()-x,base.getZ()-z,base.getY(),19);
        var trunk=base.above(2); var crown=base.offset(1,3,0);
        var remnant=base.above(24); var playerLeaves=remnant.east();
        var customWall=base.offset(1,2,0);
        var clip=BoundingBox.fromCorners(base.offset(-2,0,-2),base.offset(2,25,2));
        var plan=new Canvas(sl,clip,city); plan.recordMode=true; CityPiece.buildings(plan);
        t.assertTrue(plan.planned(trunk).is(Blocks.OAK_LOG)||plan.planned(trunk).is(Blocks.BIRCH_LOG),"fixture missed planned trunk");
        t.assertTrue(plan.planned(crown).hasProperty(LeavesBlock.PERSISTENT),"fixture missed planned park crown");
        t.assertTrue(plan.planned(remnant).isAir(),"fixture missed planned air");
        for(var p:List.of(trunk,crown,remnant)) sl.setBlock(p,Blocks.OAK_LEAVES.defaultBlockState(),Canvas.WRITE_FLAGS);
        var persistent=Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        sl.setBlock(playerLeaves,persistent,Canvas.WRITE_FLAGS);
        sl.setBlock(customWall,Blocks.DIAMOND_BLOCK.defaultBlockState(),Canvas.WRITE_FLAGS);
        for(var cp:List.of(new ChunkPos(trunk),new ChunkPos(crown),new ChunkPos(remnant)).stream().distinct().toList())
            CityDrainage.repair(sl,city,sl.getChunk(cp.x,cp.z));
        t.assertTrue(sl.getBlockState(trunk)==plan.planned(trunk),"natural leaves survived in planned solid block");
        t.assertTrue(sl.getBlockState(crown)==plan.planned(crown)&&sl.getBlockState(crown).getValue(LeavesBlock.PERSISTENT),
            "planned park crown not restored to persistent leaves");
        t.assertTrue(sl.isEmptyBlock(remnant),"unplanned canopy survived");
        t.assertTrue(sl.getBlockState(playerLeaves)==persistent&&sl.getBlockState(customWall).is(Blocks.DIAMOND_BLOCK),
            "cleanup changed player foliage or rebuilt an unrelated wall");
        t.succeed();
    }

    @GameTest(template="plot",batch="buildingsLeaves155")
    public static void loadedCanopyBeyondOldRepairRadius(GameTestHelper t) {
        var sl=t.getLevel(); var leaf=t.absolutePos(new BlockPos(6,32,6));
        int x=CityLayout.lotX(1)+23,z=CityLayout.lotZ(1)+23;
        var city=new CityInfo(sl.dimension().location().toString(),leaf.getX()-x,leaf.getZ()-z,leaf.getY()-24,155);
        var cp=new ChunkPos(leaf); var player=new ChunkPos(cp.x-4,cp.z);
        // The production visit must never force-load these; the test explicitly supplies the loaded fixture.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)sl.getChunk(cp.x+dx,cp.z+dz);
        var data=CityData.get(sl.getServer()); var growth=GrowthData.get(sl.getServer()).of(city);
        var checked=growth.drainedChunks; var prior=growth.priorDrainageChunks;
        var oldBuilt=new java.util.HashSet<>(data.builtChunks); var oldChecked=new java.util.HashSet<>(checked);
        var oldPrior=new java.util.HashSet<>(prior); var lava=leaf.south(); var oldLava=sl.getBlockState(lava);
        try {
            data.builtChunks.clear(); checked.clear(); prior.clear(); prior.add(cp.toLong());
            data.markChunkBuilt(city.dim()+"|"+cp.x+"|"+cp.z);
            sl.setBlock(leaf,Blocks.OAK_LEAVES.defaultBlockState(),Canvas.WRITE_FLAGS);
            sl.setBlock(lava,Blocks.LAVA.defaultBlockState(),Canvas.WRITE_FLAGS);
            t.assertTrue(CityDrainage.visit(sl,city,player)&&sl.isEmptyBlock(leaf),
                "loaded canopy four chunks away waits for player approach");
            t.assertTrue(checked.contains(cp.toLong()),"successful repair not recorded");
            t.assertTrue(sl.getBlockState(lava).is(Blocks.LAVA),"foliage migration repeated old liquid cleanup");
            t.assertTrue(!CityDrainage.visit(sl,city,player),"checked chunk repaired repeatedly");
        } finally {
            data.builtChunks.clear(); data.builtChunks.addAll(oldBuilt);
            checked.clear(); checked.addAll(oldChecked); prior.clear(); prior.addAll(oldPrior);
            sl.setBlock(lava,oldLava,Canvas.WRITE_FLAGS);
        }
        t.succeed();
    }

    @GameTest(template="plot",batch="buildingsLeaves155")
    public static void oldDrainageMarkerRescansAndNewMarkerRoundTrips(GameTestHelper t) {
        var city=new CityInfo("minecraft:overworld",0,0,64,155);
        long key=ChunkPos.asLong(5,7);
        var data=new GrowthData(); data.of(city).drainedChunks.add(key); data.of(city).treasury=1234;
        var legacy=data.save(new CompoundTag());
        var savedCity=legacy.getList("Cities",Tag.TAG_COMPOUND).getCompound(0);
        savedCity.remove("Drainage155"); savedCity.putLongArray("Drainage15",new long[]{key});
        var upgraded=GrowthData.load(legacy);
        t.assertTrue(upgraded.of(city).drainedChunks.isEmpty(),"old failed cleanup marker prevents rescan");
        t.assertTrue(upgraded.of(city).priorDrainageChunks.contains(key),"old liquid cleanup marker lost");
        t.assertTrue(upgraded.of(city).treasury==1234,"cleanup migration reset unrelated city data");
        upgraded.of(city).drainedChunks.add(key);
        var roundTrip=upgraded.save(new CompoundTag());
        t.assertTrue(roundTrip.getList("Cities",Tag.TAG_COMPOUND).getCompound(0).contains("Drainage155"),
            "new cleanup version not persisted");
        var loaded=GrowthData.load(roundTrip).of(city);
        t.assertTrue(loaded.drainedChunks.contains(key)&&loaded.priorDrainageChunks.contains(key),
            "new checked marker or old liquid-cleanup protection lost on reload");
        t.succeed();
    }

    private static Map<BlockPos,BlockState> edits(Canvas c) {
        var map=new HashMap<BlockPos,BlockState>();
        for(var edit:c.recordedEdits())map.put(edit.pos(),edit.state());
        return map;
    }

    @GameTest(template="plot",batch="buildingsLeaves155")
    public static void blueTowersKeepAccessAndChunkSliceParity(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(4,8,4));
        var city=new CityInfo(sl.dimension().location().toString(),base.getX(),base.getZ(),base.getY(),155);
        for(int x1:new int[]{0,3}) for(int w:new int[]{12,18}) for(int floors:new int[]{6,12}) {
            int z1=0,x2=x1+w-1,z2=11,door=x1+(w>=14?8:5);
            var clip=BoundingBox.fromCorners(base.offset(x1-1,-1,-1),base.offset(x2+1,4*floors+23,z2+1));
            var full=new Canvas(sl,clip,city); full.profile=null; full.recordMode=true;
            Extras.towerAt(full,x1,z1,w,12,floors);
            t.assertTrue(full.planned(base.offset(x1,1,z1)).is(Blocks.WHITE_CONCRETE),"blue facade lacks light corner pier");
            t.assertTrue(full.planned(base.offset(x1+2,0,z1)).is(Blocks.SMOOTH_STONE),"blue facade lacks stone plinth");
            t.assertTrue(full.planned(base.offset(x1+5,5,z2+1)).is(Blocks.IRON_BARS),"rear balcony screen missing");
            t.assertTrue(full.planned(base.offset(x1+2,1,z1)).is(x1==3?Blocks.LIGHT_BLUE_STAINED_GLASS_PANE:Blocks.GLASS_PANE),
                "window rhythm changed");
            t.assertTrue(full.planned(base.offset(door,0,z1)).is(Blocks.SPRUCE_DOOR)
                &&full.planned(base.offset(door,1,z1)).is(Blocks.SPRUCE_DOOR),"street door blocked");
            for(int k=0;k<floors;k++)for(int dz=1;dz<=3;dz++)
                t.assertTrue(full.planned(base.offset(x1+1,4*k+3,z1+dz)).isAir(),"stair headroom blocked by facade");
            int beacon=4*floors+(floors>=10?22:15);
            t.assertTrue(full.planned(base.offset(x1+w/2,beacon,6)).is(Blocks.REDSTONE_LAMP),"antenna moved");
            int cut=base.getX()+x1+7;
            var left=new Canvas(sl,new BoundingBox(clip.minX(),clip.minY(),clip.minZ(),cut,clip.maxY(),clip.maxZ()),city);
            var right=new Canvas(sl,new BoundingBox(cut+1,clip.minY(),clip.minZ(),clip.maxX(),clip.maxY(),clip.maxZ()),city);
            left.profile=null; right.profile=null; left.recordMode=true; right.recordMode=true;
            Extras.towerAt(left,x1,z1,w,12,floors); Extras.towerAt(right,x1,z1,w,12,floors);
            var slices=edits(left); slices.putAll(edits(right));
            t.assertTrue(edits(full).equals(slices),"blue facade depends on chunk clip/order");
        }
        var grey=new Canvas(sl,BoundingBox.fromCorners(base.offset(0,-1,-1),base.offset(20,50,13)),city);
        grey.profile=null; grey.recordMode=true; Extras.towerAt(grey,1,0,18,12,6);
        t.assertTrue(grey.planned(base.offset(1,1,0)).is(Blocks.GRAY_CONCRETE),"non-blue tower changed");
        t.succeed();
    }
}
