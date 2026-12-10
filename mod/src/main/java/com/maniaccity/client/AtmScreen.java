package com.maniaccity.client;

import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class AtmScreen extends Screen {
    private record Pile(int slot,int face,ItemStack stack){}
    private final List<Pile> rows=new ArrayList<>();
    private final UUID token;
    private final String balance;
    private int[] counts;
    private int page;
    private boolean pending;
    private static final int W=268,H=202,N=4,INK=0xffe9f7f5,MINT=0xff85e7c4;
    public AtmScreen(CompoundTag data){
        super(Component.translatable("block.maniaccity.atm"));
        token=data.getUUID("token");balance=data.getString("balance");
        for(var el:data.getList("rows",Tag.TAG_COMPOUND)){
            var r=(CompoundTag)el;rows.add(new Pile(r.getInt("slot"),r.getInt("face"),ItemStack.of(r.getCompound("pile"))));
        }
    }
    private void button(Component title,int x,int y,int w,Runnable action,boolean enabled){
        addRenderableWidget(Button.builder(title,b->action.run()).bounds(x,y,w,18).build()).active=enabled;
    }
    private int total(){int sum=0;for(var r:rows)sum+=counts[r.slot]*r.face;return sum;}
    private void select(Pile r,int n){counts[r.slot]=n;rebuildWidgets();}
    @Override protected void init(){
        if(counts==null)counts=new int[minecraft.player.getInventory().getContainerSize()];
        int x=(width-W)/2,y=(height-H)/2;
        button(Component.literal("×"),x+W-24,y+5,18,this::onClose,true);
        for(int i=page*N;i<Math.min((page+1)*N,rows.size());i++){
            var r=rows.get(i);int py=y+53+(i%N)*23,k=counts[r.slot],max=r.stack.getCount();
            button(Component.literal("−"),x+140,py,18,()->select(r,Math.max(0,k-(hasShiftDown()?10:1))),!pending&&k>0);
            button(Component.literal("+"),x+184,py,18,()->select(r,Math.min(max,k+(hasShiftDown()?10:1))),!pending&&k<max);
            button(Component.translatable("atm.all"),x+207,py,48,()->select(r,max),!pending&&k<max);
        }
        button(Component.literal("‹"),x+8,y+147,22,()->{page--;rebuildWidgets();},page>0);
        button(Component.literal("›"),x+74,y+147,22,()->{page++;rebuildWidgets();},(page+1)*N<rows.size());
        button(Component.translatable("atm.deposit"),x+W-103,y+174,91,()->{
            pending=true;var t=new CompoundTag();t.putUUID("token",token);t.putIntArray("counts",counts);Net.sendToServer("atm",t);rebuildWidgets();
        },!pending&&total()>0);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);int x=(width-W)/2,y=(height-H)/2;
        g.fill(x-2,y-2,x+W+2,y+H+2,0xff385852);g.fillGradient(x,y,x+W,y+H,0xff162f35,0xff0c1b26);
        g.fill(x,y,x+3,y+H,0xff40bf96);g.drawString(font,"MCB  /  "+title.getString(),x+10,y+10,MINT,false);
        g.drawString(font,Component.translatable("atm.balance",balance),x+10,y+29,INK,false);
        if(rows.isEmpty())g.drawCenteredString(font,Component.translatable("atm.empty"),width/2,y+83,INK);
        for(int i=page*N;i<Math.min(rows.size(),(page+1)*N);i++){
            var r=rows.get(i);int py=y+51+i%N*23;
            g.fill(x+8,py,x+W-8,py+21,counts[r.slot]>0?0xff284d49:0xff20343c);
            g.renderItem(r.stack,x+13,py+2);
            g.drawString(font,Economy.display(r.face/100,r.face%100)+"   × "+r.stack.getCount(),x+36,py+7,INK,false);
            g.drawCenteredString(font,""+counts[r.slot],x+171,py+7,MINT);
        }
        g.drawCenteredString(font,(page+1)+" / "+Math.max(1,(rows.size()+N-1)/N),x+52,y+152,INK);
        int sum=total();g.drawString(font,Component.translatable("atm.total",Economy.display(sum/100,sum%100)),x+12,y+180,MINT,false);
        super.render(g,mx,my,pt);
    }
    @Override public boolean isPauseScreen(){return false;}
}
