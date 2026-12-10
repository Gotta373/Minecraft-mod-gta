package com.maniaccity.check;

import com.maniaccity.ManiacCity;
import com.maniaccity.car.Cars;
import com.maniaccity.client.BbCarMesh;
import com.maniaccity.client.CarCollision;
import com.maniaccity.client.OriginScreen;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.mechanic.OriginService;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.world.YardCheck;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.Path;

/** Opt in with -PcockpitCheck runClient. Runs in a disposable flat world and captures the real framebuffer. */
@Mod.EventBusSubscriber(modid=ManiacCity.MODID,value=Dist.CLIENT)
public final class CockpitCheck {
    private static int step, ticks;
    private static volatile int id=-1;
    private static volatile String capture;
    private static java.util.concurrent.CompletableFuture<?> setup;
    private static int lastStep=-1;
    private static long deadline;
    private static void check(boolean ok,String message) { if (!ok) throw new IllegalStateException(message); }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void client(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if(setup!=null && setup.isDone()) { setup.join(); setup=null; }
        if(step==0 && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            step++;
            mc.options.pauseOnLostFocus=false;
            var rules=new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            var settings=new LevelSettings("Cockpit check",GameType.SURVIVAL,false,Difficulty.PEACEFUL,true,rules,WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("cockpit-"+System.currentTimeMillis(),settings,new WorldOptions(132L,false,false),
                reg->reg.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
            return;
        }
        if(mc.player==null || mc.level==null || mc.getSingleplayerServer()==null) return;
        // The first-join chooser pauses an integrated server before the player's first tick.
        if(mc.screen instanceof OriginScreen || mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        var server=mc.getSingleplayerServer(); var player=mc.player; var uuid=player.getUUID();
        if(step!=lastStep) {
            lastStep=step; deadline=System.nanoTime()+60_000_000_000L;
            ManiacCity.LOGGER.info("CockpitCheck: step {}",step);
        } else if(System.nanoTime()>deadline) throw new IllegalStateException("fixture stalled at step "+step+" (id="+id+", screen="+mc.screen+", ticks="+player.tickCount+")");
        if(player.tickCount<3 || capture!=null) return;
        if(step==1) {
            step++;
            setup=server.submit(()->{
                var sl=server.overworld(); var p=server.getPlayerList().getPlayer(uuid);
                ManiacCity.LOGGER.info("CockpitCheck: building live yards");
                OriginService.apply(p,2);
                int y=sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,10,10);
                YardCheck.build(sl,18,y,16,true);
                YardCheck.build(sl,-34,y,16,false);
                for(int x=4;x<=16;x++) for(int z=-8;z<=90;z++)
                    sl.setBlock(new BlockPos(x,y-1,z),(x==10 && (z&7)<4 ? Blocks.YELLOW_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState(),2);
                sl.setDayTime(6000);
                var car=ModEntities.CAR.get().create(sl); car.setModel(Cars.byId(Cars.SCRAP));
                car.moveTo(10.5,y,10.5,0,0); car.setPersistenceRequired(); sl.addFreshEntity(car);
                p.teleportTo(sl,13.7,y,15.4,147,8); id=car.getId();
            });
            return;
        }
        var car=(CarEntity)mc.level.getEntity(id);
        if (car==null && step<9) return;
        if(mc.screen!=null) mc.setScreen(null);
        if(++ticks<22) return;
        ticks=0;
        if(step==2) {
            var m=BbCarMesh.get(car.getModel().bbId); int quads=m.body.quads.size()+m.glass.quads.size();
            check(!m.glass.quads.isEmpty() && m.body.quads.stream().anyMatch(q->q.emit()!=0),"glass or lights missing");
            for(int i=0;i<4;i++) {
                var axle=m.wheelCenter[i]; var part=m.wheels[i]; quads+=part.quads.size();
                check(!part.quads.isEmpty() && (i<2 ? axle[2]>0 : axle[2]<0) && (i%2==0 ? axle[0]>0 : axle[0]<0),"wheel on wrong axle");
                double min=part.quads.stream().flatMapToDouble(q->java.util.stream.IntStream.range(0,4).mapToDouble(k->q.xyz()[3*k+1])).min().orElseThrow();
                check(Math.abs(min+axle[1])<.12,"wheel floats above the road: "+(min+axle[1]));
            }
            check(quads==196*6,"incomplete mesh: "+quads);
            var hull=car.getModel().mesh();
            player.setPos(car.getX(),car.getY(),car.getZ()+hull.centerZ()+hull.halfLength()-.12);
            CarCollision.onClientTick(e);
            check(player.getZ()-car.getZ()>hull.centerZ()+hull.halfLength(),"walked through bonnet");
            player.setPos(car.getX()+3.2,car.getY(),car.getZ()+4.9);
            mc.options.hideGui=true; mc.options.setCameraType(CameraType.FIRST_PERSON);
            capture="junker-exterior"; step++;
        } else if(step==3) {
            step++;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(uuid); var c=(CarEntity)p.serverLevel().getEntity(id);
                p.setYRot(0); p.setXRot(0); p.startRiding(c,true); c.setEngine(true); c.shiftTo(1);
            });
        } else if(step==4 && player.getVehicle()==car) {
            check(player.distanceToSqr(car)<2 && player.getX()>car.getX(),"driver seat offset");
            var eye=mc.gameRenderer.getMainCamera().getPosition();
            check(mc.options.getCameraType()==CameraType.FIRST_PERSON&&eye.distanceTo(player.getEyePosition())<.25
                &&eye.y>car.getY()+.7&&eye.y<car.getY()+car.getBbHeight()+.15,"camera outside driver's seat: "+eye);
            mc.gui.getChat().clearMessages(false); mc.options.hideGui=false;
            mc.options.guiScale().set(mc.getWindow().getWidth()>=1500 ? 2 : 1); mc.resizeDisplay();
            player.setYRot(0); player.setXRot(0); mc.options.keyUp.setDown(true);
            step++;
        } else if(step==5) {
            check(car.dispKmh>1 && car.dispRpm>0,"car not moving");
            capture="dash-wide"; step++;
        } else if(step==6) {
            mc.options.keyUp.setDown(false);
            mc.options.guiScale().set(0); mc.resizeDisplay();
            server.execute(()->{var c=(CarEntity)server.overworld().getEntity(id); c.addFuel(1-c.getFuel());});
            step++;
        } else if(step==7) {
            check(car.getFuel()<2,"tank not synchronized");
            capture="dash-compact"; step++;
        } else if(step==8) {
            step++;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(uuid); var sl=p.serverLevel();
                p.stopRiding(); p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(sl,9,sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,10,0)+48,-6,0,50);
            });
        } else if(step==9 && player.isSpectator()) {
            check(mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK,"previous camera not restored");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui=true;
            capture="yard-housing"; step++;
        } else if(step==10) {
            ManiacCity.LOGGER.info("CockpitCheck: PASS - four housing styles, model, collision, driver seat and two live GUI layouts");
            step++; mc.stop();
        }
    }

    @SubscribeEvent
    public static void capture(TickEvent.RenderTickEvent e) throws Exception {
        if(e.phase!=TickEvent.Phase.END || capture==null) return;
        var mc=Minecraft.getInstance();
        try (var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file=Path.of(capture+".png").toAbsolutePath(); image.writeToFile(file);
            ManiacCity.LOGGER.info("CockpitCheck: captured {}",file);
        }
        capture=null;
    }
}
