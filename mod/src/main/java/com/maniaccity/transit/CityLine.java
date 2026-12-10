package com.maniaccity.transit;

import com.maniaccity.data.CityInfo;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.maniaccity.transit.RunPath.*;
import static com.maniaccity.world.CityLayout.*;

/** Directed street graph from the same occupied lots that Streets actually paves (including old city silhouettes). */
public final class CityLine {
    final CityInfo city;
    final CityLayout layout;
    public final RunPath local=new RunPath();
    record Junction(int x,int z){ Junction plus(int dx,int dz){return new Junction(x+dx,z+dz);} }
    record Edge(Junction a,Junction b){}
    record Candidate(Edge edge,int col,int row,Vec3 stand){}
    static final int[][] DIR={{1,0},{0,1},{-1,0},{0,-1}};
    CityLine(CityInfo c){city=c;layout=CityLayout.of(c);circuit();}
    boolean street(Junction a,Junction b){
        int x=Math.min(a.x,b.x),z=Math.min(a.z,b.z);
        return a.x!=b.x ? layout.hasLot(x,z)||layout.hasLot(x,z-1) : layout.hasLot(x,z)||layout.hasLot(x-1,z);
    }
    Vec3 centre(Junction j){return new Vec3(city.ox()+3.5+PITCH*j.x,city.gy(),city.oz()+3.5+PITCH*j.z);}
    Vec3 direction(Edge e){return new Vec3(e.b.x-e.a.x,0,e.b.z-e.a.z);}
    Vec3 lane(Edge e){return right(direction(e)).scale(e.a.z==5&&e.b.z==5?4:1.68);}
    Junction nearest(Vec3 p){
        return new Junction((int)Math.round((p.x-city.ox()-3.5)/PITCH),(int)Math.round((p.z-city.oz()-3.5)/PITCH));
    }
    /** State includes the approach edge: no hairpin through a bus shelter when successive stops share a street. */
    List<Edge> connect(Junction from,Junction prior,Junction to,Junction after){
        var first=new Edge(prior,from);var q=new ArrayDeque<Edge>();var prev=new HashMap<Edge,Edge>();
        q.add(first);prev.put(first,null);
        while(!q.isEmpty()){
            var e=q.remove();
            if(e.b.equals(to)&&!e.a.equals(after)){
                List<Edge> route=new ArrayList<>();
                while(prev.get(e)!=null){route.add(e);e=prev.get(e);}Collections.reverse(route);return route;
            }
            for(var d:DIR){var n=e.b.plus(d[0],d[1]);var next=new Edge(e.b,n);
                if(n.equals(e.a)||!street(e.b,n)||prev.containsKey(next))continue;
                prev.put(next,e);q.add(next);
            }
        }
        throw new IllegalStateException("Disconnected paved streets in "+city+": "+from+" -> "+to);
    }
    void begin(RunPath out,Edge e){
        Vec3 f=direction(e),to=centre(e.a).add(lane(e)).add(f.scale(6));
        int n=out.nodes.size();
        if(n>=2){
            Vec3 a=out.nodes.get(n-1).at(),in=flat(a.subtract(out.nodes.get(n-2).at()));
            if(Math.abs(in.dot(f))<.01 && to.distanceToSqr(a)<18*18){
                Vec3 corner=a.add(in.scale(to.subtract(a).dot(in)));
                for(double t:new double[]{.25,.5,.75})out.point(a.lerp(corner,t).lerp(corner.lerp(to,t),t),city);
            }
        }
        out.point(to,city);
    }
    void end(RunPath out,Edge e){out.point(centre(e.b).add(lane(e)).subtract(direction(e).scale(6)),city);}
    void links(RunPath out,Junction from,Junction prior,Junction to,Junction after){
        for(var e:connect(from,prior,to,after)){begin(out,e);end(out,e);}
    }
    private void circuit(){
        List<Vec3> uncovered=new ArrayList<>();List<Candidate> choices=new ArrayList<>(),selected=new ArrayList<>();
        for(int r=0;r<GRID;r++)for(int c=0;c<GRID;c++)if(layout.hasLot(c,r)){
            uncovered.add(centre(new Junction(c,r)).add(24,0,24));
            for(boolean east:new boolean[]{true,false}){
                int z=east?r:r+1;var e=new Edge(new Junction(east?c:c+1,z),new Junction(east?c+1:c,z));
                // Alongside a clear stretch of pavement, away from street furniture and boulevard shelters.
                var stand=new Vec3(city.ox()+c*PITCH+35.5,city.gy(),city.oz()+z*PITCH+3.5).add(lane(e));
                choices.add(new Candidate(e,c,r,stand));
            }
        }
        while(!uncovered.isEmpty()){
            Candidate best=null;int max=-1;
            for(var c:choices){
                int n=0;for(var p:uncovered)if(p.distanceToSqr(c.stand)<82*82)n++;
                if(n>max || n==max&&best!=null&&c.edge.a.z==5&&best.edge.a.z!=5){best=c;max=n;}
            }
            if(best==null||max==0)throw new IllegalStateException("Unserved city district");
            selected.add(best);choices.remove(best);Vec3 p=best.stand;uncovered.removeIf(v->v.distanceToSqr(p)<82*82);
        }
        selected.sort(Comparator.<Candidate>comparingInt(c->c.row/2).thenComparingInt(c->((c.row/2&1)==0?1:-1)*c.col).thenComparingInt(Candidate::row));
        for(int i=0;i<selected.size();i++){
            var c=selected.get(i);var e=c.edge;var next=selected.get((i+1)%selected.size());var f=direction(e);
            var curb=BlockPos.containing(c.stand.add(right(f).scale(e.a.z==5?2.15:2.45)).add(f.scale(2)));
            var district=Component.translatable("transit.zone."+zone(layout.lot(c.col,c.row)));
            local.stop(new Stop(c.stand,f,curb,curb,Component.translatable("transit.stop",i+1,district),city));
            end(local,e);links(local,e.b,e.a,next.edge.a,next.edge.b);begin(local,next.edge);
            local.point(next.stand,city);
        }
    }
    private static String zone(LotKind k){return switch(k){
        case HOSPITAL->"hospital";case SCHOOL,NURSERY->"school";case POLICE,COURT,PRISON,FIRE->"civic";
        case SHOPS,DOWNTOWN,PLAZA->"centre";case MALL->"mall";case INDUSTRY,FARM->"work";case PARK,GREEN,SPORT->"park";default->"homes";};}
}
