package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.Gearbox;
import com.maniaccity.entity.CarEntity;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CarHud {
    private CarHud() {}
    private static final int WHITE=0xFFF2F6F6, LABEL=0xFFB2C0C2, TRACK=0xFF374249, AMBER=0xFFFFBA59, RED=0xFFFF7566;
    private static final int WIDTH=174, HEIGHT=50;
    private static boolean failed;

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerBelow(VanillaGuiOverlay.HOTBAR.id(), "car_cockpit", (gui,g,partial,w,h)->{
            Minecraft mc=Minecraft.getInstance();
            if (failed || mc.options.hideGui || mc.player==null || !(mc.player.getVehicle() instanceof CarEntity car)) return;
            boolean driver=car.getControllingPassenger()==mc.player;
            try {
                if (mc.options.getCameraType().isFirstPerson()) cockpit(g,mc.font,car,driver,w,h);
                else if (driver) gauges(g,mc,car,w-70,h-70,24);
            } catch (RuntimeException e) {
                failed=true;
                ManiacCity.LOGGER.error("[ManiacCity] cockpit HUD disabled after an error",e);
            }
        });
    }

    private static Component text(String key,Object... args) { return Component.translatable("dash.maniaccity."+key,args); }
    private static int argb(int rgb) { return 0xFF000000 | rgb; }

    private static void cockpit(GuiGraphics g,Font font,CarEntity car,boolean driver,int w,int h) {
        CarDef def=car.getModel();
        int accent=switch (def.hud) {
            case CarDef.HUD_CLASSIC,CarDef.HUD_TRUCK -> 0xFFF2C389;
            case CarDef.HUD_SPORT,CarDef.HUD_FIRE -> 0xFFFF9B79;
            case CarDef.HUD_POLICE -> 0xFF91CEFF;
            case CarDef.HUD_LUXURY -> 0xFFE7D8AE;
            default -> 0xFF8CDDC4;
        };
        // A shallow lip at the base of the windscreen; leave the horizon and both corners open.
        g.fillGradient(0,h-13,w,h,0x00101318,0xC5101318);
        g.fill(0,h-4,w,h,argb(def.dash));
        g.fill(0,h-5,w,h-4,argb(def.trim));
        boolean besideHotbar=w/2-122>=WIDTH+10;
        int x=7, y=Math.max(2,h-HEIGHT-(besideHotbar ? 8 : 56));
        boolean on=car.isEngineOn();
        double speed=driver ? car.dispKmh : Math.abs(car.getForwardSpeed())*Gearbox.KMH;
        double scale=def.speed*(1+.05*car.getEngineLevel());
        double rpm=on ? (driver ? car.dispRpm : Gearbox.rpm(car.getGear(),car.getForwardSpeed()/scale)) : 0;
        float fuel=Mth.clamp(car.getFuel()/Math.max(1F,car.getTank()),0F,1F);
        int fuelColor=fuel<=.12F ? RED : fuel<=.25F ? AMBER : accent;
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(x,y,0);
            // Inset glass, stepped bezel and a short piece of the car's own trim.
            g.fill(3,0,WIDTH-3,HEIGHT,0xFF202A2E);
            g.fill(0,3,WIDTH,HEIGHT-3,0xFF202A2E);
            g.fillGradient(2,3,WIDTH-2,HEIGHT-3,0xFF182227,0xFF0C1215);
            g.fill(5,1,49,2,accent);
            scaled(g,font,Integer.toString(Mth.clamp((int)Math.round(speed),0,999)),8,7,2,WHITE);
            g.drawString(font,text("kmh"),9,25,LABEL,false);

            g.fill(53,6,77,34,0xFF2B373D);
            String gear=Gearbox.label(car.getGear());
            scaled(g,font,gear,65-font.width(gear)*.75F,8,1.5F,car.getGear()<0 ? AMBER : WHITE);
            g.drawCenteredString(font,car.isAuto() ? "AT" : "MT",65,23,accent);

            int right=WIDTH-8;
            g.drawString(font,text("rpm"),85,5,LABEL,false);
            right(g,font,Integer.toString((int)Math.round(rpm/50)*50),right,5,rpm>=6500 ? RED : WHITE);
            int bars=Mth.clamp((int)Math.ceil(12*rpm/Gearbox.REDLINE),0,12);
            for (int i=0;i<12;i++) {
                int bx=85+7*i;
                g.fill(bx,15,bx+5,18,i>=bars ? TRACK : i<9 ? accent : i<11 ? AMBER : RED);
            }
            g.drawString(font,text("fuel"),85,21,LABEL,false);
            right(g,font,text("litres",Math.round(car.getFuel())).getString(),right,21,fuelColor);
            g.fill(85,31,right,34,TRACK);
            g.fill(85,31,85+Math.round((right-85)*fuel),34,fuelColor);

            g.fill(6,36,WIDTH-6,37,TRACK);
            int condition=Math.round(car.getCondition());
            Component status=text(!on ? "off" : condition<30 ? "service" : "running");
            int lamp=!on ? AMBER : condition<30 ? RED : accent;
            g.fill(8,41,11,44,lamp);
            g.drawString(font,status,15,39,LABEL,false);
            String detail=car.isTanker()
                ? text("cistern",Math.round(car.getCisternFuel()),Math.round(car.getCisternMax())).getString()
                : car.getRadio()!=0 ? Component.translatable("radio.maniaccity."+car.getRadio()).getString() : condition+"%";
            right(g,font,font.plainSubstrByWidth(detail,Math.max(0,right-22-font.width(status))),right,39,car.isTanker() ? AMBER : LABEL);
        } finally { pose.popPose(); }
    }

    private static void scaled(GuiGraphics g,Font f,String s,float x,float y,float scale,int color) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(f,s,0,0,color,false);
        g.pose().popPose();
    }
    private static void right(GuiGraphics g,Font f,String s,int x,int y,int color) {
        g.drawString(f,s,x-f.width(s),y,color,false);
    }

    /** The two analogue dials in the chase camera. */
    private static void gauges(GuiGraphics g,Minecraft mc,CarEntity car,int cx,int cy,int r) {
        int gap=(int)(r*1.25F);
        int dialMax=Math.max(120,(int)Math.ceil(car.getModel().topKmh()*1.2D/20)*20);
        dial(g,cx-gap,cy,r,car.dispKmh/dialMax,9,0x7CFC00);
        dial(g,cx+gap,cy,r,car.dispRpm/8000F,8,car.dispRpm>6500 ? 0xFF3030 : 0x55CCFF);
        g.drawCenteredString(mc.font,String.valueOf(Math.round(car.dispKmh)),cx-gap,cy+r/3,0xFFFFFF);
        g.drawCenteredString(mc.font,"km/h",cx-gap,cy+r/3+9,0x888888);
        boolean on=car.isEngineOn();
        g.drawCenteredString(mc.font,Gearbox.label(car.getGear()),cx,cy-6,on ? 0xFFD54F : 0x666666);
        g.drawCenteredString(mc.font,car.isAuto() ? "AUTO" : "MAN",cx,cy+4,car.isAuto() ? 0x7CFC00 : 0xFFA040);
        float fuel=car.getFuel()/car.getTank();
        int bw=r*2+gap, by=cy+r+5;
        boolean low=fuel<.12F && mc.level!=null && (mc.level.getGameTime()/8)%2==0;
        g.fill(cx-bw/2-1,by-1,cx+bw/2+1,by+5,argb(0x080808));
        g.fill(cx-bw/2,by,cx-bw/2+(int)(bw*Mth.clamp(fuel,0F,1F)),by+4,argb(low ? 0xFF3030 : fuel<.3F ? 0xFFA040 : 0x7CFC00));
        g.drawString(mc.font,"F",cx-bw/2-9,by-2,0xAAAAAA);
        g.drawCenteredString(mc.font,Math.round(car.getFuel())+" L",cx+bw/2+16,by-2,0xAAAAAA);
        if (car.getRadio()!=0) g.drawCenteredString(mc.font,"\u266A "+Component.translatable("radio.maniaccity."+car.getRadio()).getString(),cx,by+8,0xB39DDB);
        int cond=Math.round(car.getCondition());
        g.drawString(mc.font,cond+"%",cx+bw/2+4,by+8,cond<30 ? 0xFF5555 : cond<60 ? 0xFFA040 : 0x9E9E9E,false);
        if (car.isTanker()) {
            float cist=car.getCisternFuel()/Math.max(1F,car.getCisternMax());
            int cby=cy-r-10;
            g.fill(cx-bw/2-1,cby-1,cx+bw/2+1,cby+5,argb(0x080808));
            g.fill(cx-bw/2,cby,cx-bw/2+(int)(bw*Mth.clamp(cist,0F,1F)),cby+4,argb(0xFF9800));
            g.drawString(mc.font,"C",cx-bw/2-9,cby-2,0xFFB74D);
            g.drawCenteredString(mc.font,Math.round(car.getCisternFuel())+" L",cx+bw/2+16,cby-2,0xFFB74D);
        }
        g.drawCenteredString(mc.font,car.isCranking() ? "START…" : on ? "ENG" : "OFF",cx,cy+13,car.isCranking() ? 0xFFD54F : on ? 0x55FF55 : 0xFF5555);
    }

    private static void dial(GuiGraphics g,int cx,int cy,int r,float frac,int ticks,int color) {
        g.fill(cx-r,cy-r,cx+r,cy+r,argb(0x101214));
        g.fill(cx-r+1,cy-r+1,cx+r-1,cy+r-1,argb(0x181B1F));
        for (int i=0;i<=ticks;i++) {
            double a=Math.toRadians(135+270.0*i/ticks);
            int x=cx+(int)(Math.cos(a)*(r-4)), y=cy+(int)(Math.sin(a)*(r-4));
            g.fill(x-1,y-1,x+1,y+1,i>ticks*.88 ? argb(0xFF3030) : argb(0xBBBBBB));
        }
        g.pose().pushPose();
        g.pose().translate(cx,cy,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(135+270*Mth.clamp(frac,0F,1F)));
        g.fill(0,-1,r-6,1,argb(color));
        g.pose().popPose();
        g.fill(cx-2,cy-2,cx+2,cy+2,argb(0x444444));
    }
}
