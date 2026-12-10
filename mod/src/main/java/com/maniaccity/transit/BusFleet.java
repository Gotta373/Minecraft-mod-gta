package com.maniaccity.transit;

import com.google.gson.JsonParser;
import com.maniaccity.civic.*;
import com.maniaccity.data.CityInfo;
import com.maniaccity.world.CityProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;

public enum BusFleet {
    OLD("old_90s_rusty_bus",55,15,43), STANDARD("modern_city_bus",62,15.5,50), ELECTRIC("luxury_electric_bus",64,16,52);
    public static final float SCALE=1.28f;
    public final String model;
    public final double halfLength,halfWidth,frontDoor;
    /** Authored upholstery centres, in blocks, after the model's X/Z conversion. The driver has slot zero. */
    public final Vec3[] seats;
    BusFleet(String model,double length,double width,double front){
        this.model=model;halfLength=length*SCALE/16;halfWidth=width*SCALE/16;frontDoor=front*SCALE/16;
        try(var in=new InputStreamReader(BusFleet.class.getResourceAsStream("/data/maniaccity/transit/"+model+".json"),StandardCharsets.UTF_8)){
            var a=JsonParser.parseReader(in).getAsJsonArray();seats=new Vec3[a.size()];
            for(int i=0;i<seats.length;i++){var p=a.get(i).getAsJsonArray();seats[i]=new Vec3(p.get(0).getAsDouble(),p.get(1).getAsDouble(),p.get(2).getAsDouble()).scale(SCALE/16);}
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static BusFleet forCity(MinecraftServer s, CityInfo c){
        var cv=CivicData.get(s).city(Civic.key(c));int tier=CityProfile.of(c).tier;
        int roadClass=com.maniaccity.data.GrowthData.get(s).of(c).roadClass;
        if(cv.economy<32 || cv.roads<34 || roadClass==0)tier--;
        else if(cv.economy>=80 && cv.roads>=76 || roadClass==3&&cv.economy>=70)tier++;
        return values()[Math.max(0,Math.min(2,tier))];
    }
    public static int fare(CityInfo c){
        int tier=CityProfile.of(c).tier;
        return new int[]{1,4,8}[tier]+Math.floorMod(Long.hashCode(c.seed()^(c.seed()>>>23)) + 31*c.ox()+c.oz(),tier==1?4:3);
    }
}
