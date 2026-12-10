package com.maniaccity.market;

import com.maniaccity.item.*;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class MarketTrader extends PathfinderMob {
    public enum Trade {
        TIMBER(10),IRON(150),GOLD(500),DIAMOND(2000);
        public final int cents;
        Trade(int cents){this.cents=cents;}
        boolean accepts(ItemStack s){return switch(this){
            case TIMBER->s.is(ItemTags.LOGS);case IRON->s.is(Items.IRON_INGOT);
            case GOLD->s.is(Items.GOLD_INGOT);case DIAMOND->s.is(Items.DIAMOND);
        };}
        Component nameTag(){return Component.translatable("market.trader."+ordinal());}
    }
    private static final EntityDataAccessor<Integer> JOB=SynchedEntityData.defineId(MarketTrader.class,EntityDataSerializers.INT);
    private BlockPos stand;private int flee,claimDelay;
    public MarketTrader(EntityType<? extends MarketTrader> type,Level level){super(type,level);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.32);}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(JOB,0);}
    @Override protected void registerGoals(){goalSelector.addGoal(3,new LookAtPlayerGoal(this,Player.class,6));}
    public Trade trade(){return Trade.values()[entityData.get(JOB)];}
    public void atStand(Trade job,BlockPos p){
        stand=p;entityData.set(JOB,job.ordinal());setCustomName(job.nameTag());setCustomNameVisible(true);
        moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,180,0);
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);t.putInt("Trade",trade().ordinal());if(stand!=null)t.putLong("Stand",stand.asLong());t.putInt("Flee",flee);
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);entityData.set(JOB,Math.floorMod(t.getInt("Trade"),Trade.values().length));
        if(t.contains("Stand"))stand=BlockPos.of(t.getLong("Stand"));flee=t.getInt("Flee");
    }
    @Override public void aiStep(){
        super.aiStep();if(level().isClientSide||stand==null)return;
        if(claimDelay>0)claimDelay--;
        if(flee>0){
            // All stalls share a continuous back aisle with a west exit.
            if(flee--%15==0){
                var exit=stand.west(3+3*trade().ordinal());
                if(getX()<exit.getX()+1)exit=exit.west(6).south(6);
                getNavigation().moveTo(exit.getX()+.5,stand.getY(),exit.getZ()+.5,1.55);
            }
        }else if(tickCount%30==0&&distanceToSqr(Vec3.atBottomCenterOf(stand))>1)getNavigation().moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,1);
    }
    @Override public InteractionResult mobInteract(Player player,InteractionHand hand){
        if(player instanceof ServerPlayer p&&!p.isSpectator())deal(p,p.getItemInHand(hand));
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private void deal(ServerPlayer p,ItemStack held){
        if(flee>0)return;
        Trade job=trade();
        if(held.getItem() instanceof BanknoteItem){
            if(!BanknoteItem.issuedBy(held,getUUID())){say(p,"market.no_claim");return;}
            if(claimDelay>0)return;
            switch(job){
                case DIAMOND->{claimDelay=30;say(p,"market.angry");swing(InteractionHand.MAIN_HAND);GunItem.fireNpc(p.serverLevel(),this,p,4f,2f,.08);}
                case IRON->{flee=180;say(p,"market.flee");}
                default->{var item=held.getItem();held.shrink(1);BanknoteItem.give(p,BanknoteItem.print(item,1,getUUID(),false));say(p,"market.swap");}
            }
            return;
        }
        if(!job.accepts(held)){say(p,"market.quote",job.nameTag(),Economy.display(job.cents/100,job.cents%100));return;}
        int n=p.isShiftKeyDown()?1:held.getCount(),total=n*job.cents;
        held.shrink(n);
        int change=total;
        for(var entry:ModItems.NOTES){
            var note=(BanknoteItem)entry.get();int count=change/note.cents;change%=note.cents;
            if(count==0)continue;
            // Roll each note, so a single payout may contain two visibly similar piles.
            int bad=0;for(int i=0;i<count;i++)if(random.nextInt(14)==0)bad++;
            if(count>bad)BanknoteItem.give(p,BanknoteItem.print(note,count-bad,getUUID(),false));
            if(bad>0)BanknoteItem.give(p,BanknoteItem.print(note,bad,getUUID(),true));
        }
        say(p,"market.paid",n,Economy.display(total/100,total%100));
    }
    private static void say(Player p,String key,Object... args){p.displayClientMessage(Component.translatable(key,args),true);}
}
