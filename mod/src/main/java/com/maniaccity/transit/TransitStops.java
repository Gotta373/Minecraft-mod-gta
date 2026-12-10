package com.maniaccity.transit;

import com.maniaccity.civic.Civic;
import com.maniaccity.data.CityData;
import com.maniaccity.mechanic.CityRegistryMechanic;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.furniture.ModFurniture;
import com.maniaccity.world.Canvas;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;
import static com.maniaccity.transit.TransitNetwork.Gate;

/** Built once per location, including in old saves. Requires all participating chunks to be full. */
public final class TransitStops extends SavedData {
    final Set<Long> installed=new HashSet<>();
    private final Set<Long> seeded=new HashSet<>();
    private record Pad(int x0,int z0,int x1,int z1,int y){
        boolean contains(int x,int z,int height){return x>=x0&&x<=x1&&z>=z0&&z<=z1&&Math.abs(height-y)<10;}
    }
    private final Map<Long,Pad> pads=new HashMap<>();
    public boolean reserved(int x,int z,int y){for(var pad:pads.values())if(pad.contains(x,z,y))return true;return false;}
    public boolean finished(BlockPos desk){return pads.containsKey(desk.asLong());}
    boolean seedCommuters(BlockPos p){if(!seeded.add(p.asLong()))return false;setDirty();return true;}
    public static TransitStops get(ServerLevel sl){return sl.getDataStorage().computeIfAbsent(t->{
        var b=new TransitStops();for(long n:t.getLongArray("Platforms"))b.installed.add(n);for(long n:t.getLongArray("Commuters"))b.seeded.add(n);
        var pads=t.getCompound("Cuttings");for(var k:pads.getAllKeys()){int[] a=pads.getIntArray(k);if(a.length==5)b.pads.put(Long.parseLong(k),new Pad(a[0],a[1],a[2],a[3],a[4]));}return b;
    },TransitStops::new,"maniaccity_transit_stops");}
    @Override public CompoundTag save(CompoundTag t){t.putLongArray("Platforms",installed.stream().mapToLong(Long::longValue).toArray());t.putLongArray("Commuters",seeded.stream().mapToLong(Long::longValue).toArray());
        var cut=new CompoundTag();pads.forEach((k,p)->cut.putIntArray(k.toString(),new int[]{p.x0,p.z0,p.x1,p.z1,p.y}));t.put("Cuttings",cut);return t;}
    static boolean loaded(ServerLevel sl,BlockPos p){return sl.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    static void put(ServerLevel sl,BlockPos p,Block b){sl.setBlock(p,b.defaultBlockState(),Canvas.WRITE_FLAGS);}
    private static boolean roadDebris(net.minecraft.world.level.block.state.BlockState s){
        return s.is(Blocks.GRAY_CONCRETE)||s.is(Blocks.BLACK_CONCRETE)||s.is(Blocks.YELLOW_CONCRETE)
            ||s.is(Blocks.WHITE_CONCRETE)||s.is(Blocks.SMOOTH_STONE)||s.is(Blocks.POLISHED_ANDESITE)
            ||s.is(Blocks.DIRT_PATH)||s.is(Blocks.COBBLESTONE_WALL)||s.is(Blocks.LANTERN)||s.is(Blocks.STONE_BRICKS);
    }
    static void sign(ServerLevel sl,BlockPos p,Direction dir,Component... lines){
        sl.setBlock(p,Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION,(int)(dir.toYRot()/22.5f)&15),Canvas.WRITE_FLAGS);
        text(sl,p,lines);
    }
    static void text(ServerLevel sl,BlockPos p,Component... lines){
        if(sl.getBlockEntity(p) instanceof SignBlockEntity s){
            var text=s.getFrontText();boolean changed=!text.hasGlowingText();
            for(int i=0;i<4;i++){var line=i<lines.length?lines[i]:Component.empty();if(!line.equals(text.getMessage(i,false))){text=text.setMessage(i,line);changed=true;}}
            if(changed){text=text.setHasGlowingText(true);s.setText(text,true);s.setText(text,false);s.setWaxed(true);s.setChanged();}
        }
    }
    public boolean local(ServerLevel sl,RunPath.Stop s){
        var p=s.platform();if(installed.contains(p.asLong()))return true;
        if(!loaded(sl,p))return false;
        CityRegistryMechanic.buildLoadedSlice(sl,CityData.get(sl.getServer()),s.city(),p.getX()>>4,p.getZ()>>4);
        put(sl,p.below(),Blocks.POLISHED_ANDESITE);put(sl,p,ModBlocks.BUS_STOP.get());
        sign(sl,p.above(),Direction.getNearest(s.forward().z,0,-s.forward().x),
            Component.translatable("transit.city_line"),s.name(),Component.literal("$"+BusFleet.fare(s.city())));
        installed.add(p.asLong());setDirty();return true;
    }
    public boolean terminal(ServerLevel sl,Gate g){
        var s=g.stop();if(finished(s.counter()))return true;
        boolean repair=installed.contains(s.counter().asLong());
        var a=g.block(-3,0,4);var b=g.block(26,0,30);var cd=CityData.get(sl.getServer());
        for(int x=Math.min(a.getX(),b.getX())>>4;x<=Math.max(a.getX(),b.getX())>>4;x++)
            for(int z=Math.min(a.getZ(),b.getZ())>>4;z<=Math.max(a.getZ(),b.getZ())>>4;z++){
                if(sl.getChunkSource().getChunkNow(x,z)==null)return false;
                CityRegistryMechanic.buildLoadedSlice(sl,cd,g.city(),x,z);
            }
        // Pave the throat before the forecourt, so late highway generation never plants a lamp in its entrance.
        cd.addCity(g.city());
        var h=g.highway();int laid=0;
        for(int j=0;j<=26;j++){
            int i=g.end()?h.segments()-1-j:j;
            if(!h.isDone(i)){
                if(laid>=6||!com.maniaccity.world.HighwayBuilder.loaded(sl,h,i))return false;
                com.maniaccity.world.HighwayBuilder.build(sl,h,i);h.markDone(i);laid++;
                com.maniaccity.data.HighwayData.get(sl.getServer()).setDirty();
            }
        }
        var face=Direction.getNearest(g.f().z,0,-g.f().x);
        // Cut to daylight and hold loose terrain outside the bay. Do this once for 0.14.0 halls too,
        // without dismantling their furniture, stored items or signs.
        for(int u=-3;u<=26;u++)for(int v=4;v<=30;v++){
            boolean wall=v==30||((u==-3||u==26)&&v>=20);
            if(!wall&&(u< -2||u>25||v<9&&(u<0||u>23)))continue;
            var p=g.block(u,0,v);int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ())-p.getY();
            if(wall){
                int height=Math.min(12,Math.max(2,top+1));
                for(int dy=-1;dy<height;dy++)if(sl.getBlockEntity(p.above(dy))==null)put(sl,p.above(dy),dy==height-1?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS);
            }else for(int dy=0;dy<Math.max(7,top);dy++){
                var at=p.above(dy);var st=sl.getBlockState(at);
                if(!st.isAir()&&sl.getBlockEntity(at)==null&&(!repair||roadDebris(st)||st.is(net.minecraft.tags.BlockTags.DIRT)||st.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                     ||st.is(net.minecraftforge.common.Tags.Blocks.ORES)||st.is(net.minecraft.tags.BlockTags.SAND)||st.is(Blocks.GRAVEL)||st.is(Blocks.SNOW_BLOCK)||st.canBeReplaced()
                    ||st.is(net.minecraft.tags.BlockTags.LOGS)&&!st.is(Blocks.STRIPPED_SPRUCE_LOG)||st.is(net.minecraft.tags.BlockTags.LEAVES)))put(sl,at,Blocks.AIR);
            }
        }
        // A later 0.14.0 road sometimes took the roof and chairs too. Refill only gaps in the old hall.
        java.util.function.BiConsumer<BlockPos,Block> fixture=(pos,block)->{if(!repair||sl.isEmptyBlock(pos))put(sl,pos,block);};
        // Pull-through bay, tactile edge, level platform, supported floor. The glazed hall faces the boarding doors.
        for(int u=-2;u<=25;u++)for(int v=4;v<=29;v++){
            if(v<9&&(u<0||u>23))continue;
            var p=g.block(u,0,v);
            var floor=sl.getBlockState(p.below());
            if(!repair||floor.isAir()||floor.is(net.minecraft.tags.BlockTags.DIRT)||roadDebris(floor))
                put(sl,p.below(),v<=15?Blocks.GRAY_CONCRETE:v==16?Blocks.YELLOW_CONCRETE:Blocks.SMOOTH_STONE);
            int depth=(u%5==0&&v%5==0)?36:4;
            for(int y=2;y<=depth&&sl.getBlockState(p.below(y)).getCollisionShape(sl,p.below(y)).isEmpty();y++)put(sl,p.below(y),Blocks.STONE_BRICKS);
        }
        for(int u=1;u<=22;u++)for(int v=16;v<=29;v++){
            if(u>=3&&u<=20&&v>=19)fixture.accept(g.block(u,4,v),Blocks.SMOOTH_QUARTZ);
            else fixture.accept(g.block(u,4,v),(u==1||u==22||v==16)?Blocks.CYAN_CONCRETE:Blocks.SMOOTH_STONE_SLAB);
            if(v==29||((u==1||u==22)&&v>=21))
                for(int y=0;y<4;y++)fixture.accept(g.block(u,y,v),u%6==1||y==0?Blocks.LIGHT_GRAY_CONCRETE:Blocks.LIGHT_BLUE_STAINED_GLASS);
        }
        for(int u:new int[]{1,11,22}){
            for(int y=0;y<4;y++)fixture.accept(g.block(u,y,u==11?19:17),Blocks.POLISHED_ANDESITE);
            fixture.accept(g.block(u,3,20),Blocks.SEA_LANTERN);
        }
        for(int u:new int[]{8,10,12,14})for(int v:new int[]{21,26}){
            var chair=ModFurniture.DINING_CHAIR_OAK.get().defaultBlockState();
            if(chair.hasProperty(BlockStateProperties.HORIZONTAL_FACING))chair=chair.setValue(BlockStateProperties.HORIZONTAL_FACING,face);
            if(!repair||sl.isEmptyBlock(g.block(u,0,v)))sl.setBlock(g.block(u,0,v),chair,Canvas.WRITE_FLAGS);
        }
        for(int u=3;u<=6;u++)fixture.accept(g.block(u,0,22),u==6?ModBlocks.TICKET_DESK.get():Blocks.STRIPPED_SPRUCE_LOG);
        for(int u=16;u<=20;u++){fixture.accept(g.block(u,0,23),u==18?ModBlocks.CANTEEN_COUNTER.get():Blocks.BRICKS);fixture.accept(g.block(u,2,25),u%2==0?Blocks.RED_CONCRETE:Blocks.WHITE_CONCRETE);}
        fixture.accept(g.block(19,0,27),Blocks.SMOKER);fixture.accept(g.block(17,0,27),Blocks.BARREL);
        fixture.accept(s.platform(),ModBlocks.BUS_STOP.get());
        if(!repair||sl.isEmptyBlock(g.block(4,1,22)))sign(sl,g.block(4,1,22),face,Component.translatable("transit.tickets"),Component.literal(Civic.cityName(g.city())));
        if(!repair||sl.isEmptyBlock(g.block(17,1,23)))sign(sl,g.block(17,1,23),face,Component.translatable("transit.cafe"));
        if(!repair||sl.isEmptyBlock(s.platform().above()))sign(sl,s.platform().above(),face,Component.translatable("transit.coach"),Component.literal(Civic.cityName(g.city())),Component.translatable("transit.platform"));
        pads.put(s.counter().asLong(),new Pad(Math.min(a.getX(),b.getX()),Math.min(a.getZ(),b.getZ()),Math.max(a.getX(),b.getX()),Math.max(a.getZ(),b.getZ()),s.counter().getY()));
        installed.add(s.counter().asLong());setDirty();return true;
    }
}
