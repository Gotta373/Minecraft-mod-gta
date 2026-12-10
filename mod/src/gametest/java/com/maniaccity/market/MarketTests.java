package com.maniaccity.market;

import com.maniaccity.TestVisitor;
import com.maniaccity.data.*;
import com.maniaccity.item.*;
import com.maniaccity.registry.*;
import com.maniaccity.util.OilMarket;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public final class MarketTests {
    static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    static int cash(TestVisitor p){
        int total=0;for(var s:p.getInventory().items)if(s.getItem() instanceof BanknoteItem n)total+=s.getCount()*n.cents;
        return total;
    }
    @GameTest(template="plot",batch="market15") public static void fourBuyersPayInCash(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(4,4,4));var p=new TestVisitor(sl,"Seller",at);
        var account=PlayerData.get(p.server).profile(p.getUUID());long balance=account.money;
        var resources=List.of(Items.BIRCH_LOG,Items.IRON_INGOT,Items.GOLD_INGOT,Items.DIAMOND);
        for(var job:MarketTrader.Trade.values()){
            var buyer=ModEntities.MARKET_TRADER.get().create(sl);buyer.atStand(job,at.east(2));
            p.getInventory().clearContent();p.setItemInHand(HAND,new ItemStack(resources.get((job.ordinal()+1)%4)));
            buyer.mobInteract(p,HAND);t.assertTrue(!p.getMainHandItem().isEmpty()&&cash(p)==0,"bought the wrong material");
            p.setItemInHand(HAND,new ItemStack(resources.get(job.ordinal())));buyer.mobInteract(p,HAND);
            t.assertTrue(cash(p)==new int[]{10,150,500,2000}[job.ordinal()]&&account.money==balance&&account.cents==0,"wrong cash payout for "+job);
        }
        var wood=ModEntities.MARKET_TRADER.get().create(sl);wood.atStand(MarketTrader.Trade.TIMBER,at);
        wood.getRandom().setSeed(1500);p.getInventory().clearContent();
        boolean real=false,bad=false;
        for(int i=0;i<8;i++){
            p.setItemInHand(HAND,new ItemStack(Items.SPRUCE_LOG,64));wood.mobInteract(p,HAND);
            for(var s:p.getInventory().items)if(s.getItem() instanceof BanknoteItem){
                if(BanknoteItem.suspect(s)){bad=true;t.assertTrue(BanknoteItem.issuedBy(s,wood.getUUID()),"wrong issuer");}else real=true;
            }
        }
        t.assertTrue(real&&bad,"all batches had the same printing");t.succeed();
    }
    @GameTest(template="plot",batch="market15",timeoutTicks=140) public static void presentingNotesToIssuers(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(5,4,6));
        for(int x=-11;x<=3;x++)for(int z=-1;z<=7;z++)sl.setBlock(at.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
        var p=new TestVisitor(sl,"Claimant",at.south(3));var inv=p.getInventory();MarketTrader runner=null;
        for(var job:MarketTrader.Trade.values()){
            var seller=ModEntities.MARKET_TRADER.get().create(sl);seller.atStand(job,at);sl.addFreshEntity(seller);
            inv.clearContent();p.setItemInHand(HAND,BanknoteItem.print(ModItems.BANKNOTE.get(),1,UUID.randomUUID(),true));
            seller.mobInteract(p,HAND);t.assertTrue(BanknoteItem.suspect(p.getMainHandItem())&&!seller.swinging,"accepted another trader's serial");
            p.setItemInHand(HAND,BanknoteItem.print(ModItems.BANKNOTE.get(),1,seller.getUUID(),true));seller.mobInteract(p,HAND);
            if(job==MarketTrader.Trade.IRON){runner=seller;continue;}
            if(job==MarketTrader.Trade.DIAMOND)t.assertTrue(seller.swinging&&BanknoteItem.suspect(p.getMainHandItem()),"no angry shot");
            else t.assertTrue(cash(p)==500&&inv.items.stream().noneMatch(BanknoteItem::suspect),"exchange changed value or left fake");
            seller.discard();
        }
        var fleeing=runner;var start=fleeing.position();
        t.succeedWhen(()->{t.assertTrue(fleeing.distanceToSqr(start)>9,"iron buyer never ran from stall");fleeing.discard();});
    }
    static CompoundTag request(TestVisitor p,int... pairs){
        var req=new CompoundTag();var counts=new int[p.getInventory().getContainerSize()];
        for(int i=0;i<pairs.length;i+=2)counts[pairs[i]]=pairs[i+1];
        req.putIntArray("counts",counts);req.putUUID("token",p.prompts.get("atm").getUUID("token"));return req;
    }
    @GameTest(template="plot",batch="market15") public static void partialMixedAndReplayedDeposits(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(4,3,4));var p=new TestVisitor(sl,"Depositor",at.north());
        var inv=p.getInventory();var pd=PlayerData.get(p.server);var a=pd.profile(p.getUUID());
        a.money=73;a.cents=90;inv.setItem(0,new ItemStack(ModItems.NOTE_10C.get(),4));
        inv.setItem(1,new ItemStack(ModItems.BANKNOTE.get(),2));inv.setItem(2,BanknoteItem.print(ModItems.NOTE_10C.get(),1,UUID.randomUUID(),true));
        sl.setBlock(at,ModBlocks.ATM.get().defaultBlockState(),2);var st=sl.getBlockState(at);st.use(sl,p,HAND,p.click(at).getHitVec());
        var rq=request(p,0,2,1,1);CashMachine.deposit(p,rq);CashMachine.deposit(p,rq);
        var reload=PlayerData.load(pd.save(new CompoundTag())).profile(p.getUUID());
        t.assertTrue(reload.money==79&&reload.cents==10&&inv.getItem(0).getCount()==2&&inv.getItem(1).getCount()==1,"partial legacy deposit, carry or replay");
        var cd=CityData.get(p.server);cd.setSuspicion(p.getUUID(),50);rq=request(p,0,1,2,1);
        CashMachine.deposit(p,rq);CashMachine.deposit(p,rq);
        t.assertTrue(p.prompts.get("atm").getBoolean("close")&&cd.stars(p.getUUID())==3&&cash(p)==530&&a.money==79&&a.cents==10,"mixed deposit was not rejected exactly once");
        t.succeed();
    }
    @GameTest(template="plot",batch="market15") public static void fillAtThePumpAndTopOffOnTheRoad(GameTestHelper t){
        var sl=t.getLevel();var at=t.absolutePos(new BlockPos(3,3,3));var p=new TestVisitor(sl,"Motorist",at.north());
        var id=new ResourceLocation("maniaccity","fuel_can");var recipe=sl.getRecipeManager().byKey(id).orElseThrow();
        var can=recipe.getResultItem(sl.registryAccess()).copy();t.assertTrue(can.is(ModItems.FUEL_CAN.get())&&FuelCanItem.litres(can)==0,"bad recipe");
        var pd=PlayerData.get(p.server);var a=pd.profile(p.getUUID());int price=OilMarket.pricePerLiter(pd);a.money=1000;
        sl.setBlock(at,ModBlocks.FUEL_PUMP.get().defaultBlockState(),2);p.setItemInHand(HAND,can);
        sl.getBlockState(at).use(sl,p,HAND,p.click(at).getHitVec());
        t.assertTrue(FuelCanItem.litres(can)==20&&a.money==1000-20*price,"pump price or capacity");
        p.stand(at.south(10));var car=ModEntities.CAR.get().create(sl);car.moveTo(p.position());car.addFuel(car.getTank());car.addFuel(-2.5f);
        car.setEngine(true);car.interact(p,HAND);t.assertTrue(FuelCanItem.litres(can)==20,"poured into running engine");
        car.setEngine(false);car.interact(p,HAND);
        t.assertTrue(car.getFuel()==car.getTank()&&FuelCanItem.litres(ItemStack.of(can.save(new CompoundTag())))==17.5f,"lost fractional remainder");
        car.addFuel(-car.getTank());car.interact(p,HAND);t.assertTrue(car.getFuel()==17.5f&&FuelCanItem.litres(can)==0,"empty tank roadside fill");t.succeed();
    }
}
