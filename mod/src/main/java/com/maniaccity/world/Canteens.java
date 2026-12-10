package com.maniaccity.world;

import com.maniaccity.data.*;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class Canteens {
    private Canteens() {}
    private static boolean north(CityLayout.House h) {
        return Math.floorMod(h.z()+h.d()/2-CityLayout.ROAD,CityLayout.PITCH) < CityLayout.LOT/2;
    }
    public static boolean selected(CityLayout.House h) {
        return h.style()==Homes.PANEL && (!north(h)
            || Math.floorMod(h.x()-CityLayout.ROAD,CityLayout.PITCH)<10);
    }
    public static int streetZ(CityLayout.House h) { return north(h) ? h.z() : h.z()+h.d()-1; }
    public static void furnish(Canvas c, CityLayout.House h) {
        int x=h.x(), z=h.z(), x2=x+h.w()-1, z2=z+h.d()-1, front=streetZ(h), back=north(h)?z2:z;
        Direction facing=north(h)?Direction.NORTH:Direction.SOUTH;
        c.fill(x+5,0,z+1,x2-1,2,z2-1,Canvas.air());
        c.fill(x+4,0,z+5,x+4,1,z+5,Blocks.WHITE_CONCRETE); // separate shop and stairwell
        c.fill(x+2,0,front,x+2,2,front,Blocks.LIGHT_GRAY_CONCRETE);
        c.door(x+2,0,back,facing.getOpposite(),Blocks.SPRUCE_DOOR,false);
        c.door(x+8,0,front,facing,Blocks.OAK_DOOR,false);
        int awning=front+facing.getStepZ();
        for (int i=6;i<=11;i++) c.set(x+i,3,awning,(i&1)==0?Blocks.RED_TERRACOTTA:Blocks.QUARTZ_BLOCK);
        c.set(x+2,2,back,Blocks.OCHRE_FROGLIGHT);
        c.set(x+8,2,front,Blocks.OCHRE_FROGLIGHT);
        for (int dz : new int[]{3,9}) {
            c.set(x+6,0,z+dz,Blocks.OAK_FENCE);
            c.set(x+6,1,z+dz,Blocks.SPRUCE_PRESSURE_PLATE);
            c.set(x+6,0,z+dz-1,Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
            c.set(x+6,0,z+dz+1,Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH));
        }
        c.fill(x+11,0,z+4,x+11,0,z+8,Blocks.SMOOTH_QUARTZ);
        c.set(x+11,0,z+6,ModBlocks.CANTEEN_COUNTER.get());
        c.set(x2-1,0,z+6,Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING,Direction.WEST));
        c.set(x+9,2,z+6,Blocks.OCHRE_FROGLIGHT);
    }

    /** Convert one nearby, fully loaded legacy ground floor. Keep owned homes and player-built interiors intact. */
    public static void visit(ServerLevel sl, CityInfo info, BlockPos visitor) {
        if (visitor.getX()<info.ox()-96 || visitor.getZ()<info.oz()-96
            || visitor.getX()>info.ox()+CityInfo.SIZE+96 || visitor.getZ()>info.oz()+CityInfo.SIZE+96) return;
        var data=GrowthData.get(sl.getServer()); var g=data.of(info);
        var layout=CityLayout.of(info);
        for (var h:layout.houses()) {
            if (!selected(h)) continue;
            BlockPos o=layout.abs(h.x(),0,h.z());
            if (Math.abs(visitor.getX()-o.getX())>96 || Math.abs(visitor.getZ()-o.getZ())>96 || g.canteensChecked.contains(o.asLong())) continue;
            if (upgrade(sl,info,h)) { g.canteensChecked.add(o.asLong()); data.setDirty(); return; }
        }
    }

    public static boolean upgrade(ServerLevel sl, CityInfo info, CityLayout.House h) {
        BlockPos o=CityLayout.of(info).abs(h.x(),0,h.z()), sign=o.offset(h.w()/2+2,0,-1);
        var clip=BoundingBox.fromCorners(o.offset(-1,0,-1),o.offset(h.w(),3,h.d()));
        if (!sl.hasChunksAt(clip.minX(),clip.minZ(),clip.maxX(),clip.maxZ())) return false;
        if (sl.getBlockState(o.offset(11,0,6)).is(ModBlocks.CANTEEN_COUNTER.get())) {
            rememberFlat(sl,info,o); return true;
        }
        if (PlayerData.get(sl.getServer()).properties.containsKey(PlayerData.propKey(info.dim(),sign))) return true;
        if (!sl.getBlockState(sign).is(ModBlocks.PROPERTY_SIGN.get()) || !sl.getBlockState(o.offset(1,0,1)).is(Blocks.STONE_BRICK_STAIRS)) return false;
        Canvas old=new Canvas(sl,clip,info), shop=new Canvas(sl,clip,info);
        old.recordMode=true; shop.recordMode=true;
        Extras.panelShell(old,h); furnish(shop,h);
        var changes=shop.recordedEdits();
        for (var e:changes) {
            var actual=sl.getBlockState(e.pos());
            if (actual==e.state()) continue;
            if (actual.getBlock()!=old.planned(e.pos()).getBlock()) return true;
            if (actual.hasBlockEntity() && sl.getBlockEntity(e.pos()) instanceof Container container && !container.isEmpty()) return true;
        }
        for (var e:changes) if (sl.getBlockState(e.pos())!=e.state()) sl.setBlock(e.pos(),e.state(),Canvas.WRITE_FLAGS);
        rememberFlat(sl,info,o);
        return true;
    }

    private static void rememberFlat(ServerLevel sl, CityInfo city, BlockPos o) {
        var gd=GrowthData.get(sl.getServer());
        if (gd.of(city).relocatedFlats.add(o.offset(6,0,6).asLong())) gd.setDirty();
    }

    /** Works even when the resident was in a different, unloaded chunk during conversion. */
    public static void relocateResident(ServerLevel sl, com.maniaccity.entity.CitizenEntity c) {
        BlockPos h=c.getHome();
        CityInfo city=c.homeCity();
        if (city==null || h==null || h.getY()!=city.gy()) return;
        var g=GrowthData.get(sl.getServer()).cities.get(GrowthData.key(city));
        if (g!=null && g.relocatedFlats.contains(h.asLong())) c.setHome(h.offset(-3,4,0));
    }
}
