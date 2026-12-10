package com.maniaccity.world;

import com.maniaccity.data.*;
import com.maniaccity.market.MarketTrader;
import com.maniaccity.registry.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import java.util.ArrayList;
import java.util.stream.Collectors;

/** The NW corner of the core park is the same in every city, including anarchy cities. */
public final class MarketHall {
    private MarketHall(){}
    private static final int X=CityLayout.lotX(1)+1,Z=CityLayout.lotZ(1)+2;
    public static BlockPos corner(CityInfo city){return CityLayout.of(city).abs(X,0,Z);}
    public static void build(Canvas c){
        if(!c.clip.intersects(c.info.ox()+X,c.info.oz()+Z,c.info.ox()+X+12,c.info.oz()+Z+8))return;
        c.fill(X,0,Z,X+12,6,Z+8,Canvas.air());
        c.fill(X,-1,Z,X+12,-1,Z+8,Blocks.POLISHED_ANDESITE);
        c.walls(X,0,Z+1,X+12,3,Z+8,Blocks.BRICKS);
        c.fill(X+1,1,Z+8,X+11,2,Z+8,Blocks.LIGHT_BLUE_STAINED_GLASS);
        c.fill(X,0,Z+5,X,2,Z+6,Canvas.air()); // service aisle opens onto the west pavement
        c.fill(X+4,0,Z+1,X+8,2,Z+1,Canvas.air());
        c.fill(X,4,Z+1,X+12,4,Z+8,Blocks.DARK_OAK_PLANKS);
        for(int i=0;i<=12;i++)c.set(X+i,3,Z,(i%3==0)?Blocks.SMOOTH_QUARTZ:Blocks.GREEN_TERRACOTTA);
        Block[] samples={Blocks.STRIPPED_OAK_LOG,Blocks.IRON_BLOCK,Blocks.GOLD_BLOCK,Blocks.DIAMOND_BLOCK};
        for(int i=0;i<4;i++){
            int x=X+2+i*3;c.set(x,0,Z+4,Blocks.DARK_OAK_PLANKS);c.set(x-1,0,Z+4,samples[i]);
            c.set(x,3,Z+4,Blocks.OCHRE_FROGLIGHT);
        }
        c.atm(X+10,0,Z+1,Direction.NORTH);
    }
    private static boolean oldPark(ServerLevel sl,Canvas before,BlockPos pos){
        var actual=sl.getBlockState(pos);var expected=before.planned(pos);
        if(actual.is(expected.getBlock())||actual.isAir()&&(expected.isAir()||expected.is(BlockTags.LEAVES)))return true;
        // Vanilla random ticks turn grass to dirt beneath the park's two shade trees.
        if(!actual.is(Blocks.DIRT)||!expected.is(Blocks.GRASS_BLOCK))return false;
        var trunk=before.planned(pos.above());
        return trunk.is(BlockTags.LOGS)&&sl.getBlockState(pos.above())==trunk;
    }
    public static void visit(ServerLevel sl,CityInfo city,BlockPos visitor){
        var o=corner(city);if(!o.closerThan(visitor,110))return;
        var gd=GrowthData.get(sl.getServer());var g=gd.of(city);
        if(g.marketStalls==15||g.marketStalls<0||!sl.hasChunksAt(o,o.offset(12,6,8)))return;
        if(g.marketStalls==0){
            var cd=CityData.get(sl.getServer());
            for(int x=o.getX()>>4;x<=(o.getX()+12)>>4;x++)for(int z=o.getZ()>>4;z<=(o.getZ()+8)>>4;z++)
                if(!cd.isChunkBuilt(city.dim()+"|"+x+"|"+z))return;
            var clip=BoundingBox.fromCorners(o.below(),o.offset(12,6,8));
            var before=new Canvas(sl,clip,city);before.recordMode=true;CityBuilder.park(before);
            var after=new Canvas(sl,clip,city);after.recordMode=true;build(after);
            // A save can straddle two generator versions. Each slice must match one complete plan
            // and the whole site must pass inspection before the first write.
            var slices=after.recordedEdits().stream().collect(Collectors.groupingBy(e->new ChunkPos(e.pos())));
            var edits=new ArrayList<Canvas.BlockEdit>();
            for(var slice:slices.values()){
                if(slice.stream().allMatch(e->sl.getBlockState(e.pos())==e.state()))continue;
                for(var e:slice)if(!oldPark(sl,before,e.pos())){
                    com.maniaccity.ManiacCity.LOGGER.debug("Keeping occupied market site at {}: found {} at {} (park: {})",
                        o,sl.getBlockState(e.pos()),e.pos(),before.planned(e.pos()));
                    g.marketStalls=-1;gd.setDirty();return;
                }
                edits.addAll(slice);
            }
            for(var e:edits)if(sl.getBlockState(e.pos())!=e.state())sl.setBlock(e.pos(),e.state(),Canvas.WRITE_FLAGS);
        }
        for(var trade:MarketTrader.Trade.values()){
            int i=trade.ordinal();if((g.marketStalls&(1<<i))!=0)continue;
            var npc=ModEntities.MARKET_TRADER.get().create(sl);if(npc==null)continue;
            npc.atStand(trade,o.offset(2+3*i,0,5));if(sl.addFreshEntity(npc)){g.marketStalls|=1<<i;gd.setDirty();}
        }
    }
}
