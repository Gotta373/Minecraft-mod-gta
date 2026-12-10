package com.maniaccity.bench;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Standalone comparison scene. Measure the whole server tick including the mod's END-phase mechanics. */
@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class CityTickBench {
    private static final int WARMUP=120, SAMPLES=500;

    @GameTest(template="plot",timeoutTicks=WARMUP+SAMPLES+50)
    public static void crowdedBlock(GameTestHelper t) {
        var sl=t.getLevel();
        sl.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,sl.getServer());
        var floor=t.absolutePos(new BlockPos(1,3,1));
        for (int x=0;x<40;x++) for (int z=0;z<40;z++) {
            var p=floor.offset(x,0,z);
            sl.setBlock(p,Blocks.GRAY_CONCRETE.defaultBlockState(),2);
            if (x==0 || x==39 || z==0 || z==39 || x==8 || x==31 || z==8 || z==31)
                for (int y=1;y<=2;y++) sl.setBlock(p.above(y),Blocks.STONE_BRICKS.defaultBlockState(),2);
        }
        List<Entity> actors=new ArrayList<>();
        for (int i=0;i<96;i++) {
            var p=floor.offset(10+i%10*2,1,10+i/10*2);
            CitizenEntity c=ModEntities.CITIZEN.get().create(sl);
            c.getRandom().setSeed(12500L+i); c.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            c.setHome(p); c.setProfession(i%12==0 ? Professions.FIREFIGHTER : Professions.MECHANIC);
            c.setPersistenceRequired(); sl.addFreshEntity(c); actors.add(c);
        }
        // Separate straight tracks flank the populated square, same route and traffic in both builds.
        for (int n=0;n<2;n++) {
            int x=n==0?4:35;
            List<Vec3> route=new ArrayList<>();
            for (int lap=0;lap<12;lap++) for (int z:new int[]{11,15,19,23,27,23,19,15})
                route.add(Vec3.atBottomCenterOf(floor.offset(x,1,z)));
            var p=route.get(0);
            var car=ModEntities.CAR.get().create(sl); car.moveTo(p.x,p.y,p.z,0,0); sl.addFreshEntity(car);
            var rider=ModEntities.CITIZEN.get().create(sl); rider.setNoAi(true); rider.moveTo(p.x,p.y,p.z,0,0);
            sl.addFreshEntity(rider); rider.startRiding(car,true); car.startHighwayRoute(route,.32D);
            actors.add(rider); actors.add(car);
        }
        t.runAfterDelay(WARMUP,()->{
            var clock=new Clock(); MinecraftForge.EVENT_BUS.register(clock);
            t.runAfterDelay(SAMPLES+2,()->{
                MinecraftForge.EVENT_BUS.unregister(clock);
                t.assertTrue(clock.count==SAMPLES && actors.stream().allMatch(e->e.isAlive() && e.tickCount>=SAMPLES),
                    "incomplete tick sample or inactive test actors");
                Arrays.sort(clock.ns);
                ManiacCity.LOGGER.info("CityTickBench: {}",String.format(Locale.ROOT,
                    "n=%d mean=%.2f median=%.2f p95=%.2f p99=%.2f max=%.2f ms, over50=%d",
                    SAMPLES,Arrays.stream(clock.ns).average().orElseThrow()/1e6,clock.ms(.5),clock.ms(.95),
                    clock.ms(.99),clock.ms(1),Arrays.stream(clock.ns).filter(n->n>50_000_000L).count()));
                actors.forEach(Entity::discard); t.succeed();
            });
        });
    }

    public static final class Clock {
        final long[] ns=new long[SAMPLES];
        int count; long start;
        double ms(double fraction) { return ns[(int)Math.ceil(ns.length*fraction)-1]/1e6; }
        @SubscribeEvent(priority=EventPriority.HIGHEST)
        public void start(TickEvent.ServerTickEvent e) {
            if (e.phase==TickEvent.Phase.START) start=System.nanoTime();
        }
        @SubscribeEvent(priority=EventPriority.LOWEST)
        public void end(TickEvent.ServerTickEvent e) {
            if (e.phase==TickEvent.Phase.END && start!=0L && count<ns.length) ns[count++]=System.nanoTime()-start;
        }
    }
}
