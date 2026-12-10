package com.maniaccity.item;

import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** Bought in whole litres; leftover fractions stay in the can when topping off a nearly full tank. */
public final class FuelCanItem extends Item {
    public static final int CAPACITY=20;
    public FuelCanItem(Properties props){super(props);}
    public static float litres(ItemStack s){float n=s.hasTag()?s.getTag().getFloat("Litres"):0;return Float.isFinite(n)?Mth.clamp(n,0,CAPACITY):0;}
    private static void set(ItemStack s,float n){s.getOrCreateTag().putFloat("Litres",Mth.clamp(n,0,CAPACITY));}
    public static void fill(ServerPlayer p,ItemStack s,BlockPos at){
        var pd=PlayerData.get(p.server);int price=OilMarket.pricePerLiter(pd);
        int room=Mth.floor(CAPACITY-litres(s));
        int n=(int)Math.min(room,Math.max(0,Economy.balance(p)/price));
        if(room==0)p.displayClientMessage(Component.translatable("msg.maniaccity.pump_full"),true);
        else if(n==0)p.displayClientMessage(Component.translatable("msg.maniaccity.pump_no_money",price),true);
        else if(Economy.take(p,(long)n*price)){
            set(s,litres(s)+n);OilMarket.stockOut(pd,n);
            p.level().playSound(null,at,SoundEvents.BUCKET_FILL,SoundSource.BLOCKS,.7f,.85f);
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_filled",n,n*price),true);
        }
    }
    public static void pour(Player p,ItemStack s,CarEntity car){
        float old=litres(s);
        if(car.isEngineOn()){p.displayClientMessage(Component.translatable("msg.maniaccity.pump_engine_on"),true);return;}
        if(old<=0){p.displayClientMessage(Component.translatable("fuel.can.empty"),true);return;}
        float n=car.addFuel(old);
        if(n<=0){p.displayClientMessage(Component.translatable("msg.maniaccity.pump_full"),true);return;}
        set(s,old-n);
        p.level().playSound(null,car.blockPosition(),SoundEvents.BUCKET_EMPTY,SoundSource.NEUTRAL,.8f,.75f);
        p.displayClientMessage(Component.translatable("fuel.can.poured",amount(n),amount(litres(s))),true);
    }
    private static String amount(float n){return n==(int)n?Integer.toString((int)n):String.format(java.util.Locale.ROOT,"%.1f",n);}
    @Override public void appendHoverText(ItemStack s,Level l,List<Component> lines,TooltipFlag flag){lines.add(Component.translatable("fuel.can.level",amount(litres(s)),CAPACITY));}
    @Override public boolean isBarVisible(ItemStack s){return litres(s)>0;}
    @Override public int getBarWidth(ItemStack s){return Math.round(13*litres(s)/CAPACITY);}
    @Override public int getBarColor(ItemStack s){return 0xe5ad45;}
}
