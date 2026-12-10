package com.maniaccity.entity.goal;

import com.maniaccity.api.BusinessType;
import com.maniaccity.block.BusinessTerminalBlockEntity;
import com.maniaccity.casino.CasinoService;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Businesses;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A visit consists of a walk to a reachable counter and an uninterrupted transaction beside it. */
public final class BusinessVisitGoal extends Goal {
    private record Site(BlockPos counter, BusinessTerminalBlockEntity shop, BlockPos deed, UUID owner) {}
    private static final String NEXT="NextBusinessVisit";
    private final CitizenEntity c;
    private int nextCheck, elapsed, served;
    private Site site;
    private Path path;

    public BusinessVisitGoal(CitizenEntity c) {
        this.c=c;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }

    private boolean available() {
        return c.isAlive() && !c.isSleeping() && !c.isPassenger() && !c.isResponding() && !c.isBound() && !c.isTalking()
            && c.getBoss()==null && c.getLureTarget()==null && !SleepGoal.isNight(c.level().getDayTime());
    }

    @Override public boolean canUse() {
        if (c.tickCount<nextCheck || !(c.level() instanceof ServerLevel sl)) return false;
        nextCheck=c.tickCount+100+c.getRandom().nextInt(160);
        if (!available() || c.getPersistentData().getLong(NEXT)>sl.getGameTime()) return false;
        List<Site> sites=new ArrayList<>();
        var data=CityData.get(sl.getServer());
        String dim=sl.dimension().location().toString();
        for (var b:data.businesses) {
            if (b.dim().equals(dim) && c.blockPosition().closerThan(b.pos(),48) && sl.isLoaded(b.pos())
                && sl.getBlockEntity(b.pos()) instanceof BusinessTerminalBlockEntity shop && shop.takesCustomers())
                sites.add(new Site(b.pos(),shop,null,shop.owner()));
        }
        var casinos=PlayerData.get(sl.getServer()).casinos;
        if (!casinos.isEmpty()) for (var city:data.cities) {
            if (!city.dim().equals(dim)) continue;
            var l=CityLayout.of(city); var deed=l.casinoDeed();
            if (!deed.closerThan(c.blockPosition(),48) || !sl.isLoaded(deed) || !sl.getBlockState(deed).is(ModBlocks.CASINO_DEED.get())) continue;
            var casino=casinos.get(CasinoService.siteKey(sl,deed));
            if (casino==null) continue;
            int[] xy=l.casinoTable(c.getRandom().nextInt(4));
            var table=l.abs(xy[0],0,xy[1]);
            if (sl.isLoaded(table) && sl.getBlockState(table).is(ModBlocks.CASINO_TABLE.get()))
                sites.add(new Site(table,null,deed,casino.owner));
        }
        if (sites.isEmpty()) return false;
        Collections.rotate(sites,c.getRandom().nextInt(sites.size()));
        for (var s:sites) {
            Set<BlockPos> standing=new HashSet<>();
            for (Direction dir:Direction.Plane.HORIZONTAL) {
                BlockPos p=s.counter.relative(dir);
                if (sl.isLoaded(p) && sl.getBlockState(p).getCollisionShape(sl,p).isEmpty()
                    && sl.getBlockState(p.above()).getCollisionShape(sl,p.above()).isEmpty()
                    && sl.getBlockState(p.below()).isFaceSturdy(sl,p.below(),Direction.UP)) standing.add(p);
            }
            if (standing.isEmpty()) continue;
            path=c.getNavigation().createPath(standing,0);
            if (path!=null && path.canReach()) { site=s; return true; }
        }
        return false;
    }

    private boolean stillOpen(ServerLevel sl) {
        if (!sl.isLoaded(site.counter)) return false;
        if (site.shop!=null) return sl.getBlockEntity(site.counter)==site.shop && site.shop.takesCustomers()
            && site.owner.equals(site.shop.owner());
        var casino=PlayerData.get(sl.getServer()).casinos.get(CasinoService.siteKey(sl,site.deed));
        return casino!=null && site.owner.equals(casino.owner) && sl.isLoaded(site.deed)
            && sl.getBlockState(site.deed).is(ModBlocks.CASINO_DEED.get()) && sl.getBlockState(site.counter).is(ModBlocks.CASINO_TABLE.get());
    }

    @Override public void start() {
        elapsed=served=0;
        c.getNavigation().moveTo(path,1.0);
    }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public boolean canContinueToUse() {
        return site!=null && elapsed<360 && available() && stillOpen((ServerLevel)c.level())
            && (atCounter() || !c.getNavigation().isDone());
    }
    private boolean atCounter() {
        var p=c.blockPosition(); var b=site.counter;
        return p.getY()==b.getY() && Math.abs(p.getX()-b.getX())+Math.abs(p.getZ()-b.getZ())==1;
    }
    @Override public void tick() {
        elapsed++;
        if (!atCounter()) { served=0; return; }
        var sl=(ServerLevel)c.level();
        c.getNavigation().stop();
        var eye=Vec3.atCenterOf(site.counter);
        c.getLookControl().setLookAt(eye.x,eye.y,eye.z);
        BusinessType t=site.shop==null?null:site.shop.type();
        if (served++%20==0) {
            c.swing(InteractionHand.MAIN_HAND);
            c.gesture(CitizenEntity.GESTURE_TALK,15);
            Item token=t==null?Items.GOLD_NUGGET:t==Businesses.RESTAURANT?Items.BREAD:t==Businesses.PIG_FARM?Items.CARROT:
                t==Businesses.SCRAPYARD?Items.IRON_NUGGET:t==Businesses.FUNERAL_HOME?Items.POPPY:Items.COOKED_BEEF;
            sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(token)),eye.x,eye.y+.65,eye.z,4,.12,.08,.12,.02);
        }
        if (served<60) return;
        if (site.shop!=null) site.shop.completeSale();
        else {
            var pd=PlayerData.get(sl.getServer());
            pd.casinos.get(CasinoService.siteKey(sl,site.deed)).vault+=1+c.getRandom().nextInt(3);
            pd.setDirty();
        }
        sl.playSound(null,site.counter,t==Businesses.RESTAURANT?SoundEvents.GENERIC_EAT:SoundEvents.EXPERIENCE_ORB_PICKUP,
            SoundSource.NEUTRAL,.45f,1f);
        c.getPersistentData().putLong(NEXT,sl.getGameTime()+(t==null?2400:t.incomeIntervalTicks()));
        elapsed=360;
    }
    @Override public void stop() {
        c.getNavigation().stop(); site=null; path=null;
    }
}
