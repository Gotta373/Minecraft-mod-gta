package com.maniaccity.transit;

import com.maniaccity.civic.Civic;
import com.maniaccity.data.*;
import com.maniaccity.data.HighwayData.Highway;
import com.maniaccity.world.HighwayBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.maniaccity.transit.RunPath.*;

/** Only physical city endpoints participate; village bypasses never become fictitious cities. */
public final class TransitNetwork {
    public record Gate(CityInfo city,Vec3 edge,Vec3 f,Highway highway,boolean end){
        Vec3 at(int along,double side){
            int i=Math.max(0,Math.min(highway.segments(),along));int y=highway.ys[end?highway.segments()-i:i];
            double blend=Math.min(1,Math.max(0,(13-side)/6));
            return edge.add(f.scale(along)).add(right(f).scale(side)).add(0,(y-edge.y)*blend,0);
        }
        BlockPos block(int u,int h,int v){return BlockPos.containing(at(u,v)).above(h);}
        public Stop stop(){return new Stop(at(11,14),f,block(13,0,17),block(6,0,22),
            Component.translatable("transit.terminal",Civic.cityName(city)),city);}
    }
    public record Leg(Highway road,Gate a,Gate b,boolean reverse){
        Leg back(){return new Leg(road,b,a,!reverse);}
    }
    public record Offer(CityInfo to,List<Leg> legs,int price){}
    static final Map<ServerLevel,TransitNetwork> LEVELS=new IdentityHashMap<>();
    public static TransitNetwork get(ServerLevel sl){var n=LEVELS.computeIfAbsent(sl,k->new TransitNetwork());n.refresh(sl);return n;}
    final Map<CityInfo,CityLine> lines=new HashMap<>();
    public CityLine line(CityInfo c){return lines.computeIfAbsent(c,CityLine::new);}
    final Map<BlockPos,Gate> gates=new LinkedHashMap<>();
    final Map<CityInfo,List<Leg>> edges=new HashMap<>();
    final Map<String,Leg> byRoad=new HashMap<>();
    private int roads=-1,cities=-1;
    private long checked=-100;
    private Gate gate(CityInfo c,Highway h,boolean end){
        int j=end?h.segments():0,k=end?j-6:6;
        Vec3 edge=new Vec3(h.xs[j]/16.,c.gy(),h.zs[j]/16.);
        double dx=h.xs[k]-h.xs[j],dz=h.zs[k]-h.zs[j];
        Vec3 f=Math.abs(dx)>=Math.abs(dz)?new Vec3(Math.signum(dx),0,0):new Vec3(0,0,Math.signum(dz));
        if(f.lengthSqr()==0)return null;
        var g=new Gate(c,edge,f,h,end);
        return gates.computeIfAbsent(g.stop().counter(),ignored->g);
    }
    void refresh(ServerLevel sl){
        long now=sl.getGameTime();var cd=CityData.get(sl.getServer());var hd=HighwayData.get(sl.getServer());
        if(roads==hd.roads.size()&&cities==cd.cities.size()&&now-checked<200)return;
        checked=now;roads=hd.roads.size();cities=cd.cities.size();
        edges.clear();byRoad.clear();gates.clear();String dim=sl.dimension().location().toString();
        Map<Long,CityInfo> known=new HashMap<>();
        for(var c:cd.cities)if(dim.equals(c.dim()))known.put(key(c.ox(),c.oz()),c);
        for(var h:hd.roads)if(dim.equals(h.dim)){
            if(h.cityA!=null)known.put(key(h.ax,h.az),h.cityA);
            if(h.cityB!=null)known.put(key(h.bx,h.bz),h.cityB);
            if(h.destination!=null)known.put(key(h.ax,h.az),h.destination);
        }
        for(var h:hd.roads)if(dim.equals(h.dim)&&h.segments()>48){
            var a=known.get(key(h.ax,h.az));var b=known.get(key(h.bx,h.bz));
            var ga=a==null?null:gate(a,h,false);var gb=b==null?null:gate(b,h,true);
            if(ga!=null&&gb!=null&&!a.same(b)){
                var l=new Leg(h,ga,gb,false);edges.computeIfAbsent(a,k->new ArrayList<>()).add(l);
                edges.computeIfAbsent(b,k->new ArrayList<>()).add(l.back());byRoad.put(h.key(),l);
            }
        }
    }
    static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    public Gate counter(BlockPos p){return gates.get(p);}
    public List<Offer> departures(Gate g){
        record Here(CityInfo c,int d){}
        var q=new PriorityQueue<Here>(Comparator.comparingInt(Here::d));
        var dist=new HashMap<CityInfo,Integer>();var via=new HashMap<CityInfo,Leg>();
        dist.put(g.city,0);q.add(new Here(g.city,0));
        while(!q.isEmpty()){
            var u=q.remove();if(u.d!=dist.get(u.c))continue;
            for(var e:edges.getOrDefault(u.c,List.of())){
                var v=e.b.city;int d=u.d+e.road.segments();
                if(d>=dist.getOrDefault(v,Integer.MAX_VALUE))continue;
                dist.put(v,d);via.put(v,e);q.add(new Here(v,d));
            }
        }
        List<Offer> out=new ArrayList<>();for(var v:via.keySet()){
            List<Leg> path=new ArrayList<>();var c=v;
            while(!c.equals(g.city)){var e=via.get(c);path.add(e);c=e.a.city;}
            Collections.reverse(path);out.add(new Offer(v,List.copyOf(path),BusFleet.fare(g.city)+Math.max(1,(dist.get(v)+499)/500)));
        }
        out.sort(Comparator.comparingInt((Offer o)->dist.get(o.to)).thenComparing(o->Civic.key(o.to)));return out;
    }
    private static Vec3 carriage(Leg l,int i){
        Highway h=l.road;int j=l.reverse?h.segments()-i:i;
        return com.maniaccity.world.Roundabouts.coachLane(h,j,l.reverse?-1:1);
    }
    private void across(RunPath p,Gate a,Gate b){
        var line=line(a.city);var entry=line.nearest(a.edge);var exit=line.nearest(b.edge);
        var prev=entry.plus((int)a.f.x,(int)a.f.z);var after=exit.plus((int)b.f.x,(int)b.f.z);
        p.point(a.at(0,-1.7),a.city);
        line.links(p,entry,prev,exit,after);
        p.point(b.at(0,1.7),b.city);
    }
    private void travel(RunPath p,Gate start,List<Leg> legs,Gate dest){
        Gate g=start;boolean atStand=true;
        for(int k=0;k<legs.size();k++){
            var e=legs.get(k);
            if(!g.equals(e.a)){
                if(atStand){
                    p.point(g.at(17,14),g.city);p.point(g.at(20,10),g.city);
                    p.point(g.at(16,6),g.city);p.point(g.at(6,-1.7),g.city);
                }
                across(p,g,e.a);
            }else if(atStand)p.point(g.at(18,13),g.city);
            int first=atStand&&g.equals(e.a)?24:1;
            // Sample every road section for paving and smooth elevation, on the actual side for this direction.
            for(int i=first;i<=e.road.segments()-2;i++){
                int j=e.reverse?e.road.segments()-i:i;
                p.point(carriage(e,i),e.road,Math.min(j,e.road.segments()-1),null);
            }
            g=e.b;atStand=false;
            if(k+1<legs.size()&&g.equals(legs.get(k+1).a)){
                // Shared terminal for two outgoing highways: turn on the paved forecourt rather than retrace a lane.
                p.point(g.at(2,3),g.city);p.point(g.at(5,7),g.city);p.point(g.at(8,5),g.city);
            }
        }
        if(!g.equals(dest))across(p,g,dest);
        p.point(dest.at(1,4),dest.city);p.point(dest.at(3,11),dest.city);p.point(dest.at(6,14),dest.city);
        p.point(dest.stop().stand(),dest.city);
    }
    public RunPath express(Gate origin,List<Leg> legs){
        Gate dest=legs.get(legs.size()-1).b;var path=new RunPath();path.stop(origin.stop());
        travel(path,origin,legs,dest);path.stop(dest.stop());
        var back=new ArrayList<Leg>();for(int i=legs.size()-1;i>=0;i--)back.add(legs.get(i).back());
        travel(path,dest,back,origin);return path;
    }
}
