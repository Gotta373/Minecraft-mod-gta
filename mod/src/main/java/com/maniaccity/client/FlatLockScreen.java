package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Memorise four symbols, then repeat them on the lock. Esc abandons the attempt. */
public final class FlatLockScreen extends Screen {
    private static final String[] SYMBOLS={"I","II","III","IV"};
    private final long nonce;
    private final int[] pattern,answer;
    private final Button[] buttons=new Button[4];
    private int show,n;
    public FlatLockScreen(CompoundTag t) {
        super(Component.translatable("ui.maniaccity.flat_lock"));
        nonce=t.getLong("id"); pattern=t.getIntArray("keys"); answer=new int[pattern.length]; show=t.getInt("show");
    }
    @Override protected void init() {
        for(int i=0;i<4;i++) {
            int k=i;
            buttons[i]=addRenderableWidget(Button.builder(Component.literal(SYMBOLS[i]),b->press(k))
                .bounds(width/2-85+44*i,height/2+13,38,21).build());
            buttons[i].active=show<=0;
        }
    }
    private void press(int k) {
        if(show>0 || n>=answer.length) return;
        answer[n++]=k;
        if(n==answer.length) {
            var t=new CompoundTag(); t.putLong("id",nonce); t.putIntArray("keys",answer);
            Net.sendToServer("flat_answer",t); onClose();
        }
    }
    @Override public void tick() { if(show>0 && --show==0) for(var b:buttons) b.active=true; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics g,int mx,int my,float dt) {
        renderBackground(g);
        g.drawCenteredString(font,title,width/2,height/2-54,0xffe8c176);
        g.drawCenteredString(font,Component.translatable(show>0?"ui.maniaccity.flat_watch":"ui.maniaccity.flat_repeat"),width/2,height/2-34,0xffffff);
        String text=Arrays.stream(show>0?pattern:Arrays.copyOf(answer,n)).mapToObj(i->SYMBOLS[i]).collect(Collectors.joining("   ·   "));
        g.drawCenteredString(font,text,width/2,height/2-9,0xffa9d9f4);
        super.render(g,mx,my,dt);
    }
}
