package com.maniaccity.transit;

import com.maniaccity.civic.Civic;
import com.maniaccity.registry.*;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;
import static com.maniaccity.transit.TransitNetwork.*;

public final class TicketDesk extends Block {
    private final boolean desk;
    public TicketDesk(boolean desk){super(Properties.of().strength(2).sound(SoundType.METAL));this.desk=desk;}
    @Override public InteractionResult use(BlockState state,Level l,BlockPos pos,Player who,InteractionHand hand,BlockHitResult hit){
        if(who instanceof ServerPlayer p && hand==InteractionHand.MAIN_HAND&&!p.isSpectator()){
            var n=TransitNetwork.get(p.serverLevel());
            if(!desk)TransitService.atPost(p,pos);
            else if(n.counter(pos)!=null){
                var g=n.counter(pos);p.openMenu(new SimpleMenuProvider((id,inv,player)->new DeskMenu(id,inv,g,n.departures(g)),Component.translatable("transit.tickets")));
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    public static ItemStack ticket(Player p,String from,String to){
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            var s=p.getInventory().getItem(i);var t=s.getTag();
            if(s.is(ModItems.COACH_TICKET.get())&&t!=null&&from.equals(t.getString("From"))&&to.equals(t.getString("To")))return s;
        }return ItemStack.EMPTY;
    }
    public static boolean buy(ServerPlayer p,Gate g,Offer o){
        var from=Civic.key(g.city());var to=Civic.key(o.to());
        if(!ticket(p,from,to).isEmpty()){TransitService.request(p.serverLevel(),g,o);p.displayClientMessage(Component.translatable("transit.already"),true);return true;}
        if(p.getInventory().getFreeSlot()<0){p.displayClientMessage(Component.translatable("transit.no_room"),true);return false;}
        if(!Economy.take(p,o.price()))return false;
        var s=new ItemStack(ModItems.COACH_TICKET.get());s.getOrCreateTag().putString("From",from);s.getTag().putString("To",to);
        s.setHoverName(Component.translatable("transit.ticket_name",Civic.cityName(g.city()),Civic.cityName(o.to())));
        p.getInventory().add(s);TransitService.request(p.serverLevel(),g,o);
        p.sendSystemMessage(Component.translatable("transit.bought",Civic.cityName(o.to()),o.price()));return true;
    }
    public static final class DeskMenu extends ChestMenu {
        final Gate gate;final List<Offer> offers;int page;
        public DeskMenu(int id,Inventory inv,Gate g,List<Offer> departures){
            super(MenuType.GENERIC_9x2,id,inv,new SimpleContainer(18),2);gate=g;offers=departures;draw();
        }
        void draw(){
            for(int i=0;i<18;i++)getSlot(i).set(ItemStack.EMPTY);
            if(offers.isEmpty())getSlot(4).set(new ItemStack(Items.CLOCK).setHoverName(Component.translatable("transit.survey")));
            for(int k=0;k<9&&page*9+k<offers.size();k++){
                var o=offers.get(page*9+k);getSlot(k).set(new ItemStack(ModItems.COACH_TICKET.get()).setHoverName(Component.translatable("transit.offer",Civic.cityName(o.to()),o.price())));
            }
            if(page>0)getSlot(9).set(new ItemStack(Items.ARROW).setHoverName(Component.literal("←")));
            if(page*9+9<offers.size())getSlot(17).set(new ItemStack(Items.ARROW).setHoverName(Component.literal("→")));
        }
        @Override public boolean stillValid(Player p){return p.level().getBlockState(gate.stop().counter()).is(ModBlocks.TICKET_DESK.get())&&gate.stop().counter().distToCenterSqr(p.position())<=64;}
        @Override public void clicked(int slot,int button,ClickType type,Player user){
            if(user instanceof ServerPlayer p&&stillValid(p)&&!p.isSpectator()&&type==ClickType.PICKUP&&button==0&&getCarried().isEmpty()){
                if(slot==9&&page>0){page--;draw();}else if(slot==17&&page*9+9<offers.size()){page++;draw();}
                else if(slot>=0&&slot<9&&page*9+slot<offers.size()&&buy(p,gate,offers.get(page*9+slot)))p.closeContainer();
            }
            sendAllDataToRemote();
        }
        @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    }
}
