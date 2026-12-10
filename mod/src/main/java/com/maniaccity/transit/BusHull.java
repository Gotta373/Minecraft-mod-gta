package com.maniaccity.transit;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.*;
import net.minecraftforge.entity.PartEntity;

/** Vanilla movement queries Forge multipart boxes on both sides. Leave the aisle and the open doorways hollow. */
final class BusHull extends PartEntity<BusEntity> {
    private boolean solid;
    BusHull(BusEntity bus){super(bus);}
    @Override public boolean canBeCollidedWith(){return solid&&getParent().isAlive();}
    @Override protected void defineSynchedData(){}
    @Override protected void readAdditionalSaveData(CompoundTag tag){}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}

    static BusHull[] create(BusEntity bus){
        var p=new BusHull[19];for(int i=0;i<p.length;i++)p[i]=new BusHull(bus);return p;
    }
    private static final double REAR_BEGIN=-.68,REAR_END=.36,FRONT_HALF=.48;
    static boolean inDoor(double u,double radius,double front){
        return u+radius>REAR_BEGIN&&u-radius<REAR_END||Math.abs(u-front)<FRONT_HALF+radius;
    }
    static void fit(BusEntity b,BusHull[] p){
        var model=b.fleet();double w=model.halfWidth,l=model.halfLength,d=model.frontDoor;
        // Local +u is forwards, +v is the pavement (model -X). Short spans approximate rotated walls in AABBs.
        double yaw=Math.toRadians(b.getYRot()),fx=-Math.sin(yaw),fz=Math.cos(yaw);
        int i=0;
        for(int k=0;k<6;k++)p[i++].box(b,fx,fz,-l+2*l*k/6,-l+2*l*(k+1)/6,-w,-w+.10,true);
        double[] cut={-l,(-l+REAR_BEGIN)/2,REAR_BEGIN,REAR_END,(REAR_END+d-FRONT_HALF)/2,d-FRONT_HALF,d+FRONT_HALF,l};
        for(int k=0;k+1<cut.length;k++)
            p[i++].box(b,fx,fz,cut[k],cut[k+1],w-.10,w,k!=2&&k!=5||!b.doorsOpen());
        for(int end:new int[]{-1,1})for(int k=0;k<3;k++)
            p[i++].box(b,fx,fz,end*l-.05,end*l+.05,-w+2*w*k/3,-w+2*w*(k+1)/3,true);
    }
    private void box(BusEntity b,double fx,double fz,double u0,double u1,double v0,double v1,boolean enabled){
        double u=(u0+u1)*.5,v=(v0+v1)*.5,x=b.getX()+fx*u-fz*v,z=b.getZ()+fz*u+fx*v;
        double hx=(Math.abs(fx)*(u1-u0)+Math.abs(fz)*(v1-v0))*.5,hz=(Math.abs(fz)*(u1-u0)+Math.abs(fx)*(v1-v0))*.5;
        solid=enabled;setPos(x,b.getY(),z);setBoundingBox(new AABB(x-hx,b.getY(),z-hz,x+hx,b.getY()+2.78,z+hz));
    }
}
