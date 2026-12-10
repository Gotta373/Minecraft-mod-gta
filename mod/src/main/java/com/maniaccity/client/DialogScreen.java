package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.net.Net;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The conversation window with a citizen: portrait, name, trust, the line they say (typed out letter by letter) and the
 * options the server offers. Everything shown comes from the "dialog" packet; clicking an option sends "dialog_act".
 */
public class DialogScreen extends Screen {
    private record Option(String id, String label, int need) {}

    private static final int FACE = 40;

    private String citizenId = "", name = "", prof = "", menu = "main", text = "";
    private boolean star;
    private int trust;
    private ResourceLocation tex = new ResourceLocation(ManiacCity.MODID, "textures/entity/npc/european_middle_1.png");
    private final List<Option> options = new ArrayList<>();
    private float reveal;
    private int ticks, lockUntil;
    private boolean closing;

    // layout of this frame
    private int panelX, panelY, panelW, panelH;
    private final List<int[]> boxes = new ArrayList<>();

    public DialogScreen(CompoundTag d) {
        super(Component.translatable("gui.maniaccity.dialog"));
        apply(d);
    }

    public void update(CompoundTag d) {
        apply(d);
    }

    private void apply(CompoundTag d) {
        citizenId = d.getString("id");
        name = d.getString("name");
        prof = d.getString("prof");
        star = d.getBoolean("star");
        trust = d.getInt("trust");
        menu = d.getString("menu");
        tex = new ResourceLocation(ManiacCity.MODID, d.getString("tex"));
        Component line = Component.Serializer.fromJson(d.getString("line"));
        text = line == null ? "" : line.getString();
        reveal = 0.0F;
        options.clear();
        for (Tag t : d.getList("options", Tag.TAG_COMPOUND)) {
            CompoundTag o = (CompoundTag) t;
            String id = o.getString("id");
            String label = o.getString("label");
            options.add(new Option(id, label.isEmpty() ? "dlg.maniaccity.opt." + id : label, o.getInt("need")));
        }
        lockUntil = ticks + 3;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticks++;
        reveal += 2.2F;
    }

    @Override
    public void removed() {
        if (!closing) {
            closing = true;
            send("bye");
        }
        super.removed();
    }

    private void send(String opt) {
        CompoundTag t = new CompoundTag();
        t.putString("id", citizenId);
        t.putString("opt", opt);
        t.putString("menu", menu);
        Net.sendToServer("dialog_act", t);
    }

    private void choose(int i) {
        if (i < 0 || i >= options.size() || ticks < lockUntil) return;
        String id = options.get(i).id();
        if (id.equals("bye")) {
            onClose();
            return;
        }
        lockUntil = ticks + 4;
        send(id);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boxes.clear();
        panelW = Math.min(width - 16, 400);
        int rows = (options.size() + 1) / 2;
        int textW = panelW - FACE - 36;
        List<String> lines = new ArrayList<>();
        for (var l : font.getSplitter().splitLines(text, textW, Style.EMPTY)) lines.add(l.getString());
        int textH = Math.max(3, lines.size()) * 10;
        panelH = 14 + Math.max(FACE + 4, 14 + textH) + 8 + rows * 18 + 8;
        panelX = (width - panelW) / 2;
        panelY = height - panelH - 14;

        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF0A0D12);
        g.fillGradient(panelX, panelY, panelX + panelW, panelY + panelH, 0xF0242C3A, 0xF0151A24);
        g.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF4A6FA5);

        // portrait: the head of the skin with its hat layer
        int fx = panelX + 10, fy = panelY + 12;
        g.fill(fx - 2, fy - 2, fx + FACE + 2, fy + FACE + 2, 0xFF3A4A66);
        g.fill(fx, fy, fx + FACE, fy + FACE, 0xFF1B2230);
        RenderSystem.enableBlend();
        g.blit(tex, fx, fy, FACE, FACE, 8.0F, 8.0F, 8, 8, 64, 64);
        g.blit(tex, fx, fy, FACE, FACE, 40.0F, 8.0F, 8, 8, 64, 64);
        RenderSystem.disableBlend();

        int tx = fx + FACE + 12;
        g.drawString(font, (star ? "★ " : "") + name, tx, panelY + 6, star ? 0xFFFFD700 : 0xFFFFFFFF, false);
        String ps = Component.translatable(prof).getString();
        g.drawString(font, ps, tx + font.width(name) + (star ? font.width("★ ") : 0) + 8, panelY + 6, 0xFF8FA0B8, false);
        String ts = "♥ " + trust;
        g.drawString(font, ts, panelX + panelW - 10 - font.width(ts), panelY + 6, 0xFFFF6B8A, false);
        int bw = 50;
        g.fill(panelX + panelW - 14 - font.width(ts) - bw, panelY + 9, panelX + panelW - 14 - font.width(ts), panelY + 12, 0xFF2D3748);
        g.fill(panelX + panelW - 14 - font.width(ts) - bw, panelY + 9,
            panelX + panelW - 14 - font.width(ts) - bw + bw * Math.min(100, Math.max(0, trust)) / 100, panelY + 12, 0xFFE0577A);

        int shown = (int) reveal, ly = panelY + 22;
        for (String l : lines) {
            if (shown <= 0) break;
            String part = shown >= l.length() ? l : l.substring(0, shown);
            g.drawString(font, part, tx, ly, 0xFFEAF0F8, false);
            shown -= l.length();
            ly += 10;
        }

        int oy = panelY + 14 + Math.max(FACE + 4, 14 + textH) + 8;
        int colW = (panelW - 30) / 2;
        for (int i = 0; i < options.size(); i++) {
            Option o = options.get(i);
            int bx = panelX + 10 + (i % 2) * (colW + 10), by = oy + (i / 2) * 18;
            boolean locked = o.need() > trust;
            boolean hot = mx >= bx && mx < bx + colW && my >= by && my < by + 16;
            int color = locked ? 0xFF3C3544 : 0xFF2D3B52;
            if (hot) color = PhoneIcons.lighten(color, 24);
            g.fill(bx + 1, by, bx + colW - 1, by + 16, color);
            g.fill(bx, by + 1, bx + colW, by + 15, color);
            String label = (i + 1) + ". " + Component.translatable(o.label()).getString();
            String need = o.need() > 0 ? " ♥" + o.need() : "";
            int avail = colW - 8 - font.width(need);
            if (font.width(label) > avail) label = font.plainSubstrByWidth(label, avail - font.width("..")) + "..";
            g.drawString(font, label, bx + 5, by + 4, locked ? 0xFFB59AB8 : 0xFFFFFFFF, false);
            if (!need.isEmpty()) g.drawString(font, need, bx + colW - 4 - font.width(need), by + 4, locked ? 0xFFFF7A9A : 0xFF8FD08F, false);
            boxes.add(new int[]{bx, by, colW, 16, i});
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            if (reveal < text.length()) {
                reveal = text.length();
            }
            for (int[] b : boxes) {
                if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                    choose(b[4]);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key >= 49 && key <= 57) {
            choose(key - 49);
            return true;
        }
        if (key == 257 || key == 335 || key == 32) {
            if (reveal < text.length()) reveal = text.length();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
