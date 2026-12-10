package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Candy-bar handset: the LCD is read-only; mouse and keyboard operate the same physical keys. */
public final class KeypadScreen extends Screen {
    private enum Page { MENU, BALANCE, JOBS }
    private static final int W = 128, H = 218, INK = 0xFF253A21, LCD = 0xFFB8CA86;
    private record Key(int x, int y, int w, int h, String label, int code) {
        boolean contains(double mx, double my) { return mx >= x && mx < x+w && my >= y && my < y+h; }
    }
    private static final Key[] KEYS = {
        new Key(12,100,34,18,"OK",GLFW.GLFW_KEY_ENTER), new Key(50,96,28,13,"▲",GLFW.GLFW_KEY_UP),
        new Key(50,111,28,13,"▼",GLFW.GLFW_KEY_DOWN), new Key(82,100,34,18,"←",GLFW.GLFW_KEY_BACKSPACE),
        digit(0,0,"1",49), digit(1,0,"2",50), digit(2,0,"3",51), digit(0,1,"4",52), digit(1,1,"5",53),
        digit(2,1,"6",54), digit(0,2,"7",55), digit(1,2,"8",56), digit(2,2,"9",57),
        digit(0,3,"*",GLFW.GLFW_KEY_KP_MULTIPLY), digit(1,3,"0",48), digit(2,3,"#",'#')
    };
    private static Key digit(int col, int row, String label, int code) {
        return new Key(13 + col*35, 130 + row*18, 32, 15, label, code);
    }

    private Page page = Page.MENU;
    private int selected, job, ticks, pressed = -1, releaseAt;
    private CompoundTag data;
    private ListTag jobs;
    public KeypadScreen(CompoundTag data) {
        super(Component.translatable("item.maniaccity.phone_button"));
        update(data);
    }
    void update(CompoundTag packet) {
        data = packet;
        jobs = packet.getList("jobs", Tag.TAG_COMPOUND);
        job = Math.min(job, Math.max(0, jobs.size()-1));
    }
    private float scale() { return Math.min(1f, Math.max(.1f, Math.min((width-8f)/W, (height-8f)/H))); }
    private float left() { return (width-W*scale())/2f; }
    private float top() { return (height-H*scale())/2f; }
    private static String tr(String key, Object... args) { return Component.translatable(key, args).getString(); }
    private void text(GuiGraphics g, String s, int x, int y, int color) { g.drawString(font, s, x, y, color, false); }
    private void centered(GuiGraphics g, String s, int x, int y, int color) { text(g, s, x-font.width(s)/2, y, color); }
    private static void shell(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        g.fill(x+r,y,x+w-r,y+h,color);
        g.fill(x+2,y+2,x+w-2,y+h-2,color);
        g.fill(x,y+r,x+w,y+h-r,color);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { if (++ticks % 40 == 0) act("refresh",""); }
    private static void act(String action, String arg) {
        var t = new CompoundTag(); t.putString("a",action); t.putString("arg",arg); Net.sendToServer("action",t);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        float s=scale(), x=left(), y=top();
        g.pose().pushPose(); g.pose().translate(x,y,0); g.pose().scale(s,s,1);
        shell(g,3,3,W,H,10,0x77000000);
        shell(g,0,0,W,H,10,0xFF111B26);
        shell(g,3,2,W-6,H-5,9,0xFF344B61);
        shell(g,7,5,W-14,120,8,0xFF80929A);
        shell(g,9,7,W-18,116,6,0xFF506470);
        for(int i=0;i<7;i++) g.fill(48+i*5,10,51+i*5,13,0xFF1C2830);
        centered(g,"MC • 125",64,16,0xFFDBE2DB);
        shell(g,12,27,104,65,4,0xFF23343C);
        g.fill(16,31,112,88,LCD);
        String header = page==Page.MENU ? tr("gui.maniaccity.btnphone.menu") :
            page==Page.BALANCE ? tr("gui.maniaccity.btnphone.balance") : tr("gui.maniaccity.app.jobs");
        text(g,header,19,34,INK);
        g.renderOutline(96,35,10,5,INK); g.fill(98,37,103,39,INK); g.fill(106,36,108,39,INK);
        g.fill(18,44,110,45,INK);
        if(page==Page.MENU) {
            for(int i=0;i<2;i++) {
                int rowY=48+16*i;
                if(i==selected) g.fill(18,rowY-1,110,rowY+11,INK);
                text(g,(i+1)+" "+tr(i==0?"gui.maniaccity.btnphone.balance":"gui.maniaccity.app.jobs"),
                    21,rowY+1,i==selected?LCD:INK);
            }
        } else if(page==Page.BALANCE) {
            String amount=com.maniaccity.util.Economy.display(data);
            float fit=Math.min(1f, 90f/font.width(amount));
            g.pose().pushPose(); g.pose().translate(64,60,0); g.pose().scale(fit,fit,1);
            centered(g,amount,0,0,INK); g.pose().popPose();
        } else if(!jobs.isEmpty()) {
            var current=jobs.getCompound(job);
            var lines=font.split(Component.translatable(current.getString("name")),90);
            for(int i=0;i<Math.min(2,lines.size());i++) g.drawString(font,lines.get(i),19,47+9*i,INK,false);
            String pos=(job+1)+"/"+jobs.size();
            text(g,"$"+current.getInt("pay"),19,67,INK); text(g,pos,109-font.width(pos),67,INK);
            long wait=data.getLong("cooldown");
            text(g,wait>0?tr("gui.maniaccity.btnphone.wait",wait):"OK: "+tr("gui.maniaccity.btnphone.shift"),19,78,INK);
        }
        for(Key k:KEYS) {
            boolean down=pressed==k.code && ticks<releaseAt, hot=k.contains((mouseX-x)/s,(mouseY-y)/s);
            int bg=down?0xFF435462:hot?0xFFD3DAD8:0xFFABB8BC;
            shell(g,k.x,k.y,k.w,k.h,3,0xFF182736);
            shell(g,k.x+1,k.y+(down?2:0),k.w-2,k.h-3,3,bg);
            centered(g,k.label,k.x+k.w/2,k.y+(k.h-9)/2+(down?1:0),
                down?0xFFFFFFFF:k.code==GLFW.GLFW_KEY_ENTER?0xFF18583B:k.code==GLFW.GLFW_KEY_BACKSPACE?0xFF8B3436:0xFF203344);
        }
        for(int i=0;i<3;i++) g.fill(56+i*6,208,59+i*6,210,0xFF16232D);
        g.pose().popPose();
    }
    private void cycle(int d) {
        if(page==Page.MENU) selected=Math.floorMod(selected+d,2);
        if(page==Page.JOBS && !jobs.isEmpty()) job=Math.floorMod(job+d,jobs.size());
    }
    private boolean press(int code) {
        if(code>=GLFW.GLFW_KEY_KP_0 && code<=GLFW.GLFW_KEY_KP_9) code=GLFW.GLFW_KEY_0+code-GLFW.GLFW_KEY_KP_0;
        pressed=code; releaseAt=ticks+3;
        switch(code) {
            case GLFW.GLFW_KEY_1 -> { selected=0; page=Page.BALANCE; }
            case GLFW.GLFW_KEY_2 -> { selected=1; page=Page.JOBS; }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_4 -> cycle(-1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_6, GLFW.GLFW_KEY_8 -> cycle(1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_5, GLFW.GLFW_KEY_SPACE -> {
                if(page==Page.MENU) page=selected==0?Page.BALANCE:Page.JOBS;
                else if(page==Page.JOBS && !jobs.isEmpty() && data.getLong("cooldown")==0) act("shift",jobs.getCompound(job).getString("id"));
            }
            case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_0 -> {
                if(page==Page.MENU) onClose(); else page=Page.MENU;
            }
            default -> { return false; }
        }
        return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button==0) for(Key k:KEYS) if(k.contains((mx-left())/scale(),(my-top())/scale())) { press(k.code); return true; }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double delta) { if(delta!=0) cycle(delta>0?-1:1); return true; }
    @Override public boolean keyPressed(int key,int scan,int mods) { return press(key) || super.keyPressed(key,scan,mods); }
}
