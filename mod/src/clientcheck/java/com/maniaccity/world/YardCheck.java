package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.WallArtEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Draw two real city lots next to the client fixture's road and verify the space used by their occupants. */
public final class YardCheck {
    private static void check(boolean ok,String why) { if(!ok) throw new IllegalStateException(why); }

    public static void build(ServerLevel sl,int x,int y,int z,boolean first) {
        int lx=CityLayout.rawX(0), lz=CityLayout.rawZ(0);
        var corner=new BlockPos(x,y,z);
        var box=BoundingBox.fromCorners(corner.below(3),corner.offset(34,16,34));
        for(long seed=1;seed<1024;seed++) {
            var city=new CityInfo(sl.dimension().location().toString(),x-lx,z-lz,y,seed);
            var layout=CityLayout.of(city);
            if(layout.lot(0,0)!=CityLayout.LotKind.GHETTO) continue;
            var c=new Canvas(sl,box,city);
            int north=YardHousing.rowStyle(c,lx,lz,true), south=YardHousing.rowStyle(c,lx,lz,false);
            if(north!=(first ? YardHousing.COTTAGE : YardHousing.GALLERY) || south!=(first ? YardHousing.WALKUP : YardHousing.WORKSHOP)) continue;
            Districts.build(c); c.flush();
            int doors=0, occupants=0;
            for(var p:BlockPos.betweenClosed(corner,corner.offset(34,0,34))) {
                var state=sl.getBlockState(p);
                if(!(state.getBlock() instanceof DoorBlock)) continue;
                var face=state.getValue(DoorBlock.FACING);
                for(int gap:new int[]{-1,1,2}) checkWalkable(sl,p.relative(face,gap));
                doors++;
            }
            check(doors==3,"expected three ground-floor doors in yard at "+corner+", found "+doors);
            for(int gate:new int[]{1,33}) checkWalkable(sl,corner.offset(gate,0,18));
            for(var s:layout.spawns()) if(box.isInside(s.pos())) {
                checkWalkable(sl,s.pos()); occupants++;
                if(s.home()!=null && box.isInside(s.home())) checkWalkable(sl,s.home());
            }
            check(occupants>=4,"missing yard residents");
            for(int cx=x>>4;cx<=(x+34)>>4;cx++) for(int cz=z>>4;cz<=(z+34)>>4;cz++) CityPopulator.populateWallArtForChunk(sl,city,cx,cz);
            var art=sl.getEntitiesOfClass(WallArtEntity.class,AABB.of(box));
            check(art.size()==4,"missing graffiti in "+corner+": "+art.size());
            for(var a:art) for(int u=-2;u<=2;u++) for(int v=-1;v<=1;v++) {
                var p=BlockPos.containing(a.getX()+u,a.getY()+v,a.getZ()+(a.getFacing()==0 ? .5 : -.5));
                check(sl.getBlockState(p).isSolidRender(sl,p),"graffiti without a backing wall at "+p);
            }
            com.maniaccity.ManiacCity.LOGGER.info("YardCheck: seed {}, styles {}/{}, {} doors, {} residents, {} backed decals",seed,north,south,doors,occupants,art.size());
            return;
        }
        throw new IllegalStateException("fixture covering the requested styles not found");
    }

    private static void checkWalkable(ServerLevel sl,BlockPos p) {
        check(sl.getBlockState(p).getCollisionShape(sl,p).isEmpty() && sl.getBlockState(p.above()).getCollisionShape(sl,p.above()).isEmpty()
            && !sl.getBlockState(p.below()).getCollisionShape(sl,p.below()).isEmpty(),"obstructed entrance or resident at "+p);
    }
}
