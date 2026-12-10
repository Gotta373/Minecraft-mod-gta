package com.maniaccity.market;

import com.maniaccity.Tuning;
import com.maniaccity.data.*;
import com.maniaccity.item.BanknoteItem;
import com.maniaccity.net.Net;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** One-use receipts bind counts to the actual piles seen when the player opened this terminal. */
public final class CashMachine {
    private CashMachine(){}
    private record Session(ResourceKey<Level> dim,BlockPos pos,UUID token,Map<Integer,ItemStack> piles){}
    private static final Map<ServerPlayer,Session> open=new WeakHashMap<>();
    public static void open(ServerPlayer p,BlockPos at){
        if(p.isSpectator()||!p.isAlive()||p.distanceToSqr(Vec3.atCenterOf(at))>36||!p.level().getBlockState(at).is(ModBlocks.ATM.get()))return;
        var piles=new LinkedHashMap<Integer,ItemStack>();
        var rows=new ListTag();var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            var stack=inv.getItem(i);
            if(!(stack.getItem() instanceof BanknoteItem note))continue;
            piles.put(i,stack.copy());
            var row=new CompoundTag();row.putInt("slot",i);row.putInt("face",note.cents);
            row.put("pile",stack.save(new CompoundTag()));rows.add(row);
        }
        var token=UUID.randomUUID();
        open.put(p,new Session(p.level().dimension(),at.immutable(),token,piles));
        var data=new CompoundTag();data.putUUID("token",token);data.put("rows",rows);
        var account=PlayerData.get(p.server).profile(p.getUUID());
        data.putString("balance",Economy.display(account.money,account.cents));Net.send(p,"atm",data);
    }
    public static void deposit(ServerPlayer p,CompoundTag req){
        var s=open.get(p);
        if(s==null||!req.hasUUID("token")||!s.token.equals(req.getUUID("token")))return;
        open.remove(p);
        if(!p.isAlive()||p.isSpectator()||s.dim!=p.level().dimension()||p.distanceToSqr(Vec3.atCenterOf(s.pos))>36
            ||!p.level().getBlockState(s.pos).is(ModBlocks.ATM.get())){close(p);return;}
        int[] counts=req.getIntArray("counts");var inv=p.getInventory();
        if(counts.length!=inv.getContainerSize()){close(p);return;}
        int total=0;boolean bad=false;
        for(int i=0;i<counts.length;i++){
            int n=counts[i];if(n==0)continue;
            var stack=inv.getItem(i);var original=s.piles.get(i);
            if(n<0||original==null||n>original.getCount()||n>stack.getCount()||!ItemStack.isSameItemSameTags(original,stack)){
                open(p,s.pos);return;
            }
            bad|=BanknoteItem.suspect(stack);
            total+=n*((BanknoteItem)stack.getItem()).cents;
        }
        if(bad){
            var city=CityData.get(p.server);int stars=city.stars(p.getUUID());
            if(stars<Tuning.STAR_THRESHOLDS.length)city.setSuspicion(p.getUUID(),Tuning.STAR_THRESHOLDS[stars]+1);
            close(p);p.displayClientMessage(Component.translatable("atm.rejected"),false);return;
        }
        if(total>0){
            for(int i=0;i<counts.length;i++)if(counts[i]>0)inv.removeItem(i,counts[i]);
            inv.setChanged();Economy.depositCents(p,total);
            p.displayClientMessage(Component.translatable("atm.receipt",Economy.display(total/100,total%100)),true);
        }
        open(p,s.pos);
    }
    private static void close(ServerPlayer p){var t=new CompoundTag();t.putBoolean("close",true);Net.send(p,"atm",t);}
}
