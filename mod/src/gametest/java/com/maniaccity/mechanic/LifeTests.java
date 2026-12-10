package com.maniaccity.mechanic;

import com.maniaccity.TestVisitor;
import com.maniaccity.block.BusinessTerminalBlockEntity;
import com.maniaccity.data.*;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.BusinessLicenseItem;
import com.maniaccity.library.*;
import com.maniaccity.registry.*;
import com.maniaccity.util.Economy;
import com.maniaccity.world.Canvas;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.gametest.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class LifeTests {
    private static Canvas platform(ServerLevel sl,BlockPos p) {
        var c=new Canvas(sl,BoundingBox.fromCorners(p.below(),p.offset(27,4,12)),
            new CityInfo(sl.dimension().location().toString(),p.getX(),p.getZ(),p.getY(),19));
        c.profile=null; c.fill(0,-1,0,27,-1,12,Blocks.STONE); c.fill(0,0,0,27,4,12,Canvas.air());
        return c;
    }
    private static CitizenEntity customer(ServerLevel sl,BlockPos p) {
        var npc=ForceTests.member(sl,p,Professions.CIVILIAN); npc.setOnGround(true); npc.setNoAi(false); return npc;
    }

    @GameTest(template="plot",batch="shop131",timeoutTicks=740)
    public static void realCustomers(GameTestHelper t) {
        var sl=t.getLevel(); long oldTime=sl.getDayTime(); sl.setDayTime(3000);
        var p=t.absolutePos(new BlockPos(4,5,4)); platform(sl,p);
        var counter=p.offset(13,0,6); var start=counter.west(9);
        sl.setBlock(counter,ModBlocks.BUSINESS_TERMINAL.get().defaultBlockState(),2);
        var shop=(BusinessTerminalBlockEntity)sl.getBlockEntity(counter);
        var owner=new TestVisitor(sl,"Owner",counter.east()); var other=new TestVisitor(sl,"Other",counter.south());
        owner.setItemInHand(InteractionHand.MAIN_HAND,BusinessLicenseItem.of(Businesses.RESTAURANT)); shop.handleUse(owner);
        var diner=new CitizenEntity[]{customer(sl,start)};
        long initial=Economy.balance(owner); int sale=Businesses.RESTAURANT.incomeEmeralds();
        t.startSequence().thenWaitUntil(()->t.assertTrue(diner[0].getGesture()==CitizenEntity.GESTURE_TALK &&
            diner[0].blockPosition().distManhattan(counter)==1,"customer never approached the counter")).thenExecute(()->{
            diner[0].discard();
            shop.handleUse(owner);
            t.assertTrue(Economy.balance(owner)==initial,"paid for interrupted visit");
        }).thenExecuteAfter(65,()->{
            t.assertTrue(shop.saveWithoutMetadata().getInt("Stored")==0,"empty business earned income");
            diner[0]=customer(sl,start);
        }).thenWaitUntil(()->t.assertTrue(shop.saveWithoutMetadata().getInt("Stored")==sale,"second customer did not complete purchase")).thenExecute(()->{
            t.assertTrue(diner[0].blockPosition().distManhattan(counter)==1,"paid away from the counter");
            var saved=shop.saveWithoutMetadata(); shop.load(saved); shop.handleUse(other); shop.handleUse(owner); shop.handleUse(owner);
            t.assertTrue(Economy.balance(owner)==initial+sale && shop.saveWithoutMetadata().getInt("Stored")==0,"could not collect exactly one saved sale");
            diner[0].discard(); sl.removeBlock(counter,false); sl.setDayTime(oldTime);
        }).thenSucceed();
    }

    @GameTest(template="plot",batch="night131",timeoutTicks=600)
    public static void shopkeeperSleepsAndWakes(GameTestHelper t) {
        var sl=t.getLevel(); var p=t.absolutePos(new BlockPos(3,6,5)); var c=platform(sl,p);
        var home=p.offset(23,0,5); var counter=p.offset(4,0,5); long oldTime=sl.getDayTime();
        c.bed(22,0,5,Direction.EAST,Blocks.BLUE_BED);
        sl.setDayTime(15500);
        var npc=ForceTests.member(sl,counter,Professions.SHOPKEEPER); npc.setHome(home); npc.setWork(counter); npc.setNoAi(false);
        t.startSequence().thenWaitUntil(()->t.assertTrue(npc.isSleeping() && npc.getSleepingPos().orElseThrow().equals(home),
            "shopkeeper did not travel home to bed")).thenExecute(()->{
            t.assertTrue(sl.getBlockState(home).getValue(BedBlock.OCCUPIED),"bed not occupied");
            sl.setDayTime(1000);
        }).thenWaitUntil(()->t.assertTrue(!npc.isSleeping() && !sl.getBlockState(home).getValue(BedBlock.OCCUPIED),"did not wake")).thenExecute(()->{
            npc.discard(); sl.setDayTime(oldTime);
        }).thenSucceed();
    }
}
