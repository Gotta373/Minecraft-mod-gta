package com.maniaccity.transit;

import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData.Highway;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A metric, closed route. Distances and braking are independent of the density of road samples. */
public final class RunPath {
    public record Stop(Vec3 stand, Vec3 forward, BlockPos platform, BlockPos counter, Component name, CityInfo city) {}
    public record Node(Vec3 at, double dist, Highway road, int section, CityInfo city) {}
    public final List<Node> nodes=new ArrayList<>();
    public final List<Stop> stops=new ArrayList<>();
    public final List<Double> atStop=new ArrayList<>();
    public double length;
    public void point(Vec3 at,CityInfo c){point(at,null,-1,c);}
    public void point(Vec3 at,Highway h,int section,CityInfo c){
        if(!nodes.isEmpty()){
            double d=nodes.get(nodes.size()-1).at.distanceTo(at);
            if(d<.001)return;
            length+=d;
        }
        nodes.add(new Node(at,length,h,section,c));
    }
    public void stop(Stop s){
        point(s.stand,s.city);stops.add(s);atStop.add(length);
    }
    public double wrap(double d){return d-Math.floor(d/length)*length;}
    public double remaining(double d,int stop){return wrap(atStop.get(stop)-d);}
    /** A new junction may lengthen an existing service. Anchor a saved coach to its physical leg, not its old odometer. */
    double projectLeg(Vec3 pos,int target){
        double from=atStop.get(Math.floorMod(target-1,stops.size())),to=atStop.get(target),best=Double.MAX_VALUE,result=from;
        if(to<=from)to=length;
        for(int i=1;i<nodes.size();i++){
            var a=nodes.get(i-1);var b=nodes.get(i);if(a.dist<from||b.dist>to)continue;
            var d=b.at.subtract(a.at);double t=Math.max(0,Math.min(1,pos.subtract(a.at).dot(d)/d.lengthSqr()));
            double ds=pos.distanceToSqr(a.at.lerp(b.at,t));if(ds<best){best=ds;result=a.dist+(b.dist-a.dist)*t;}
        }return result;
    }
    public Node node(double d){
        d=wrap(d); int lo=1,hi=nodes.size()-1;
        while(lo<hi){int mid=(lo+hi)>>>1;if(nodes.get(mid).dist<d)lo=mid+1;else hi=mid;}
        return nodes.get(lo);
    }
    public Vec3 sample(double d){
        d=wrap(d);int lo=1,hi=nodes.size()-1;
        while(lo<hi){int mid=(lo+hi)>>>1;if(nodes.get(mid).dist<d)lo=mid+1;else hi=mid;}
        var a=nodes.get(lo-1);var b=nodes.get(lo);return a.at.lerp(b.at,(d-a.dist)/(b.dist-a.dist));
    }
    public static Vec3 right(Vec3 f){return new Vec3(-f.z,0,f.x);}
    public static Vec3 flat(Vec3 a){return new Vec3(a.x,0,a.z).normalize();}
}
