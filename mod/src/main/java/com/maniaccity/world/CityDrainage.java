package com.maniaccity.world;

import com.maniaccity.data.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalStructure;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;
import java.util.*;

/** One-time repair of populated chunks. Inspect only the urban footprint and never rebuild whole lots. */
public final class CityDrainage {
    private CityDrainage(){}
    public static boolean visit(ServerLevel sl,CityInfo city,ChunkPos player){
        if(player.getMaxBlockX()<city.ox()-64||player.getMinBlockX()>city.ox()+CityInfo.SIZE+64
            ||player.getMaxBlockZ()<city.oz()-64||player.getMinBlockZ()>city.oz()+CityInfo.SIZE+64)return false;
        var gd=GrowthData.get(sl.getServer());var growth=gd.of(city);var checked=growth.drainedChunks;
        var cd=CityData.get(sl.getServer());
        for(int r=0;r<=6;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            int x=player.x+dx,z=player.z+dz;long key=ChunkPos.asLong(x,z);
            if(x<city.ox()>>4||z<city.oz()>>4||x>(city.ox()+CityInfo.SIZE-1)>>4||z>(city.oz()+CityInfo.SIZE-1)>>4
                ||checked.contains(key)||!cd.isChunkBuilt(city.dim()+"|"+x+"|"+z))continue;
            var chunk=sl.getChunkSource().getChunkNow(x,z);
            if(chunk==null||!sl.hasChunksAt((x<<4)-1,(z<<4)-1,(x<<4)+16,(z<<4)+16))continue;
            repair(sl,city,chunk,!growth.priorDrainageChunks.contains(key));
            checked.add(key);growth.priorDrainageChunks.add(key);gd.setDirty();return true;
        }
        return false;
    }

    private record Portal(BoundingBox fringe,Map<BlockPos,Block> original){
        boolean matches(BlockPos p,BlockState s){
            if(!fringe.isInside(p))return false;
            if(s.is(Blocks.NETHERRACK)||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.LAVA))return true;
            var block=original.get(p);if(block==null)return false;
            return s.is(block)||(block==Blocks.OBSIDIAN&&s.is(Blocks.CRYING_OBSIDIAN))||
                (block.defaultBlockState().is(net.minecraft.tags.BlockTags.STONE_BRICKS) && s.is(net.minecraft.tags.BlockTags.STONE_BRICKS));
        }
    }
    // Match frame, gold and masonry to their transformed template positions. A player's obsidian
    // or chest in the same bounding box is not evidence of a ruined portal.
    private static List<Portal> portals(ServerLevel sl,ChunkPos cp){
        var out=new ArrayList<Portal>();
        for(var start:sl.structureManager().startsForStructure(cp,s->s instanceof RuinedPortalStructure))
            for(var part:start.getPieces())if(part instanceof RuinedPortalPiece piece){
                Map<BlockPos,Block> blocks=new HashMap<>();
                var settings=piece.placeSettings().copy().setBoundingBox(null);
                for(var b:List.of(Blocks.OBSIDIAN,Blocks.CRYING_OBSIDIAN,Blocks.GOLD_BLOCK,Blocks.CHEST,Blocks.IRON_BARS,
                    Blocks.STONE_BRICKS,Blocks.CRACKED_STONE_BRICKS,Blocks.MOSSY_STONE_BRICKS,Blocks.CHISELED_STONE_BRICKS,
                    Blocks.STONE_BRICK_STAIRS,Blocks.STONE_BRICK_SLAB,Blocks.STONE_BRICK_WALL,Blocks.MOSSY_STONE_BRICK_SLAB,
                    Blocks.MOSSY_STONE_BRICK_STAIRS,Blocks.BLACKSTONE,Blocks.POLISHED_BLACKSTONE_BRICKS))
                    for(var a:piece.template().filterBlocks(piece.templatePosition(),settings,b))blocks.put(a.pos(),b);
                out.add(new Portal(piece.getBoundingBox().inflatedBy(7),blocks));
            }
        return out;
    }
    static void repair(ServerLevel sl,CityInfo city,LevelChunk chunk){
        repair(sl,city,chunk,true);
    }
    private static void repair(ServerLevel sl,CityInfo city,LevelChunk chunk,boolean fullRepair){
        var portals=fullRepair?portals(sl,chunk.getPos()):List.<Portal>of();
        var layout=CityLayout.of(city);int gx=chunk.getPos().getMinBlockX(),gz=chunk.getPos().getMinBlockZ(),gy=city.gy();
        var basins=new ArrayList<BoundingBox>();
        var growth=GrowthData.get(sl.getServer()).cities.get(GrowthData.key(city));
        if(growth!=null)for(var plot:growth.plots)if(plot.type==PlotBuilder.FOUNTAIN){
            var o=PlotBuilder.plotOrigin(city,plot);int mx=o[0]+PlotBuilder.PLOT/2,mz=o[1]+PlotBuilder.PLOT/2;
            var basin=new BoundingBox(mx-3,gy,mz-3,mx+2,gy+4,mz+2);
            if(basin.intersects(gx,gz,gx+15,gz+15))basins.add(basin);
        }
        var remnants=new ArrayList<BlockPos>();
        var vegetation=new ArrayList<BlockPos>();
        var spills=new ArrayList<BlockPos>();
        var p=new BlockPos.MutableBlockPos();
        for(int k=0;k<chunk.getSectionsCount();k++){
            int low=sl.getSectionYFromSectionIndex(k)<<4;
            if(low+15<gy-4)continue;
            var sec=chunk.getSection(k);
            if(!sec.maybeHas(s->fullRepair&&liquid(s)||naturalVegetation(s)||!portals.isEmpty()&&ruin(s)))continue;
            for(int x=gx;x<gx+16;x++)for(int z=gz;z<gz+16;z++){
                int lx=x-city.ox(),lz=z-city.oz();if(!layout.containsBlock(lx,lz))continue;
                for(int y=Math.max(low,gy-4);y<low+16;y++){
                    var s=sec.getBlockState(x&15,y&15,z&15);p.set(x,y,z);
                    if(!portals.isEmpty()&&ruin(s)&&portals.stream().anyMatch(b->b.matches(p,s))){
                        if(!s.is(Blocks.CHEST)||sl.getBlockEntity(p) instanceof RandomizableContainerBlockEntity chest
                            &&"minecraft:chests/ruined_portal".equals(chest.saveWithoutMetadata().getString("LootTable")))remnants.add(p.immutable());
                    }else if(y>=gy&&naturalVegetation(s)){
                        if(s.getBlock() instanceof BushBlock ? !s.canSurvive(sl,p)
                            : naturalLeaves(s) || nearNaturalLeaves(chunk,p)) vegetation.add(p.immutable());
                    }else if(fullRepair&&liquid(s)&&y>=gy){
                        // Leave still water in ponds, tanks and waterlogged furniture; remove falling/flowing water and unsupported springs.
                        if(s.is(Blocks.LAVA)||(!s.getFluidState().isSource()||sl.isEmptyBlock(p.below()))
                            &&!fountain(layout,lx,y-gy,lz)&&basins.stream().noneMatch(b->b.isInside(p)))
                            spills.add(p.immutable());
                    }
                }
            }
        }
        if(!remnants.isEmpty()||!vegetation.isEmpty()||!spills.isEmpty()){
            var candidates=new ArrayList<>(remnants);candidates.addAll(vegetation);candidates.addAll(spills);
            int lo=candidates.stream().mapToInt(BlockPos::getY).min().orElseThrow(),hi=candidates.stream().mapToInt(BlockPos::getY).max().orElseThrow();
            var plan=new Canvas(sl,new BoundingBox(gx,lo,gz,gx+15,hi,gz+15),city);plan.recordMode=true;CityPiece.buildings(plan);
            // A late tree can overwrite a planned wall, window or park tree, not just planned air.
            // Restore only the vegetation candidates; never redraw the rest of a player's changed building.
            for(var at:vegetation){
                var next=plan.planned(at);
                if(next!=sl.getBlockState(at))sl.setBlock(at,next,Canvas.WRITE_FLAGS);
            }
            // Scan first so the decision does not depend on the order of the sections/columns.
            for(var at:spills)if(!plan.planned(at).is(Blocks.WATER)||sl.getBlockState(at).is(Blocks.LAVA))
                sl.setBlock(at,Blocks.AIR.defaultBlockState(),Canvas.WRITE_FLAGS);
            for(var at:remnants){
                var next=plan.planned(at);
                if(next.isAir()&&at.getY()<gy)next=(at.getY()==gy-1?Blocks.GRASS_BLOCK:Blocks.DIRT).defaultBlockState();
                if(next!=sl.getBlockState(at)){
                    if(sl.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest)sl.removeBlockEntity(at);
                    sl.setBlock(at,next,Canvas.WRITE_FLAGS);
                }
            }
        }
        if(!fullRepair)return;
        // Seal a spring on the countryside side of a cut, where the neighbouring chunk may have been generated later.
        for(int x=gx;x<gx+16;x++)for(int z=gz;z<gz+16;z++){
            int lx=x-city.ox(),lz=z-city.oz();if(!layout.containsBlock(lx,lz))continue;
            for(var d:Direction.Plane.HORIZONTAL){
                int dx=d.getStepX(),dz=d.getStepZ();if(layout.containsBlock(lx+dx,lz+dz))continue;
                int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,x+dx,z+dz);
                // Follow the whole exposed face, including cuts below street grade.
                for(int y=Math.max(sl.getMinBuildHeight(),gy-4);y<top;y++){
                    p.set(x+dx,y,z+dz);
                    if(liquid(sl.getBlockState(p))&&sl.getBlockState(p.relative(d.getOpposite())).isAir())
                        sl.setBlock(p,Blocks.STONE_BRICKS.defaultBlockState(),Canvas.WRITE_FLAGS);
                }
            }
        }
    }
    private static boolean naturalLeaves(BlockState s){
        return s.hasProperty(LeavesBlock.PERSISTENT)&&!s.getValue(LeavesBlock.PERSISTENT);
    }
    private static boolean naturalVegetation(BlockState s){
        return s.is(net.minecraft.tags.BlockTags.LOGS)||naturalLeaves(s)
            ||s.is(Blocks.GRASS)||s.is(Blocks.TALL_GRASS)||s.is(Blocks.FERN)||s.is(Blocks.LARGE_FERN);
    }
    private static boolean nearNaturalLeaves(LevelChunk chunk,BlockPos at){
        // Snapshot the candidate logs before removing any leaves. Never load a neighbour to look for a crown.
        for(var p:BlockPos.betweenClosed(at.offset(-2,0,-2),at.offset(2,5,2)))
            if((p.getX()>>4)==chunk.getPos().x&&(p.getZ()>>4)==chunk.getPos().z&&naturalLeaves(chunk.getBlockState(p)))return true;
        return false;
    }
    private static boolean liquid(BlockState s){return s.is(Blocks.WATER)||s.is(Blocks.LAVA);}
    private static boolean ruin(BlockState s){
        return s.is(Blocks.OBSIDIAN)||s.is(Blocks.CRYING_OBSIDIAN)||s.is(Blocks.NETHERRACK)||s.is(Blocks.MAGMA_BLOCK)
            ||s.is(Blocks.GOLD_BLOCK)||s.is(Blocks.LAVA)||s.is(Blocks.CHEST)||s.is(Blocks.IRON_BARS)
            ||s.is(net.minecraft.tags.BlockTags.STONE_BRICKS)||s.is(Blocks.STONE_BRICK_STAIRS)||s.is(Blocks.STONE_BRICK_SLAB)
            ||s.is(Blocks.MOSSY_STONE_BRICK_SLAB)||s.is(Blocks.MOSSY_STONE_BRICK_STAIRS)||s.is(Blocks.STONE_BRICK_WALL)
            ||s.is(Blocks.CHISELED_STONE_BRICKS)||s.is(Blocks.BLACKSTONE)||s.is(Blocks.POLISHED_BLACKSTONE_BRICKS);
    }
    private static boolean fountain(CityLayout layout,int x,int y,int z){
        int col=x/CityLayout.PITCH,row=z/CityLayout.PITCH;
        return y<=2&&layout.lot(col,row)==CityLayout.LotKind.DOWNTOWN
            &&Math.abs(x-CityLayout.rawX(col)-17)<=2&&Math.abs(z-CityLayout.rawZ(row)-19)<=2;
    }
}
