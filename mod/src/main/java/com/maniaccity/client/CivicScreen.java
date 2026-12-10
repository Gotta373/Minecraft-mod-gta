package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * The town hall window. It knows nothing about elections or budgets: the server sends the whole screen as a list of rows
 * (heading, text, key/value, bar, button, plus/minus, button strip, candidate) and a click sends the id of the button back
 * ("civic_act"). The server answers with the next screen, so the window is always what the rules say it is.
 */
public class CivicScreen extends Screen {
    private static final int WHITE = 0xFFEAF0F8, GRAY = 0xFF8FA0B8, TEXT = 0xFFC8D2E0, WARN = 0xFFE8B84A, GOOD = 0xFF6FCF7F, BAD = 0xFFE0675F;

    private static final class Row {
        String t = "", k = "", v = "", id = "", arg = "", tag = "", bk = "";
        final List<String> a = new ArrayList<>();
        float f;
        int c = WHITE;
        boolean on, m, pl;
        final List<Row> bs = new ArrayList<>();
    }

    private record Hit(int x, int y, int w, int h, String id, String arg) {}

    private String title = "", tab = "", sub = "", fb = "";
    private boolean fbOk;
    private int fbTicks;
    private String money;
    private final List<String> tabs = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private int scroll, contentH;
    private int panelX, panelY, panelW, panelH, viewTop, viewBottom;

    public CivicScreen(CompoundTag d) {
        super(Component.translatable("civic.title"));
        apply(d, true);
    }

    public void update(CompoundTag d) {
        apply(d, false);
    }

    private static Row parse(CompoundTag t) {
        Row r = new Row();
        r.t = t.getString("t");
        r.k = t.getString("k");
        r.v = t.getString("v");
        r.id = t.getString("id");
        r.arg = t.getString("arg");
        r.tag = t.getString("tag");
        r.bk = t.getString("bk");
        r.f = t.getFloat("f");
        r.c = t.contains("c") ? t.getInt("c") : WHITE;
        r.on = t.getBoolean("on");
        r.m = t.getBoolean("m");
        r.pl = t.getBoolean("pl");
        for (Tag s : t.getList("a", Tag.TAG_STRING)) r.a.add(s.getAsString());
        for (Tag b : t.getList("b", Tag.TAG_COMPOUND)) r.bs.add(parse((CompoundTag) b));
        return r;
    }

    private void apply(CompoundTag d, boolean first) {
        String before = tab + "/" + sub;
        title = d.getString("title");
        tab = d.getString("tab");
        sub = d.getString("sub");
        money = com.maniaccity.util.Economy.display(d);
        tabs.clear();
        for (Tag t : d.getList("tabs", Tag.TAG_STRING)) tabs.add(t.getAsString());
        rows.clear();
        for (Tag t : d.getList("rows", Tag.TAG_COMPOUND)) rows.add(parse((CompoundTag) t));
        if (d.contains("fb")) {
            fb = Component.translatable(d.getString("fb")).getString();
            fbOk = d.getBoolean("fbok");
            fbTicks = 200;
        }
        if (first || !before.equals(tab + "/" + sub)) scroll = 0;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (fbTicks > 0) fbTicks--;
    }

    // ---------------------------------------------------------------- text

    private static String tr(String s) {
        return s.startsWith("@") ? Component.translatable(s.substring(1)).getString() : s;
    }

    private static String text(String k, List<String> args) {
        if (k.isEmpty()) return "";
        if (k.startsWith("=")) return k.substring(1);
        Object[] a = new Object[args.size()];
        for (int i = 0; i < a.length; i++) a[i] = tr(args.get(i));
        return Component.translatable(k, a).getString();
    }

    private String fit(String s, int maxW) {
        if (maxW <= 0) return "";
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(0, maxW - font.width(".."))) + "..";
    }

    private List<String> lines(String s, int w) {
        List<String> l = new ArrayList<>();
        for (var x : font.getSplitter().splitLines(s, Math.max(20, w), Style.EMPTY)) l.add(x.getString());
        if (l.isEmpty()) l.add("");
        return l;
    }

    // ---------------------------------------------------------------- drawing

    private void send(String id, String arg) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("arg", arg);
        t.putString("tab", tab);
        t.putString("sub", sub);
        Net.sendToServer("civic_act", t);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, boolean on, int mx, int my) {
        boolean hot = on && mx >= x && mx < x + w && my >= y && my < y + h && my >= viewTop && my < viewBottom;
        int color = on ? 0xFF2D3B52 : 0xFF262B36;
        if (hot) color = PhoneIcons.lighten(color, 26);
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        if (on) g.fill(x + 1, y + h - 1, x + w - 1, y + h, 0xFF4A6FA5);
    }

    private void hit(int x, int y, int w, int h, String id, String arg) {
        hits.add(new Hit(x, y, w, h, id, arg));
    }

    /** Lays the rows out (and draws them when draw is set). Returns the height of all of them. */
    private int layout(GuiGraphics g, int x, int top, int w, boolean draw, int mx, int my) {
        int y = top - scroll;
        for (Row r : rows) {
            int h = row(g, r, x, y, w, draw && y + 60 > viewTop && y < viewBottom, mx, my);
            y += h;
        }
        return y + scroll - top;
    }

    private int row(GuiGraphics g, Row r, int x, int y, int w, boolean draw, int mx, int my) {
        switch (r.t) {
            case "h" -> {
                if (draw) {
                    g.drawString(font, fit(text(r.k, r.a), w), x, y + 4, 0xFFFFFFFF, false);
                    g.fill(x, y + 15, x + w, y + 16, 0xFF3A4A66);
                }
                return 19;
            }
            case "p", "w" -> {
                boolean warn = r.t.equals("w");
                List<String> ls = lines((warn ? "! " : "") + text(r.k, r.a), w - 2);
                if (draw) {
                    for (int i = 0; i < ls.size(); i++) g.drawString(font, ls.get(i), x + 1, y + 2 + i * 10, warn ? WARN : TEXT, false);
                }
                return ls.size() * 10 + 5;
            }
            case "sp" -> {
                return 7;
            }
            case "kv" -> {
                if (draw) {
                    String v = tr(r.v);
                    int vw = font.width(v);
                    g.drawString(font, fit(text(r.k, r.a), w - vw - 8), x + 1, y + 2, GRAY, false);
                    g.drawString(font, v, x + w - vw - 1, y + 2, r.c, false);
                }
                return 13;
            }
            case "bar" -> {
                if (draw) {
                    int bx = x + w * 46 / 100, bw = w - w * 46 / 100;
                    g.drawString(font, fit(text(r.k, r.a), bx - x - 6), x + 1, y + 3, GRAY, false);
                    g.fill(bx, y + 1, bx + bw, y + 12, 0xFF1B2230);
                    int fw = Math.round((bw - 2) * Math.max(0.0F, Math.min(100.0F, r.f)) / 100.0F);
                    g.fill(bx + 1, y + 2, bx + 1 + fw, y + 11, r.c & 0xFFFFFFFF);
                    String v = r.v;
                    g.drawString(font, v, bx + (bw - font.width(v)) / 2, y + 3, 0xFFFFFFFF, true);
                }
                return 15;
            }
            case "btn" -> {
                if (draw) {
                    button(g, x, y, w, 16, r.on, mx, my);
                    String v = tr(r.v);
                    int vw = v.isEmpty() ? 0 : font.width(v) + 8;
                    g.drawString(font, fit(text(r.k, r.a), w - vw - 12), x + 6, y + 4, r.on ? WHITE : 0xFF7C8594, false);
                    if (!v.isEmpty()) g.drawString(font, v, x + w - font.width(v) - 6, y + 4, r.on ? r.c : 0xFF7C8594, false);
                    hit(x, y, w, 16, r.on ? r.id : "", r.arg);
                }
                return 19;
            }
            case "pm" -> {
                if (draw) {
                    int bw = 16, vx = x + w - 2 * bw - 56;
                    g.drawString(font, fit(text(r.k, r.a), vx - x - 4), x + 1, y + 4, GRAY, false);
                    button(g, vx, y, bw, 16, r.m, mx, my);
                    g.drawString(font, "-", vx + 6, y + 4, r.m ? WHITE : 0xFF7C8594, false);
                    String v = tr(r.v);
                    g.drawString(font, fit(v, 52), vx + bw + 2 + (52 - Math.min(52, font.width(v))) / 2, y + 4, 0xFFFFFFFF, false);
                    int px = x + w - bw;
                    button(g, px, y, bw, 16, r.pl, mx, my);
                    g.drawString(font, "+", px + 5, y + 4, r.pl ? WHITE : 0xFF7C8594, false);
                    hit(vx, y, bw, 16, r.m ? r.id : "", r.arg + ":-1");
                    hit(px, y, bw, 16, r.pl ? r.id : "", r.arg + ":1");
                }
                return 19;
            }
            case "bs" -> {
                if (draw) {
                    int n = Math.max(1, r.bs.size()), gap = 4, bw = (w - (n - 1) * gap) / n;
                    for (int i = 0; i < r.bs.size(); i++) {
                        Row b = r.bs.get(i);
                        int bx = x + i * (bw + gap);
                        button(g, bx, y, bw, 16, b.on, mx, my);
                        String s = fit(text(b.k, b.a), bw - 6);
                        g.drawString(font, s, bx + (bw - font.width(s)) / 2, y + 4, b.on ? WHITE : 0xFF7C8594, false);
                        hit(bx, y, bw, 16, b.on ? b.id : "", b.arg);
                    }
                }
                return 19;
            }
            case "cand" -> {
                String desc = text(r.k + ".d", r.a);
                List<String> ls = lines(desc, w - 10);
                if (draw) {
                    g.fill(x, y, x + w, y + 20 + ls.size() * 10 - 6, 0x3355688A);
                    String name = r.v.isEmpty() ? text(r.k, r.a) : r.v + " · " + text(r.k, r.a);
                    int bw = r.bk.isEmpty() ? 0 : 64;
                    String tag = r.tag.isEmpty() ? "" : " " + text(r.tag, r.a);
                    g.drawString(font, fit(name, w - bw - 14 - font.width(tag)), x + 5, y + 5, 0xFFFFFFFF, false);
                    if (!tag.isEmpty()) {
                        int nx = x + 5 + Math.min(font.width(name), w - bw - 14 - font.width(tag));
                        g.drawString(font, tag, nx, y + 5, r.tag.equals("civic.cand.dq") ? BAD : WARN, false);
                    }
                    for (int i = 0; i < ls.size(); i++) g.drawString(font, ls.get(i), x + 5, y + 17 + i * 10, TEXT, false);
                    if (bw > 0) {
                        button(g, x + w - bw - 3, y + 2, bw, 14, r.on, mx, my);
                        String s = fit(text(r.bk, r.a), bw - 4);
                        g.drawString(font, s, x + w - bw - 3 + (bw - font.width(s)) / 2, y + 5, r.on ? WHITE : 0xFF7C8594, false);
                        hit(x + w - bw - 3, y + 2, bw, 14, r.on ? r.id : "", r.arg);
                    }
                }
                return 20 + ls.size() * 10 - 6 + 4;
            }
            default -> {
                return 0;
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        hits.clear();
        panelW = Math.min(width - 12, 400);
        panelH = Math.min(height - 12, 330);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF0A0D12);
        g.fillGradient(panelX, panelY, panelX + panelW, panelY + panelH, 0xF0242C3A, 0xF0151A24);
        g.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFF4A6FA5);

        g.drawString(font, fit(Component.translatable("civic.screen.title", title).getString(), panelW - 90), panelX + 8, panelY + 7, 0xFFFFFFFF, false);
        String m = money;
        g.drawString(font, m, panelX + panelW - 8 - font.width(m), panelY + 7, 0xFF9BE59B, false);

        // tabs
        int n = Math.max(1, tabs.size()), tw = (panelW - 12) / n, ty = panelY + 20;
        for (int i = 0; i < tabs.size(); i++) {
            String id = tabs.get(i);
            int tx = panelX + 6 + i * tw;
            boolean active = id.equals(tab);
            boolean hot = mx >= tx && mx < tx + tw - 2 && my >= ty && my < ty + 15;
            int color = active ? 0xFF3A5A8A : hot ? 0xFF2F3E56 : 0xFF222B3A;
            g.fill(tx, ty, tx + tw - 2, ty + 15, color);
            if (active) g.fill(tx, ty + 14, tx + tw - 2, ty + 15, 0xFF8FB8F0);
            String label = fit(Component.translatable("civic.tab." + id).getString(), tw - 8);
            g.drawString(font, label, tx + (tw - 2 - font.width(label)) / 2, ty + 4, active ? 0xFFFFFFFF : 0xFFB5C2D6, false);
            hits.add(new Hit(tx, ty, tw - 2, 15, "#tab", id));
        }

        // content
        viewTop = panelY + 40;
        viewBottom = panelY + panelH - 20;
        int left = panelX + 8, w = panelW - 22;
        contentH = layout(g, left, viewTop, w, false, mx, my);
        int maxScroll = Math.max(0, contentH - (viewBottom - viewTop));
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        g.enableScissor(panelX, viewTop, panelX + panelW, viewBottom);
        layout(g, left, viewTop, w, true, mx, my);
        g.disableScissor();
        if (maxScroll > 0) {
            int bh = Math.max(16, (viewBottom - viewTop) * (viewBottom - viewTop) / contentH);
            int by = viewTop + (viewBottom - viewTop - bh) * scroll / maxScroll;
            g.fill(panelX + panelW - 8, viewTop, panelX + panelW - 5, viewBottom, 0xFF1B2230);
            g.fill(panelX + panelW - 8, by, panelX + panelW - 5, by + bh, 0xFF5B7FB0);
        }

        // footer: the answer of the last click
        g.fill(panelX + 6, viewBottom + 2, panelX + panelW - 6, viewBottom + 3, 0xFF2D3748);
        if (fbTicks > 0 && !fb.isEmpty()) {
            g.drawString(font, fit(fb, panelW - 20), panelX + 8, viewBottom + 7, fbOk ? GOOD : BAD, false);
        } else {
            g.drawString(font, fit(Component.translatable("civic.footer").getString(), panelW - 20), panelX + 8, viewBottom + 7, 0xFF5E6B80, false);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
                if (h.id().equals("#tab")) {
                    if (!h.arg().equals(tab)) send("nav", h.arg());
                    return true;
                }
                if (my < viewTop || my >= viewBottom) continue;
                if (h.id().isEmpty()) return true;
                send(h.id(), h.arg());
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, scroll - (int) Math.round(delta * 16.0D));
        return true;
    }
}
