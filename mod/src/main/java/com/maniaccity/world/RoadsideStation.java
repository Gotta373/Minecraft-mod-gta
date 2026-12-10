package com.maniaccity.world;

import com.maniaccity.data.CityData;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.util.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;

/** A ground-level drive-through. Survey the entire footprint before moving even one block. */
public final class RoadsideStation {
    private RoadsideStation() {}
    private static final int INTERVAL=512, MARGIN=36;
    private enum Result { BUILT, UNSUITABLE, UNLOADED }
    private record Tile(int x,int z,int ground,int top,int y,double u,double v) {}
    private record Frame(double x,double z,double dx,double dz,int side) {
        BlockPos pos(double u,int y,double v) {
            return BlockPos.containing(x+dx*u-dz*v*side,y,z+dz*u+dx*v*side);
        }
    }

    public static void visit(MinecraftServer server,HighwayData data) {
        for(var sl:server.getAllLevels()) for(var driver:sl.players()) {
            String dim=Levels.dimOf(sl);
            for(var h:data.roads) {
                if(!dim.equals(h.dim) || h.quality<2 || h.segments()<150) continue;
                for(int i=48;i<h.segments()-MARGIN;i+=24) {
                    if(h.stops.containsKey(i/INTERVAL)) continue;
                    if(h.triedStops.get(i) || !h.isDone(i) || Math.hypot((h.xs[i]>>4)-driver.getX(),(h.zs[i]>>4)-driver.getZ())>120) continue;
                    boolean built=true;
                    for(int j=i-MARGIN;j<=i+MARGIN;j++) if(!h.isDone(j)) {built=false;break;}
                    if(!built) continue;
                    int first=((h.ax^h.bz^i/INTERVAL)&1)==0?1:-1;
                    var a=site(sl,data,h,i,first);
                    if(a==Result.BUILT) return;
                    var b=site(sl,data,h,i,-first);
                    if(b==Result.BUILT) return;
                    if(a==Result.UNSUITABLE && b==Result.UNSUITABLE) {h.triedStops.set(i);return;}
                }
            }
        }
    }

    private static Result site(ServerLevel sl,HighwayData data,Highway h,int i,int side) {
        if(Roundabouts.near(h,i,70)!=null)return Result.UNSUITABLE;
        double dx=h.xs[i+12]-h.xs[i-12], dz=h.zs[i+12]-h.zs[i-12], len=Math.hypot(dx,dz);
        if(len<16*20) return Result.UNSUITABLE;
        Frame f=new Frame(h.xs[i]/16.0,h.zs[i]/16.0,dx/len,dz/len,side);
        for(int k=-32;k<=32;k+=4) {
            var predicted=f.pos(k,0,0);
            if(Math.hypot(predicted.getX()-(h.xs[i+k]>>4),predicted.getZ()-(h.zs[i+k]>>4))>1.5) return Result.UNSUITABLE;
        }
        BlockPos pump=f.pos(0,h.ys[i],24);
        for(var v:data.villages) if(h.dim.equals(v.dim) && Math.max(Math.abs(pump.getX()-v.x),Math.abs(pump.getZ()-v.z))<68) return Result.UNSUITABLE;
        for(var city:CityData.get(sl.getServer()).cities) if(h.dim.equals(city.dim()) &&
            Math.max(Math.abs(pump.getX()-city.center().x),Math.abs(pump.getZ()-city.center().z))<city.sizeX()/2+40) return Result.UNSUITABLE;
        for(var road:data.roads) if(h.dim.equals(road.dim)) {
            for(var p:road.stops.values()) if(p.distSqr(pump)<275*275) return Result.UNSUITABLE;
            if(road!=h) for(int j=0;j<road.length();j+=8) {
                if(!road.runNear(j,pump.getX(),pump.getZ(),32)) {j+=56;continue;}
                if(Math.hypot((road.xs[j]>>4)-pump.getX(),(road.zs[j]>>4)-pump.getZ())<32) return Result.UNSUITABLE;
            }
        }
        int minX=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
        for(int u:new int[]{-31,31}) for(int v:new int[]{3,34}) {
            var p=f.pos(u,0,v);
            minX=Math.min(minX,p.getX()); maxX=Math.max(maxX,p.getX()); minZ=Math.min(minZ,p.getZ()); maxZ=Math.max(maxZ,p.getZ());
        }
        for(int x=minX>>4;x<=maxX>>4;x++) for(int z=minZ>>4;z<=maxZ>>4;z++)
            if(sl.getChunkSource().getChunkNow(x,z)==null) return Result.UNLOADED;
        int center=ground(sl,pump.getX(),pump.getZ(),h.ys[i]);
        if(center==Integer.MIN_VALUE || Math.abs(center+1-h.ys[i])>4) return Result.UNSUITABLE;
        int pad=center+1;
        var tiles=new ArrayList<Tile>();
        for(int x=minX;x<=maxX;x++) for(int z=minZ;z<=maxZ;z++) {
            double rx=x+.5-f.x, rz=z+.5-f.z, u=rx*f.dx+rz*f.dz, v=(-rx*f.dz+rz*f.dx)*side;
            boolean apron=Math.abs(u)<=13 && v>=15 && v<=32;
            // Two diagonal mouths flare into a six-block driveway on each side of the island.
            boolean mouth=v>=4 && v<=22 && Math.abs(Math.abs(u)-(31-v))<=4.3;
            if(!apron && !mouth) continue;
            int deck=h.ys[i+(int)Math.round(u)], y=(int)Math.round(Mth.lerp(Mth.clamp((v-9)/11,0,1),deck,pad));
            int g=ground(sl,x,z,y);
            if(g==Integer.MIN_VALUE || Math.abs(y-1-g)>3) return Result.UNSUITABLE;
            if(v>=15 && sl.getBlockState(new BlockPos(x,g,z)).is(Blocks.GRAY_CONCRETE)) return Result.UNSUITABLE;
            var under=new BlockPos(x,g-1,z);
            if(sl.isEmptyBlock(under) || !sl.getFluidState(under).isEmpty()) return Result.UNSUITABLE;
            int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
            tiles.add(new Tile(x,z,g,top,y,u,v));
        }
        // A cardinal building footprint stays watertight even beside diagonal roads.
        BlockPos cafe = f.pos(0,pad,36);
        Direction front = Direction.getNearest(f.dz*side, 0, -f.dx*side);
        Direction right = front.getClockWise(), back = front.getOpposite();
        var cafeBases = new ArrayList<BlockPos>();
        var cafeGround = new ArrayList<Integer>();
        for (int x=-6; x<=6; x++) for (int z=-3; z<=7; z++) {
            BlockPos base = cafe.relative(right,x).relative(back,z);
            if (sl.getChunkSource().getChunkNow(base.getX()>>4,base.getZ()>>4)==null) return Result.UNLOADED;
            int g=ground(sl,base.getX(),base.getZ(),pad);
            if (g==Integer.MIN_VALUE || Math.abs(pad-1-g)>3) return Result.UNSUITABLE;
            // The foundation may meet the paved apron but cannot overhang an unsupported column.
            if (sl.isEmptyBlock(base.atY(g-1)) || !sl.getFluidState(base.atY(g-1)).isEmpty()) return Result.UNSUITABLE;
            cafeBases.add(base);
            cafeGround.add(g);
        }
        for(Tile tile:tiles) {
            var p=new BlockPos(tile.x,tile.y-1,tile.z);
            for(int y=tile.ground+1;y<p.getY();y++) set(sl,p.atY(y),Blocks.GRAVEL);
            for(int y=p.getY()+1;y<=tile.top;y++) set(sl,p.atY(y),Blocks.AIR);
            if(tile.v>=7.5 || tile.ground!=p.getY()) set(sl,p,tile.v<15 ? Blocks.GRAY_CONCRETE :
                Math.abs(tile.u)<12 && (Math.abs(tile.v-15.5)<.45 || Math.abs(tile.v-31.5)<.45) ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
            if(Math.abs(tile.u)<=8.5 && Math.abs(tile.v-24)<=6.5) {
                boolean rim=Math.abs(tile.u)>7.4 || Math.abs(tile.v-24)>5.4;
                set(sl,p.atY(pad+5),rim?Blocks.RED_CONCRETE:Blocks.QUARTZ_BLOCK);
                if(!rim && Math.abs(tile.u)%5<1 && Math.abs(Math.abs(tile.v-24)-4)<.7) set(sl,p.atY(pad+5),Blocks.SEA_LANTERN);
            }
        }
        for(int u:new int[]{-7,7}) for(int y=pad;y<pad+5;y++) set(sl,f.pos(u,y,24),Blocks.SMOOTH_QUARTZ);
        for(int u:new int[]{-3,3}) set(sl,f.pos(u,pad,24),ModBlocks.FUEL_PUMP.get());
        for (int n=0;n<cafeBases.size();n++) {
            BlockPos p=cafeBases.get(n);
            int g=cafeGround.get(n);
            int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ())-1;
            for (int y=g+1;y<pad-1;y++) set(sl,p.atY(y),Blocks.GRAVEL);
            set(sl,p.below(),Blocks.LIGHT_GRAY_CONCRETE);
            for (int y=pad;y<=top;y++) {
                // The access patio can touch the existing canopy; leave installed station fixtures alone.
                if (y<pad+5 || !sl.getBlockState(p.atY(y)).is(Blocks.QUARTZ_BLOCK)
                    && !sl.getBlockState(p.atY(y)).is(Blocks.RED_CONCRETE)) set(sl,p.atY(y),Blocks.AIR);
            }
        }
        FuelCafe.build((x,y,z,state) -> sl.setBlock(cafe.relative(right,x).relative(back,z).offset(0,y,0),state,Canvas.WRITE_FLAGS),front,6,7);
        var toPumps=front;
        var atm=f.pos(11,pad,26);
        var low=ModBlocks.ATM.get().defaultBlockState().setValue(com.maniaccity.block.DoubleAtmBlock.FACING,toPumps);
        sl.setBlock(atm,low,Canvas.WRITE_FLAGS);
        sl.setBlock(atm.above(),low.setValue(com.maniaccity.block.DoubleAtmBlock.HALF,
            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),Canvas.WRITE_FLAGS);
        var marker=f.pos(-11,pad,30);
        for(int n=0;n<4;n++) set(sl,marker.above(n),Blocks.RED_CONCRETE);
        set(sl,marker.above(4),Blocks.SEA_LANTERN);
        var sign=marker.above(5);
        int rot=Math.floorMod((int)Math.round(8*Math.atan2(-f.dz*side,f.dx*side)/Math.PI)+8,16);
        sl.setBlock(sign,Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION,rot),Canvas.WRITE_FLAGS);
        if(sl.getBlockEntity(sign) instanceof SignBlockEntity s) {
            var text=s.getFrontText().setMessage(1,Component.translatable("highway.maniaccity.fuel")).setHasGlowingText(true);
            s.setText(text,true); s.setText(text,false); s.setWaxed(true);
        }
        h.stops.put(i/INTERVAL,pump.atY(pad));
        data.setDirty();
        return Result.BUILT;
    }

    /** Highest dry, solid ground. A bridge deck, a rooftop or the surface of water is not land. */
    private static int ground(ServerLevel sl,int x,int z,int y) {
        int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
        if(top>y+32 || top<y-5) return Integer.MIN_VALUE;
        var p=new BlockPos.MutableBlockPos();
        for(int gy=top;gy>=y-5;gy--) {
            var b=sl.getBlockState(p.set(x,gy,z));
            if(!b.getFluidState().isEmpty() || b.hasBlockEntity()) return Integer.MIN_VALUE;
            if(b.isAir() || b.canBeReplaced() || b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS) ||
                b.is(Blocks.LANTERN) || b.is(Blocks.COBBLESTONE_WALL)) continue;
            if(b.is(BlockTags.DIRT) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD) ||
                b.is(Blocks.GRAVEL) || b.is(Blocks.CLAY) || b.is(Blocks.SNOW_BLOCK) || b.is(Blocks.GRAY_CONCRETE) ||
                b.is(Blocks.BLACK_CONCRETE) || b.is(Blocks.WHITE_CONCRETE) || b.is(Blocks.YELLOW_CONCRETE) ||
                b.is(Blocks.SMOOTH_STONE) || b.is(Blocks.POLISHED_ANDESITE)) return gy;
            break;
        }
        return Integer.MIN_VALUE;
    }

    private static void set(ServerLevel sl,BlockPos p,Block b) {
        BlockState state=b.defaultBlockState();
        if(sl.getBlockState(p)!=state) sl.setBlock(p,state,Canvas.WRITE_FLAGS);
    }
}
