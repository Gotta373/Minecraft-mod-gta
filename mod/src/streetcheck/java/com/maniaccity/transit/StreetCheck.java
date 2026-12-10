package com.maniaccity.transit;

import com.maniaccity.ManiacCity;
import com.maniaccity.civic.Civic;
import com.maniaccity.client.OriginScreen;
import com.maniaccity.client.AtmScreen;
import com.maniaccity.item.BanknoteItem;
import com.maniaccity.market.MarketTrader;
import com.maniaccity.data.PlayerData;
import com.maniaccity.data.GrowthData;
import com.maniaccity.registry.ModItems;
import com.maniaccity.world.MarketHall;
import com.maniaccity.data.CityData;
import com.maniaccity.data.HighwayData;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.world.Roundabouts;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Regression run on a throwaway copy of the 0.14.0 survival playtest, using the real local player's movement. */
@Mod.EventBusSubscriber(modid=ManiacCity.MODID,value=Dist.CLIENT)
public final class StreetCheck {
    static final BlockPos DESK=new BlockPos(-1174,71,-6854), DIRT=new BlockPos(-1175,72,-6842), POST=new BlockPos(-1118,71,-6956);
    static final Vec3 BEFORE=new Vec3(-1110.5,71,-6957.82);
    static volatile int stage,busId;
    static volatile String error,capture;
    static volatile Vec3 walk,look;
    static volatile boolean started,sawHead,sawPlatform;
    static volatile int clearHallTicks,clearRingTicks;
    static List<BlockPos> ringViews;
    static boolean readingPlatform,photographedPlatform;
    static long startup;
    static int age,still;
    static double sideGap,stopGap,advance;
    static float health;
    static String firstTime,secondTime;
    static String report;
    static volatile BlockPos market,atm,pondView;
    static volatile int clearPondTicks;
    static boolean photographedPond;
    static volatile boolean stallsVisible;
    static AtmScreen firstScreen;
    static boolean selected,submitted,challenged;
    static long initialBalance;
    static Roundabouts.Ring ring;
    static TransitNetwork.Gate gate;
    static RunPath.Stop s;
    static BusEntity bus;
    static Vec3 f,r,halt;
    static void need(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
    static void next(int n,String msg){age=0;ManiacCity.LOGGER.info("StreetCheck {}: {}",n,msg);stage=n;}
    static void stand(ServerPlayer p,Vec3 at){walk=null;p.teleportTo(p.serverLevel(),at.x,at.y+.015,at.z,p.getYRot(),0);}
    static boolean near(ServerPlayer p,Vec3 at){return p.position().subtract(at).horizontalDistanceSqr()<.35*.35;}
    static String sign(ServerLevel sl,int index){
        var e=sl.getBlockEntity(gate.stop().platform().above());
        return e instanceof SignBlockEntity b?b.getFrontText().getMessage(index,false).getString():"";
    }
    static long bank(ServerPlayer p){
        var a=PlayerData.get(p.server).profile(p.getUUID());return a.money*100+a.cents;
    }
    static Button button(AtmScreen gui,String text,int index){
        return gui.children().stream().filter(c->c instanceof Button b&&b.getMessage().getString().equals(text))
            .map(c->(Button)c).skip(index).findFirst().orElseThrow();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void server(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!started||error!=null||stage>=23)return;
        var players=e.getServer().getPlayerList().getPlayers();if(players.isEmpty())return;
        var p=players.get(0);var sl=p.serverLevel();
        try{
            need(++age<2200,"stalled at "+stage+" player "+p.position()+" bus "+(bus==null?"-":bus.position()+", wait "+bus.wait));
            switch(stage){
                case 1 -> {
                    gate=TransitNetwork.get(sl).counter(DESK);need(gate!=null&&Civic.cityName(gate.city()).equals("Greyford"),"wrong old world");
                    p.setGameMode(GameType.SURVIVAL);sl.setDayTime(5500);
                    stand(p,gate.at(6,20));look=gate.at(17,23).add(0,1.4,0);next(2,"at the saved Greyford ticket office");
                }
                case 2 -> {
                    if(!TransitStops.get(sl).finished(DESK))break;
                    need(sl.isEmptyBlock(DIRT)&&sl.isEmptyBlock(DIRT.above())&&sl.getBlockState(DIRT.below()).is(ModBlocks.CANTEEN_COUNTER.get()),"soil still over the old counter");
                    need(sl.getBlockState(DESK).is(ModBlocks.TICKET_DESK.get())&&!sl.isEmptyBlock(gate.block(10,0,26))
                        &&!sl.isEmptyBlock(gate.block(11,4,26))&&!sl.isEmptyBlock(gate.block(10,1,30)),"hall, chair, roof or retaining wall missing");
                    if(clearHallTicks<35)break;
                    for(int u=0;u<=23;u++)for(int v=4;v<=29;v++){
                        var foot=gate.block(u,0,v);
                        int top=sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,foot.getX(),foot.getZ());
                        need(top<=foot.getY()+5,"floating terrain above the terminal: "+foot+" top "+top);
                    }
                    capture="greyford-hall";next(3,"old hall clear; walk from the ticket office to the boarding doors");
                }
                case 3 -> {if(capture==null){walk=gate.at(6,18);if(near(p,walk)){walk=gate.at(15,18);next(4,"walking along the platform");}}}
                case 4 -> {if(near(p,walk)){walk=gate.at(15,16);next(5,"approaching the doors");}}
                case 5 -> {
                    if(!near(p,gate.at(15,16)))break;walk=null;
                    var n=TransitNetwork.get(sl);var offer=n.departures(gate).stream().filter(o->Civic.cityName(o.to()).equals("Ashmouth")).findFirst().orElseThrow();
                    bus=TransitService.request(sl,gate,offer);if(bus==null||bus.wait<80)break;
                    need(bus.headsign().getString().contains("Ashmouth")&&sign(sl,1).equals("Ashmouth"),"bus and platform disagree: "+bus.headsign()+" vs "+sign(sl,1));
                    firstTime=sign(sl,2);busId=bus.getId();stand(p,gate.stop().stand().add(gate.f().scale(10)).add(RunPath.right(gate.f()).scale(2.5)));
                    look=gate.stop().stand().add(gate.f().scale(bus.fleet().halfLength)).add(0,2.25,0);next(6,"reading the windshield and the countdown");
                }
                case 6 -> {
                    secondTime=sign(sl,2);
                    if(age<25||!sawHead||firstTime.equals(secondTime)||secondTime.isEmpty())break;
                    need(sign(sl,1).equals("Ashmouth"),"wrong departing service");capture="greyford-windshield";next(7,"Ashmouth; "+firstTime+" → "+secondTime);
                }
                case 7 -> {
                    if(capture!=null)break;
                    if(!readingPlatform){
                        var at=Vec3.atBottomCenterOf(gate.stop().platform());stand(p,at.add(RunPath.right(gate.f()).scale(3.2)).add(gate.f().scale(.6)));
                        look=at.add(0,1.65,0);readingPlatform=true;age=0;break;
                    }
                    if(!photographedPlatform){
                        if(age<10||!sawPlatform)break;
                        capture="greyford-platform";photographedPlatform=true;break;
                    }
                    var lines=TransitNetwork.get(sl);s=CityData.get(e.getServer()).cities.stream().filter(c->c.same(gate.city()))
                        .flatMap(c->lines.line(c).local.stops.stream()).filter(stop->stop.platform().equals(POST)).findFirst().orElseThrow();
                    f=s.forward();r=RunPath.right(f);stand(p,s.stand().add(r.scale(4.2)));look=s.stand().add(0,1.4,0);
                    next(8,"waiting for public service at the original stop №12");
                }
                case 8 -> {
                    var open=sl.getEntitiesOfClass(BusEntity.class,new AABB(POST).inflate(12),b->!b.coach()&&b.doorsOpen()&&b.wait>=130&&b.path()!=null
                        &&b.path().stops.get(b.stopIndex()).platform().equals(POST));
                    if(open.isEmpty())break;bus=open.get(0);busId=bus.getId();
                    var side=s.stand().subtract(f.scale(2.25));stand(p,side.add(r.scale(bus.fleet().halfWidth+1.6)));walk=side;next(9,"walking into the solid side");
                }
                case 9 -> {
                    if(age<35)break;
                    sideGap=p.position().subtract(s.stand()).dot(r)-bus.fleet().halfWidth;
                    need(sideGap>.27&&sideGap<.39,"solid side did not stop a moving player: gap "+sideGap+" pos "+p.position());
                    var door=s.stand().add(f.scale(bus.fleet().frontDoor));stand(p,door.add(r.scale(bus.fleet().halfWidth+1.6)));
                    walk=door;next(10,"side held at "+sideGap+" m; walking through the open front door");
                }
                case 10 -> {
                    if(!near(p,walk))break;need(!p.isPassenger()&&bus.doorsOpen(),"boarded instead of walking");walk=null;look=s.stand().add(0,1.3,0);
                    next(11,"inside on foot; doors must stay open");
                }
                case 11 -> {
                    need(bus.doorsOpen(),"doors closed on pedestrian");if(bus.wait!=21||++still<22)break;
                    need(BEFORE.subtract(s.stand()).dot(f)>8,"incorrect reproduction direction");
                    stand(p,BEFORE);look=bus.position().add(0,1.5,0);health=p.getHealth();still=0;next(12,"standing on the 0.14.0 impact mark");
                }
                case 12 -> {
                    double moved=bus.position().subtract(s.stand()).dot(f);
                    if(moved<.5||bus.kmh()>.001){still=0;break;}
                    if(++still<22)break;halt=bus.position();stopGap=BEFORE.subtract(halt).dot(f)-bus.fleet().halfLength-.3;
                    need(p.position().subtract(BEFORE).horizontalDistance()<.12&&p.getHealth()==health&&stopGap>=0&&stopGap<1.6,
                        "hit or missed pedestrian: gap "+stopGap+" at "+p.position());
                    capture="stop-12";next(13,"bus stationary; bumper clearance "+stopGap+" m");
                }
                case 13 -> {if(capture==null){walk=BEFORE.add(r.scale(4));next(14,"stepping out of the lane");}}
                case 14 -> {
                    if(!near(p,BEFORE.add(r.scale(4))))break;walk=null;look=bus.position().add(0,1.5,0);next(15,"lane clear; watching the same vehicle restart");
                }
                case 15 -> {
                    advance=bus.position().subtract(halt).dot(f);if(advance<12)break;need(p.getHealth()==health,"pedestrian hurt");
                    report=String.format(Locale.ROOT,"PASS: 0.14.0 Greyford survival save; soil and asphalt cleared over the original canteen, chair/roof/retaining wall present; walked from old ticket desk to bus door. Windshield + platform: Ashmouth, countdown %s → %s. Stop №12: solid side held player centre %.2f m outside, entered front door on foot, doors held for pedestrian. Same road mark %s: bus stopped %.2f m before player, stood for 22 ticks, moved %.2f m after clearing, health %.1f.",firstTime,secondTime,sideGap,BEFORE,stopGap,advance,health);
                    ring=HighwayData.get(e.getServer()).roundabouts.all.stream().filter(j->j.a.dim.equals(gate.city().dim()))
                        .min(Comparator.comparingDouble(j->Math.hypot(j.x-DESK.getX(),j.z-DESK.getZ()))).orElseThrow();
                    look=new Vec3(ring.x,ring.y,ring.z);
                    ringViews=new ArrayList<>();ringViews.add(BlockPos.containing(look).below());
                    for(var h:List.of(ring.a,ring.b))for(int dir:new int[]{-1,1})for(int arm:new int[]{40,58}){
                        int i=net.minecraft.util.Mth.clamp((h==ring.a?ring.ia:ring.ib)+dir*arm,0,h.segments()-1);
                        var lane=Roundabouts.lane(h,i,dir);ringViews.add(BlockPos.containing(lane.x,h.ys[i]-1,lane.z));
                    }
                    p.setGameMode(GameType.SPECTATOR);stand(p,look.add(0,53,1));
                    next(16,"surveyed through crossing: "+look);
                }
                case 16 -> {
                    if(clearRingTicks<35)break;
                    var centre=BlockPos.containing(look);
                    if(!sl.getBlockState(centre.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK))break;
                    for(int x=(centre.getX()-28)>>4;x<=(centre.getX()+28)>>4;x++)for(int z=(centre.getZ()-28)>>4;z<=(centre.getZ()+28)>>4;z++)
                        if(!ring.ready(x,z))return;
                    int columns=0;
                    for(int x=centre.getX()-17;x<=centre.getX()+17;x++)for(int z=centre.getZ()-17;z<=centre.getZ()+17;z++){
                        if(Math.hypot(x+.5-ring.x,z+.5-ring.z)>17)continue;
                        int top=sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x,z);
                        need(top<=ring.y+1,"terrain above roundabout at "+x+","+z+": "+top+" (deck "+ring.y+")");columns++;
                    }
                    report+=" Nearest four-arm crossing in this save: "+centre.toShortString()+"; "+columns+" sky-clear island and road columns, asphalt on all four approaches.";
                    capture="roundabout";next(17,"four approaches built in the migrated world");
                }
                case 17 -> {
                    if(capture!=null)break;
                    market=MarketHall.corner(gate.city());atm=market.offset(10,0,1);
                    stand(p,market.offset(6,0,2).getCenter());look=market.offset(6,1,5).getCenter();
                    next(18,"waiting inside the original park for its market and traders");
                }
                case 18 -> {
                    int mask=GrowthData.get(e.getServer()).of(gate.city()).marketStalls;
                    need(mask>=0,"old park did not match the migration plan at "+market);
                    if(mask!=15||!stallsVisible)break;
                    var traders=sl.getEntitiesOfClass(MarketTrader.class,new AABB(market).inflate(16));
                    need(traders.size()==4&&traders.stream().map(MarketTrader::trade).distinct().count()==4,"duplicate or missing market traders");
                    need(sl.getBlockState(atm).is(ModBlocks.ATM.get()),"missing market ATM at "+atm);
                    // Baseline from the source region: the northern three rows were paved over long before this update.
                    var bed=market.offset(21,-2,20);
                    for(int x=0;x<8;x++)for(int z=0;z<7;z++){
                        var at=bed.offset(x,0,z);
                        need(sl.getBlockState(at).is(Blocks.WATER)&&sl.getBlockState(at.above()).is(
                            z<2?Blocks.SMOOTH_STONE:z==2?Blocks.STONE_BRICKS:Blocks.WATER),"changed original pond at "+at);
                    }
                    capture="greyford-market";next(19,"four traders, ATM and undisturbed park pond");
                }
                case 19 -> {
                    if(capture!=null)break;
                    if(pondView==null){
                        pondView=market.offset(26,6,30);stand(p,Vec3.atBottomCenterOf(pondView));
                        look=market.offset(24,-1,24).getCenter();break;
                    }
                    if(clearPondTicks<20)break;
                    if(!photographedPond){photographedPond=true;capture="greyford-pond";break;}
                    p.setGameMode(GameType.SURVIVAL);stand(p,Vec3.atBottomCenterOf(atm.north(2)));look=atm.getCenter();
                    // Only the disposable copy gets this known pair of visually similar piles.
                    var inv=p.getInventory();for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).getItem() instanceof BanknoteItem)inv.removeItemNoUpdate(i);
                    inv.setItem(0,BanknoteItem.print(ModItems.NOTE_10C.get(),3,p.getUUID(),false));
                    inv.setItem(1,BanknoteItem.print(ModItems.NOTE_10C.get(),1,p.getUUID(),true));
                    inv.setChanged();initialBalance=bank(p);CityData.get(e.getServer()).setSuspicion(p.getUUID(),0);
                    next(20,"opening the old city's new ATM from the street");
                }
                case 20 -> {
                    if(bank(p)==initialBalance)break;
                    need(bank(p)==initialBalance+10&&p.getInventory().getItem(0).getCount()==2,"partial GUI deposit");
                    next(21,"one ten-cent note credited; trying a mixed deposit");
                }
                case 21 -> {
                    var cd=CityData.get(e.getServer());if(cd.stars(p.getUUID())==0)break;
                    need(cd.stars(p.getUUID())==1&&bank(p)==initialBalance+10&&p.getInventory().getItem(0).getCount()==2
                        &&BanknoteItem.suspect(p.getInventory().getItem(1)),"ATM did not reject whole selection");
                    next(22,"waiting for terminal to close on counterfeit");
                }
                case 22 -> {
                    if(!closedAtm)break;
                    report+=" Market migrated at "+market.toShortString()+": four distinct buyers; all 88 original pond water blocks and 24 paving blocks retained. Through the ATM screen: deposited one of three $0.10 notes; a mixed deposit preserved all cash, closed the screen and added one wanted star.";
                    Files.writeString(Path.of("street-result.txt"),report);next(23,report);
                }
            }
        }catch(Throwable x){error=x.toString();ManiacCity.LOGGER.error("StreetCheck server failure",x);}
    }
    static volatile boolean closedAtm;
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void client(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();
        if(stage==0&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
            stage=1;startup=System.nanoTime();mc.options.pauseOnLostFocus=false;mc.createWorldOpenFlows().loadLevel(mc.screen,"greyford-copy");return;
        }
        if(stage==1&&!started&&mc.screen!=null){
            if(mc.screen instanceof BackupConfirmScreen||mc.screen instanceof ConfirmScreen){
                for(var child:mc.screen.children())if(child instanceof Button b&&b.active&&
                    List.of("selectWorld.backupJoinSkipButton","gui.proceed","gui.yes").stream().anyMatch(k->b.getMessage().getString().equals(Component.translatable(k).getString()))){b.onPress();return;}
            }
            need(System.nanoTime()-startup<200_000_000_000L,"could not open copy: "+mc.screen.getClass().getName()+": "+mc.screen.getTitle());
        }
        if(error!=null)throw new IllegalStateException(error);
        var p=mc.player;if(p==null||mc.level==null||mc.getSingleplayerServer()==null)return;
        if(mc.screen instanceof OriginScreen||mc.screen instanceof PauseScreen)mc.setScreen(null);
        if(p.tickCount<8)return;started=true;mc.options.hideGui=true;
        if(stage==23){mc.options.keyUp.setDown(false);mc.stop();return;}
        var dest=walk;var face=dest!=null?dest:look;
        if(face!=null){var d=face.subtract(dest==null?p.getEyePosition():p.position());
            p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot(dest==null?(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())):0);}
        mc.options.keyUp.setDown(dest!=null&&p.position().subtract(dest).horizontalDistanceSqr()>.20*.20);
        if(stage==2)clearHallTicks=mc.level.hasChunkAt(DIRT)&&mc.level.isEmptyBlock(DIRT)&&mc.level.isEmptyBlock(DIRT.above())
            &&mc.level.getBlockState(DIRT.below()).is(ModBlocks.CANTEEN_COUNTER.get())?clearHallTicks+1:0;
        if(stage==6&&mc.level.getEntity(busId) instanceof BusEntity b)
            sawHead=b.doorsOpen()&&b.headsign().getString().contains("Ashmouth");
        if(stage==7&&mc.level.getBlockEntity(gate.stop().platform().above()) instanceof SignBlockEntity sign)
            sawPlatform=sign.getFrontText().getMessage(1,false).getString().equals("Ashmouth")
                &&sign.getFrontText().getMessage(2,false).getString().matches(".*\\d.*");
        if(stage==16){
            boolean visible=true;
            for(var pos:ringViews){
                if(!mc.level.hasChunkAt(pos)||!mc.levelRenderer.isChunkCompiled(pos)){visible=false;break;}
                var st=mc.level.getBlockState(pos);
                if(!(pos.equals(ringViews.get(0))?st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK):
                    st.is(net.minecraft.world.level.block.Blocks.GRAY_CONCRETE)||st.is(net.minecraft.world.level.block.Blocks.WHITE_CONCRETE)
                    ||st.is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE))){visible=false;break;}
            }
            // The four lane samples may be ready before adjacent terrain has reached the renderer.
            var centre=ringViews.get(0);
            if(visible)for(int x=-64;x<=64&&visible;x+=16)for(int z=-32;z<=32;z+=16){
                var col=centre.offset(x,0,z);
                if(!mc.level.hasChunkAt(col)){visible=false;break;}
                var top=mc.level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,col).below();
                if(!mc.levelRenderer.isChunkCompiled(top)){visible=false;break;}
            }
            clearRingTicks=visible?clearRingTicks+1:0;
        }
        if(stage==18)stallsVisible=mc.level.getEntitiesOfClass(MarketTrader.class,new AABB(market).inflate(16)).size()==4
            &&mc.levelRenderer.isChunkCompiled(atm)&&mc.level.getBlockState(atm).is(ModBlocks.ATM.get());
        if(stage==19&&pondView!=null){
            var water=market.offset(24,-1,24);
            clearPondTicks=p.position().distanceToSqr(Vec3.atBottomCenterOf(pondView))<1&&mc.levelRenderer.isChunkCompiled(water)
                &&mc.level.getBlockState(water).is(Blocks.WATER)?clearPondTicks+1:0;
        }
        if(stage==20){
            if(mc.screen instanceof AtmScreen gui){
                firstScreen=gui;
                if(!selected){button(gui,"+",0).onPress();selected=true;capture="greyford-atm";}
                else if(!submitted&&capture==null){button(gui,Component.translatable("atm.deposit").getString(),0).onPress();submitted=true;}
            }else if(mc.screen==null&&atm.distToCenterSqr(p.position())<16&&p.tickCount%8==0)
                mc.gameMode.useItemOn(p,net.minecraft.world.InteractionHand.MAIN_HAND,new BlockHitResult(atm.getCenter(),net.minecraft.core.Direction.NORTH,atm,false));
        }
        if(stage==21&&!challenged&&mc.screen instanceof AtmScreen gui&&gui!=firstScreen){
            button(gui,"+",0).onPress();button(gui,"+",1).onPress();button(gui,Component.translatable("atm.deposit").getString(),0).onPress();challenged=true;
        }
        if(stage==22)closedAtm=mc.screen==null;
    }
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e)throws Exception{
        var file=capture;if(e.phase!=TickEvent.Phase.END||file==null)return;
        try(var image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())){image.writeToFile(Path.of(file+".png").toAbsolutePath());}capture=null;
    }
}
