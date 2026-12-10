package com.maniaccity.world;

import com.maniaccity.data.HighwayData;
import com.maniaccity.data.HighwayData.Highway;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Spatial index of actual centreline intersections, rebuilt from the saved survey without loading terrain. */
public final class Roundabouts {
    private static final int STEP=8, ARM=26;
    private static final double RADIUS=12.5, OUTER=17, FOOTPRINT=27.5;
    private record Span(Highway road,int i){}
    private final Map<String,Map<Long,List<Span>>> index=new HashMap<>();
    public final List<Ring> all=new ArrayList<>();

    public void index(Highway h){
        var grid=index.computeIfAbsent(h.dim,k->new HashMap<>());
        for(int i=0;i<h.segments();i+=STEP){
            int j=Math.min(i+STEP,h.segments());
            int x0=h.xs[i],z0=h.zs[i],x1=x0,z1=z0;
            for(int q=i+1;q<=j;q++){x0=Math.min(x0,h.xs[q]);x1=Math.max(x1,h.xs[q]);z0=Math.min(z0,h.zs[q]);z1=Math.max(z1,h.zs[q]);}
            var span=new Span(h,i);
            for(int x=x0>>9;x<=x1>>9;x++)for(int z=z0>>9;z<=z1>>9;z++){
                var spans=grid.computeIfAbsent(ChunkPos.asLong(x,z),k->new ArrayList<>());
                for(var s:spans)if(s.road!=h)cross(h,i,j,s.road,s.i,Math.min(s.i+STEP,s.road.segments()));
                spans.add(span);
            }
        }
    }
    private void cross(Highway a,int i,int end,Highway b,int j,int last){
        if(i<40||j<40||end>a.segments()-40||last>b.segments()-40)return;
        if(near(a,i,46)!=null||near(b,j,46)!=null)return;
        double ax=a.xs[end]-a.xs[i],az=a.zs[end]-a.zs[i],bx=b.xs[last]-b.xs[j],bz=b.zs[last]-b.zs[j];
        if(Math.abs(ax*bz-az*bx)<.42*Math.hypot(ax,az)*Math.hypot(bx,bz))return;
        for(int u=i;u<end;u++)for(int v=j;v<last;v++){
            double dx=a.xs[u+1]-a.xs[u],dz=a.zs[u+1]-a.zs[u],ex=b.xs[v+1]-b.xs[v],ez=b.zs[v+1]-b.zs[v];
            double det=dx*ez-dz*ex;if(Math.abs(det)<1e-6)continue;
            double x=b.xs[v]-a.xs[u],z=b.zs[v]-a.zs[u];
            double t=(x*ez-z*ex)/det,s=(x*dz-z*dx)/det;
            if(t<0||t>1||s<0||s>1)continue;
            int ia=u+(int)Math.round(t),ib=v+(int)Math.round(s);
            if(Math.abs(a.ys[ia]-b.ys[ib])>2)continue;
            double cx=(a.xs[u]+t*dx)/16,cz=(a.zs[u]+t*dz)/16;
            for(var ring:all)if(ring.a.dim.equals(a.dim)&&Math.hypot(ring.x-cx,ring.z-cz)<2*FOOTPRINT+3)return;
            for(var road:List.of(a,b))for(var p:road.stops.values())if(Math.hypot(p.getX()-cx,p.getZ()-cz)<50)return;
            var r=new Ring(a,ia,b,ib,cx,cz);a.rings.put(ia,r);b.rings.put(ib,r);all.add(r);return;
        }
    }
    public static Ring near(Highway h,int i,int range){
        if(h.rings.isEmpty())return null;
        var e=h.rings.floorEntry(i);var n=h.rings.ceilingEntry(i);
        if(e==null||n!=null&&n.getKey()-i<i-e.getKey())e=n;
        return e!=null&&Math.abs(e.getKey()-i)<=range?e.getValue():null;
    }
    public static Vec3 lane(Highway h,int i,int dir){
        var r=near(h,i,ARM);return r==null?straight(h,i,dir):r.point(h,i,dir);
    }
    /** Faster coaches use the inside through lane. Merge back for the terminal throat or the shared circular lane. */
    public static Vec3 coachLane(Highway h,int i,int dir){
        var r=near(h,i,ARM+20);
        int clear=Math.min(i,h.segments()-i)-20;
        if(r!=null)clear=Math.min(clear,Math.abs(i-(r.a==h?r.ia:r.ib))-ARM);
        if(clear<=0)return lane(h,i,dir);
        var f=forward(h,i,dir);
        double t=Math.min(1,clear/20.),shift=Math.max(0,HighwayBuilder.trafficOffset(h,i)-1.85)*t*t*(3-2*t);
        return straight(h,i,dir).add(f.z*shift,0,-f.x*shift);
    }
    private static Vec3 forward(Highway h,int i,int dir){
        int a=Math.max(0,i-2),b=Math.min(h.segments(),i+2);
        return new Vec3(h.xs[b]-h.xs[a],0,h.zs[b]-h.zs[a]).normalize().scale(dir);
    }
    private static Vec3 straight(Highway h,int i,int dir){
        var f=forward(h,i,dir);double offset=HighwayBuilder.trafficOffset(h,i);
        int sum=0;for(int k=-3;k<=3;k++)sum+=h.ys[Mth.clamp(i+k,0,h.segments())];
        return new Vec3(h.xs[i]/16.-f.z*offset,sum/7.,h.zs[i]/16.+f.x*offset);
    }
    public static final class Ring {
        public final Highway a,b;public final int ia,ib,y;public final double x,z;
        private final Vec3[][] lanes=new Vec3[4][];
        private final int minX,minZ,maxX,maxZ;
        private long built;
        Ring(Highway a,int ia,Highway b,int ib,double x,double z){
            this.a=a;this.ia=ia;this.b=b;this.ib=ib;this.x=x;this.z=z;y=(a.ys[ia]+b.ys[ib]+1)/2;
            minX=Mth.floor(x-FOOTPRINT)>>4;maxX=Mth.floor(x+FOOTPRINT)>>4;
            minZ=Mth.floor(z-FOOTPRINT)>>4;maxZ=Mth.floor(z+FOOTPRINT)>>4;
            lanes[0]=trace(a,ia,1);lanes[1]=trace(a,ia,-1);lanes[2]=trace(b,ib,1);lanes[3]=trace(b,ib,-1);
        }
        private Vec3 on(double ang){return new Vec3(x+RADIUS*Math.cos(ang),y,z+RADIUS*Math.sin(ang));}
        private Vec3 tangent(double ang){return new Vec3(Math.sin(ang),0,-Math.cos(ang));}
        private static Vec3 bez(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double t){
            return a.lerp(b,t).lerp(b.lerp(c,t),t).lerp(b.lerp(c,t).lerp(c.lerp(d,t),t),t);
        }
        private Vec3[] trace(Highway h,int idx,int dir){
            var out=new Vec3[2*ARM+1];int start=idx-dir*ARM,end=idx+dir*ARM;
            var e=straight(h,start,dir);var f=straight(h,end,dir);
            double entry=Math.atan2(e.z-z,e.x-x)-.46,exit=Math.atan2(f.z-z,f.x-x)+.46;
            double arc=(entry-exit+2*Math.PI)%(2*Math.PI);
            var u=on(entry);var v=on(exit);
            for(int i=0;i<out.length;i++){
                Vec3 p=i<14?bez(e,e.add(forward(h,start,dir).scale(6)),u.subtract(tangent(entry).scale(4)),u,i/14.):
                    i<=38?on(entry-arc*(i-14)/24.):bez(v,v.add(tangent(exit).scale(4)),f.subtract(forward(h,end,dir).scale(6)),f,(i-38)/14.);
                double r=Math.hypot(p.x-x,p.z-z);
                double height=Mth.lerp(Mth.clamp((r-OUTER)/(ARM-OUTER),0,1),y,i<ARM?e.y:f.y);
                out[i]=new Vec3(p.x,height,p.z);
            }
            out[0]=e;out[2*ARM]=f;return out;
        }
        public Vec3 point(Highway h,int i,int dir){return lanes[(h==a?0:2)+(dir<0?1:0)][ARM+(i-(h==a?ia:ib))*dir];}
        public boolean owns(double px,double pz){return (px-x)*(px-x)+(pz-z)*(pz-z)<=FOOTPRINT*FOOTPRINT;}
        private String key(){return a.dim+"|"+Math.round(x*16)+"|"+Math.round(z*16);}
        private long bit(int cx,int cz){return 1L<<((cz-minZ)*(maxX-minX+1)+cx-minX);}
        public boolean ready(int cx,int cz){return cx<minX||cx>maxX||cz<minZ||cz>maxZ||(built&bit(cx,cz))!=0;}
        /** One full chunk at a time. Unloaded approach chunks remain pending across saves. */
        public boolean build(ServerLevel sl,int cx,int cz){
            if(ready(cx,cz))return true;
            if(sl.getChunkSource().getChunkNow(cx,cz)==null)return false;
            var mp=new BlockPos.MutableBlockPos();
            for(int xx=cx*16;xx<cx*16+16;xx++)for(int zz=cz*16;zz<cz*16+16;zz++){
                double px=xx+.5,pz=zz+.5,r=Math.hypot(px-x,pz-z);if(r>FOOTPRINT)continue;
                boolean island=r<8.3,kerb=r>=8.3&&r<9,road=r>=9&&r<=OUTER;
                double nearest=Double.MAX_VALUE;int deck=y;
                if(r>OUTER){
                    for(int k=0;k<2;k++){
                        Highway h=k==0?a:b;int idx=k==0?ia:ib;
                        for(int j=idx-32;j<=idx+32;j++){
                            double dx=px-h.xs[j]/16.,dz=pz-h.zs[j]/16.,d=dx*dx+dz*dz;
                            if(d<nearest){nearest=d;deck=h.ys[j];}
                        }
                    }
                    road=nearest<7.55*7.55;
                    if(!road)for(var lane:lanes)for(var p:lane)
                        if((px-p.x)*(px-p.x)+(pz-p.z)*(pz-p.z)<3.3*3.3){road=true;break;}
                    if(!road&&nearest>8.55*8.55&&r>OUTER+1)continue;
                    deck=(int)Math.round(Mth.lerp(Mth.clamp((r-OUTER)/(ARM-OUTER),0,1),y,deck));
                }
                boolean dash=r>12.2&&r<12.9&&((int)((Math.atan2(pz-z,px-x)+Math.PI)*8)&1)==0;
                Block surface=island?Blocks.GRASS_BLOCK:kerb?Blocks.LIGHT_GRAY_CONCRETE:!road?Blocks.SMOOTH_STONE:dash?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE;
                var floor=mp.set(xx,deck-1,zz);sl.setBlock(floor,surface.defaultBlockState(),Canvas.WRITE_FLAGS);
                int top=sl.getHeight(Heightmap.Types.WORLD_SURFACE,xx,zz)-1;
                // Bottom up: removing the current highest block first would rescan the heightmap at every layer.
                for(int yy=deck;yy<=top;yy++)if(!sl.isEmptyBlock(mp.set(xx,yy,zz)))sl.setBlock(mp,Blocks.AIR.defaultBlockState(),Canvas.WRITE_FLAGS);
                if(kerb)sl.setBlock(mp.set(xx,deck,zz),Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),Canvas.WRITE_FLAGS);
                if(island&&r<7&&Math.floorMod(xx*7+zz,13)==0)sl.setBlock(mp.set(xx,deck,zz),Blocks.DANDELION.defaultBlockState(),Canvas.WRITE_FLAGS);
                for(int yy=deck-2;yy>=Math.max(sl.getMinBuildHeight(),deck-9);yy--){
                    var st=sl.getBlockState(mp.set(xx,yy,zz));if(!st.isAir()&&st.getFluidState().isEmpty()&&!st.canBeReplaced())break;
                    sl.setBlock(mp,Blocks.STONE_BRICKS.defaultBlockState(),Canvas.WRITE_FLAGS);
                }
            }
            built|=bit(cx,cz);HighwayData.get(sl.getServer()).setDirty();return true;
        }
    }
    public void visit(MinecraftServer server){
        for(var p:server.getPlayerList().getPlayers())for(var r:all){
            if(!p.level().dimension().location().toString().equals(r.a.dim)||Math.hypot(p.getX()-r.x,p.getZ()-r.z)>145)continue;
            for(int cx=r.minX;cx<=r.maxX;cx++)for(int cz=r.minZ;cz<=r.maxZ;cz++)
                if(!r.ready(cx,cz)&&r.build(p.serverLevel(),cx,cz))return;
        }
    }
    public CompoundTag save(){var t=new CompoundTag();t.putInt("Cut",2);for(var r:all)if(r.built!=0)t.putLong(r.key(),r.built);return t;}
    public void restore(CompoundTag t){for(var r:all)r.built=t.getInt("Cut")>=2?t.getLong(r.key()):0;}
}
