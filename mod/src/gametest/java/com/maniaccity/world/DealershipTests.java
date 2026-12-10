package com.maniaccity.world;

import com.maniaccity.car.Cars;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.item.CarItem;
import com.maniaccity.library.Professions;
import com.maniaccity.phone.ShopService;
import com.maniaccity.util.Economy;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class DealershipTests {
    @GameTest(template="plot")
    public static void buyPlaceAndDrive(GameTestHelper t) {
        var sl=t.getLevel(); var base=t.absolutePos(new BlockPos(3,3,3));
        long seed=1; CityInfo town;
        do { town=new CityInfo("minecraft:overworld",0,0,base.getY(),seed++*982451653L); } while(CityProfile.of(town).tier!=2);
        int[] g=CityLayout.of(town).garage();
        town=new CityInfo(town.dim(),base.getX()-g[0],base.getZ()-g[1],base.getY(),town.seed());
        var data=CityData.get(sl.getServer()); data.cities.add(town);
        try {
            var canvas=new Canvas(sl,new BoundingBox(base.getX(),base.getY()-2,base.getZ(),base.getX()+30,base.getY()+10,base.getZ()+12),town);
            CityBuilder.garage(canvas); canvas.flush(); CityPopulator.populate(sl,canvas.clip,town);
            var box=AABB.of(canvas.clip); var cars=sl.getEntitiesOfClass(CarEntity.class,box,car->car.showroomTier()==2);
            t.assertTrue(cars.size()==4,"rich dealer did not put four cars on display");
            var dealer=sl.getEntitiesOfClass(CitizenEntity.class,box,c->c.getProfession()==Professions.CAR_DEALER).get(0);
            var p=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Buyer")) {
                // Exercise the same travel() code path as the driver's client, with real level collisions.
                @Override public boolean isLocalPlayer(){return true;}
            };
            var hand=InteractionHand.MAIN_HAND; var catalog=Cars.sellable();
            var cheap=catalog.get(0); var costly=catalog.get(catalog.size()-1);
            p.moveTo(dealer.getX(),dealer.getY(),dealer.getZ()+1,0,0);
            Economy.takeUpTo(p,Long.MAX_VALUE); ShopService.buy(p,dealer.getId(),0);
            t.assertTrue(p.getInventory().isEmpty() && Economy.balance(p)==0,"sold a car to an empty account");
            Economy.add(p,cheap.price+costly.price); ShopService.buy(p,dealer.getId(),0);
            var low=p.getInventory().getItem(0);
            t.assertTrue(low.getItem() instanceof CarItem ci && ci.def()==cheap && Economy.balance(p)==costly.price,"incorrect budget car or debit");
            for(int i=1;i<36;i++) p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
            var display=cars.get(0); p.moveTo(display.getX(),display.getY(),display.getZ()-2,0,0);
            display.interact(p,hand); t.assertTrue(!p.isPassenger(),"display vehicle can be driven off");
            ShopService.buy(p,display.getId(),catalog.size()-1);
            t.assertTrue(Economy.balance(p)==costly.price,"debited full inventory");
            p.getInventory().setItem(1,ItemStack.EMPTY); ShopService.buy(p,display.getId(),catalog.size()-1);
            t.assertTrue(p.getInventory().getItem(1).getItem() instanceof CarItem ci && ci.def()==costly && Economy.balance(p)==0,"wrong premium car or debit");
            var pad=base.offset(10,0,17);
            for(int z=-2;z<=23;z++) for(int x=-3;x<=3;x++) {
                sl.setBlockAndUpdate(pad.offset(x,-1,z),Blocks.GRAY_CONCRETE.defaultBlockState());
                if(z>=6) sl.setBlockAndUpdate(pad.offset(x,0,z),Blocks.GRAY_CONCRETE.defaultBlockState());
            }
            p.getInventory().selected=0; var item=(CarItem)low.getItem();
            var ctx=new UseOnContext(p,hand,new BlockHitResult(Vec3.atCenterOf(pad.below()),Direction.UP,pad.below(),false));
            sl.setBlockAndUpdate(pad,Blocks.STONE.defaultBlockState());
            t.assertTrue(item.useOn(ctx)==InteractionResult.FAIL && low.getCount()==1,"occupied placement consumed the item");
            sl.removeBlock(pad,false); t.assertTrue(item.useOn(ctx).consumesAction() && low.isEmpty(),"unobstructed placement failed");
            var car=sl.getEntitiesOfClass(CarEntity.class,new AABB(pad).inflate(2)).get(0);
            t.assertTrue(car.getModel()==cheap && p.getUUID().equals(car.getOwner()),"lost model or owner");
            p.moveTo(car.getX()+2,car.getY(),car.getZ(),0,0); car.interact(p,hand);
            t.assertTrue(car.getControllingPassenger()==p && !car.isStolenReported(),"owner unable to drive or reported stolen");
            car.setYRot(0); car.setEngine(true); car.shiftTo(1); p.zza=1;
            for(int i=0;i<140 && car.getZ()<pad.getZ()+12;i++) car.travel(Vec3.ZERO);
            t.assertTrue(car.getZ()>pad.getZ()+10 && car.getY()>=pad.getY()+0.99,"car stuck on a one-block step: "+car.position());
            p.zza=-1; for(int i=0;i<24;i++) car.travel(Vec3.ZERO);
            t.assertTrue(car.getDeltaMovement().horizontalDistance()<0.02,"car did not brake");
            p.stopRiding(); car.discard();
        } finally {data.cities.remove(town);}
        t.succeed();
    }
}
