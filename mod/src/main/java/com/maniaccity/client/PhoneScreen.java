package com.maniaccity.client;

import com.maniaccity.net.Net;
import com.maniaccity.phone.Apps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * The smartphone: a status bar with the clock and cell signal, a launcher with app icons and a dock, a Play Market
 * where apps are downloaded, and the apps themselves (messenger, social feed, jobs, bank, taxi, emergency, maps,
 * weather, online shops, small games). Everything is drawn here and clicked through a list of hit boxes rebuilt every
 * frame; the screen only shows data pushed by the server ("phone" packet) and sends back short actions.
 */
public class PhoneScreen extends Screen {
    private static final int PW = 176, PH = 266, BZ = 6;
    private static final int SW = PW - 2 * BZ, SH = PH - 2 * BZ, STATUS = 14, NAV = 17, CH = SH - STATUS - NAV;
    private static final int[] BODY = {0xFF1C2432, 0xFF173127, 0xFF2A1D42, 0xFF423414};
    private static final int[] RIM = {0xFF343E50, 0xFF254C3B, 0xFF47336B, 0xFFD4A017};
    private static final int STORE_ROW = 32;
    private static final String LAUNCHER = "#home";
    private static final String[] KINDS = {"hello", "meet", "where", "borrow", "hire", "dismiss"};
    private static final int[] KIND_COLORS = {0xFF2E7D4F, 0xFF2D5FA8, 0xFF2D5FA8, 0xFFB86A1A, 0xFF6B4FA0, 0xFF8E3B3B};
    private static final int[] AVATARS = {0xFF3F8FD0, 0xFF3FA56B, 0xFFD0803F, 0xFFA05FC0, 0xFFC0504F, 0xFF4FA8A8};
    private static final int[] ZOOMS = {120, 300, 800};

    private interface Click { void on(double mx, double my, int button); }

    private record Hit(int x, int y, int w, int h, Click action) {}

    private CompoundTag data;
    private final Deque<String> stack = new ArrayDeque<>();
    private final List<Hit> hits = new ArrayList<>();

    // layout of this frame
    private int sx, sy, cy, mx, my, pageHitStart;
    private ItemStack tip;

    // page state
    private int scroll, maxScroll, postIndex, zoom = 1, pinIndex = -1, mailIndex = -1;
    private String chatId = "";
    private PhoneGames.Game game;
    private String gameId = "";
    private int sentScore;
    private CompoundTag market;
    private final List<ItemStack> offerStacks = new ArrayList<>();

    // feedback
    private int ticks, toastUntil, lastMarketRequest = -100, lastOrders, lastApps;
    private boolean screenOff;
    private int shutoffTimer = 150;
    private final Random crackRng = new Random();
    private String toast = "";
    private boolean dragging;
    private int dragX, dragY;

    public PhoneScreen(CompoundTag data) {
        super(Component.translatable("gui.maniaccity.phone"));
        this.data = data;
        this.lastOrders = data.getInt("orders");
        this.lastApps = data.getList("apps", Tag.TAG_STRING).size();
        stack.push(LAUNCHER);
        showToast(data);
    }

    public void update(CompoundTag d) {
        int orders = d.getInt("orders");
        int apps = d.getList("apps", Tag.TAG_STRING).size();
        if (orders > lastOrders) setToast(tr("gui.maniaccity.toast.ordered"));
        if (apps > lastApps) setToast(tr("gui.maniaccity.toast.installed"));
        lastOrders = orders;
        lastApps = apps;
        this.data = d;
        showToast(d);
        if (d.contains("market")) {
            market = d.getCompound("market");
            offerStacks.clear();
            for (Tag t : market.getList("offers", Tag.TAG_COMPOUND)) {
                offerStacks.add(ItemStack.of(((CompoundTag) t).getCompound("item")));
            }
        }
        String page = stack.peek();
        if (isShop(page) && market == null && signal() > 0 && ticks - lastMarketRequest > 20) {
            lastMarketRequest = ticks;
            act("market", page);
        }
    }

    private void showToast(CompoundTag d) {
        if (!d.contains("toast")) return;
        Component c = Component.Serializer.fromJson(d.getString("toast"));
        if (c != null) setToast(c.getString());
    }

    private void setToast(String s) {
        toast = s;
        toastUntil = ticks + 60;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticks++;
        if (data.getBoolean("cracked") && !screenOff) {
            if (--shutoffTimer <= 0) {
                screenOff = true;
            }
        }
        if (game != null) {
            game.tick();
            if (game.over()) reportScore();
        }
        if (ticks % 40 == 0) act("refresh", "");
    }

    @Override
    public void removed() {
        reportScore();
        super.removed();
    }

    // ---- helpers ----

    private int px() { return (width - PW) / 2; }
    private int py() { return (height - PH) / 2; }

    private void act(String a, String arg) {
        CompoundTag t = new CompoundTag();
        t.putString("a", a);
        t.putString("arg", arg);
        Net.sendToServer("action", t);
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private int signal() { return data.getInt("signal"); }

    private boolean installed(String id) {
        for (Tag t : data.getList("apps", Tag.TAG_STRING)) if (t.getAsString().equals(id)) return true;
        return false;
    }

    private static boolean isShop(String page) {
        Apps.App a = Apps.get(page);
        return a != null && "shop".equals(a.group());
    }

    private int hour() {
        return (data.getInt("time") / 1000 + 6) % 24;
    }

    private String clock() {
        int t = data.getInt("time");
        int h = (t / 1000 + 6) % 24, m = (t % 1000) * 60 / 1000;
        return (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
    }

    private String condition() {
        if (data.getBoolean("storm")) return "storm";
        if (data.getBoolean("rain")) return "rain";
        int h = hour();
        return h >= 20 || h < 5 ? "night" : "clear";
    }

    private static String dir8(int dx, int dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        if (a < 0) a += 360.0;
        String[] n = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};
        return tr("gui.maniaccity.dir." + n[(int) Math.floor((a + 22.5) / 45.0) % 8]);
    }

    private static boolean inside(int px, int py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    private void hit(int x, int y, int w, int h, Runnable r) {
        hits.add(new Hit(x, y, w, h, (a, b, c) -> r.run()));
    }

    private void hit(int x, int y, int w, int h, Click c) {
        hits.add(new Hit(x, y, w, h, c));
    }

    /** A hit box inside a scrolled list: only the visible part reacts. */
    private void hitClip(int x, int y, int w, int h, int clipTop, int clipBottom, Runnable r) {
        int y1 = Math.max(y, clipTop), y2 = Math.min(y + h, clipBottom);
        if (y2 > y1) hit(x, y1, w, y2 - y1, r);
    }

    private void small(GuiGraphics g, String s, float x, float y, int color, float sc) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(sc, sc, 1.0F);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private void smallC(GuiGraphics g, String s, float cx, float y, int color, float sc, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0.0F);
        g.pose().scale(sc, sc, 1.0F);
        g.drawString(font, s, -font.width(s) / 2, 0, color, shadow);
        g.pose().popPose();
    }

    private String fit(String s, int pixels, float sc) {
        int max = (int) (pixels / sc);
        if (font.width(s) <= max) return s;
        return font.plainSubstrByWidth(s, max - font.width("..")) + "..";
    }

    private void rrect(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
    }

    private void disc(GuiGraphics g, int cx, int cyy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.sqrt(r * r - dy * dy + 0.5);
            g.fill(cx - w, cyy + dy, cx + w + 1, cyy + dy + 1, color);
        }
    }

    /** A modern tactile pill button with top specular sheen, bottom shade, and hover glow. */
    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int color, int textColor, Runnable r) {
        boolean hot = inside(mx, my, x, y, w, h);
        int base = hot ? PhoneIcons.lighten(color, 22) : color;
        g.fill(x + 1, y + h, x + w - 1, y + h + 1, 0x44000000);
        rrect(g, x, y, w, h, base);
        g.fill(x + 1, y, x + w - 1, y + 1, hot ? 0x55FFFFFF : 0x2EFFFFFF);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, 0x33000000);
        float sc = font.width(label) > (w - 6) ? (w - 6) / (float) font.width(label) : 1.0F;
        smallC(g, label, x + w / 2.0F, y + (h - 8 * sc) / 2.0F + 0.5F, textColor, sc, false);
        hit(x, y, w, h, r);
    }

    private int avatarColor(String name) {
        return AVATARS[Math.abs(name.hashCode()) % AVATARS.length];
    }

    private void avatar(GuiGraphics g, int x, int y, int size, String name) {
        int col = avatarColor(name);
        g.fillGradient(x + 1, y, x + size - 1, y + size, PhoneIcons.lighten(col, 20), PhoneIcons.darken(col, 16));
        g.fillGradient(x, y + 1, x + size, y + size - 1, PhoneIcons.lighten(col, 20), PhoneIcons.darken(col, 16));
        g.fill(x + 1, y, x + size - 1, y + 1, 0x44FFFFFF);
        String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        g.drawString(font, ini, x + (size - font.width(ini)) / 2, y + (size - 8) / 2 + 1, 0xFFFFFFFF, true);
    }

    private int header(GuiGraphics g, String appId, String title) {
        int col = PhoneIcons.color(appId);
        g.fillGradient(sx, cy, sx + SW, cy + 21, PhoneIcons.darken(col, 38), PhoneIcons.darken(col, 68));
        g.fill(sx, cy + 20, sx + SW, cy + 21, col);
        g.fill(sx, cy + 21, sx + SW, cy + 22, 0x44000000);
        PhoneIcons.draw(g, appId, sx + 5, cy + 3, 14);
        g.drawString(font, fit(title, SW - 72, 1.0F), sx + 23, cy + 6, 0xFFFFFFFF, true);
        return cy + 21;
    }

    private void headerRight(GuiGraphics g, String text, int color) {
        g.drawString(font, text, sx + SW - 5 - font.width(text), cy + 6, color, false);
    }

    private void scrollBar(GuiGraphics g, int top, int bottom) {
        if (maxScroll <= 0) return;
        int h = bottom - top;
        int bar = Math.max(10, h * h / (h + maxScroll));
        int y = top + (h - bar) * scroll / maxScroll;
        g.fill(sx + SW - 2, y, sx + SW - 1, y + bar, 0x88FFFFFF);
    }

    private void setScroll(int total, int view) {
        maxScroll = Math.max(0, total - view);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    // ---- navigation ----

    private void leavePage() {
        reportScore();
    }

    private void open(String page) {
        if (page.equals(stack.peek())) return;
        leavePage();
        stack.push(page);
        onEnter(page);
    }

    private void back() {
        leavePage();
        if (stack.size() > 1) stack.pop();
        onEnter(stack.peek());
    }

    private void goHome() {
        leavePage();
        stack.clear();
        stack.push(LAUNCHER);
        onEnter(LAUNCHER);
    }

    private void onEnter(String page) {
        scroll = 0;
        market = null;
        offerStacks.clear();
        game = null;
        gameId = "";
        sentScore = 0;
        pinIndex = -1;
        Apps.App a = Apps.get(page);
        if (a == null) return;
        if ("game".equals(a.group())) {
            game = PhoneGames.create(page);
            gameId = page;
        } else if ("shop".equals(a.group()) && signal() > 0) {
            lastMarketRequest = ticks;
            act("market", page);
        }
    }

    /** Sends the game's score when it beats the best one the server knows (and the one already sent). */
    private void reportScore() {
        if (game == null || gameId.isEmpty()) return;
        int s = game.score();
        int best = Math.max(data.getCompound("scores").getInt(gameId), sentScore);
        if (s > best) {
            sentScore = s;
            act("score", gameId + "|" + s);
        }
    }

    private static String appOf(String page) {
        return page.equals("chat") ? "messenger" : page.equals("mailview") ? "mail" : page;
    }

    // ---- render ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        hits.clear();
        this.mx = mouseX;
        this.my = mouseY;
        this.tip = null;
        int x = px(), y = py();
        int ti = Math.max(0, Math.min(3, data.getInt("tier")));
        // Soft ambient drop shadow behind flagship phone chassis
        g.fill(x + 4, y + 6, x + PW + 6, y + PH + 6, 0x55000000);
        g.fill(x + 2, y + 4, x + PW + 4, y + PH + 4, 0x33000000);
        // Hardware side buttons: dual volume rocker (left) + power key (right)
        g.fill(x - 3, y + 46, x - 1, y + 64, RIM[ti]);
        g.fill(x - 3, y + 70, x - 1, y + 88, RIM[ti]);
        g.fill(x + PW + 1, y + 58, x + PW + 3, y + 84, RIM[ti]);
        // Metallic outer chamfered frame + brushed highlight + dark inner bezel
        g.fill(x - 1, y + 4, x + PW + 1, y + PH - 4, RIM[ti]);
        g.fill(x + 2, y - 1, x + PW - 2, y + PH + 1, RIM[ti]);
        g.fill(x, y + 1, x + PW, y + PH - 1, BODY[ti]);
        g.fill(x + 2, y, x + PW - 2, y + 1, 0x44FFFFFF);
        g.fill(x, y + 3, x + 1, y + PH - 3, 0x26FFFFFF);
        g.fill(x + 3, y + 3, x + PW - 3, y + PH - 3, 0xFF090C12);
        // Top earpiece slit
        g.fill(x + PW / 2 - 12, y + 2, x + PW / 2 + 12, y + 3, 0xFF1F2735);
        sx = x + BZ;
        sy = y + BZ;
        cy = sy + STATUS;
        g.fill(sx, sy, sx + SW, sy + SH, 0xFF0B0F17);

        boolean cracked = data.getBoolean("cracked");
        if (cracked && screenOff) {
            // Cracked old phone randomly turned off: player must tap the Power button to turn it back on!
            g.fill(sx, sy, sx + SW, sy + SH, 0xFF05070B);
            drawCracks(g);
            int pcx = sx + SW / 2, pcy = sy + SH / 2 - 8;
            boolean hot = inside(mx, my, pcx - 22, pcy - 22, 44, 44);
            disc(g, pcx, pcy, 20, hot ? 0xFF284664 : 0xFF162436);
            disc(g, pcx, pcy, 16, 0xFF0A1018);
            g.fill(pcx - 1, pcy - 10, pcx + 1, pcy + 1, hot ? 0xFF69F0AE : 0xFF4FC3F7);
            g.drawCenteredString(font, tr("gui.maniaccity.phone.off"), pcx, pcy + 28, 0xFFE0675F);
            smallC(g, tr("gui.maniaccity.phone.tap_power"), pcx, pcy + 42, 0xFF93A4BE, 0.85F, false);
            hit(pcx - 26, pcy - 26, 52, 52, () -> {
                screenOff = false;
                shutoffTimer = 140 + crackRng.nextInt(140);
            });
            return;
        }
        String page = stack.peek();
        boolean home = LAUNCHER.equals(page);
        if (home) wallpaper(g);
        g.enableScissor(sx, cy, sx + SW, cy + CH);
        pageHitStart = hits.size();
        drawPage(g, page);
        g.disableScissor();
        drawStatus(g, home);
        drawNav(g);
        if (cracked) drawCracks(g);
        drawToast(g);
        if (tip != null) g.renderTooltip(font, tip, mouseX, mouseY);
    }



    /** Spiderweb cracked glass overlay for the starter cracked old phone. */
    private void drawCracks(GuiGraphics g) {
        int col1 = 0xAAEEF5FF, col2 = 0x66121A24;
        // Main diagonal crack from top-left impact point
        int ox = sx + 34, oy = sy + 46;
        for (int i = 0; i < 95; i++) {
            int cx1 = ox + i, cy1 = oy + (int) (i * 1.15F) + ((i / 14) % 2 == 0 ? 0 : 2);
            if (cx1 < sx + SW && cy1 < sy + SH) {
                g.fill(cx1, cy1, cx1 + 1, cy1 + 1, col1);
                g.fill(cx1 + 1, cy1, cx1 + 2, cy1 + 1, col2);
            }
        }
        // Secondary radiating fractures
        for (int i = 0; i < 42; i++) {
            int cx1 = ox - (int) (i * 0.7F), cy1 = oy + (int) (i * 0.55F);
            if (cx1 >= sx && cy1 < sy + SH) g.fill(cx1, cy1, cx1 + 1, cy1 + 1, col1);
        }
        for (int i = 0; i < 55; i++) {
            int cx1 = ox + (int) (i * 1.4F), cy1 = oy - (int) (i * 0.45F);
            if (cx1 < sx + SW && cy1 >= sy) g.fill(cx1, cy1, cx1 + 1, cy1 + 1, col1);
        }
        for (int i = 0; i < 60; i++) {
            int cx1 = ox + 40 + (int) (i * 0.85F), cy1 = oy + 46 - (int) (i * 0.25F);
            if (cx1 < sx + SW && cy1 >= sy && cy1 < sy + SH) g.fill(cx1, cy1, cx1 + 1, cy1 + 1, col1);
        }
    }

    private void drawPage(GuiGraphics g, String page) {
        if (LAUNCHER.equals(page)) {
            drawHome(g);
            return;
        }
        g.fill(sx, cy, sx + SW, cy + CH, 0xFF141A23);
        switch (page) {
            case "store" -> drawStore(g);
            case "messenger" -> drawChats(g);
            case "chat" -> drawChat(g);
            case "social" -> drawSocial(g);
            case "jobs" -> drawJobs(g);
            case "bank" -> drawBank(g);
            case "taxi" -> drawTaxi(g);
            case "sos" -> drawSos(g);
            case "maps" -> drawMaps(g);
            case "weather" -> drawWeather(g);
            case "mail" -> drawMail(g);
            case "mailview" -> drawMailView(g);
            case "city" -> drawCity(g);
            default -> {
                Apps.App a = Apps.get(page);
                if (a != null && "shop".equals(a.group())) drawShop(g, page);
                else if (a != null && "game".equals(a.group())) drawGame(g, page);
            }
        }
        Apps.App a = Apps.get(appOf(page));
        if (a != null && a.online() && signal() <= 0) drawNoSignal(g);
    }

    private void wallpaper(GuiGraphics g) {
        int h = hour();
        int top, mid, bot;
        boolean night = false;
        if (h >= 7 && h < 18) { top = 0xFF1F5FA8; mid = 0xFF4C94D6; bot = 0xFF9CD4F7; }
        else if ((h >= 18 && h < 21) || (h >= 5 && h < 7)) { top = 0xFF2B1F54; mid = 0xFF8C3B6E; bot = 0xFFF29652; }
        else { top = 0xFF070B1E; mid = 0xFF162447; bot = 0xFF2B3E6B; night = true; }
        int split = sy + (SH - NAV) / 2;
        g.fillGradient(sx, sy, sx + SW, split, top, mid);
        g.fillGradient(sx, split, sx + SW, sy + SH - NAV, mid, bot);
        // Subtle glowing horizon silhouette & atmospheric accents
        g.fillGradient(sx, sy + SH - NAV - 36, sx + SW, sy + SH - NAV, 0x00000000, 0x33080C18);
        if (night) {
            Random r = new Random(7);
            for (int i = 0; i < 24; i++) {
                int x = sx + 4 + r.nextInt(SW - 8), y = sy + 16 + r.nextInt(88);
                int alpha = ((ticks / 12 + i) % 3 == 0) ? 0xEEFFFFFF : 0x77FFFFFF;
                g.fill(x, y, x + 1, y + 1, alpha);
            }
            // Crescent moon in top-right sky
            disc(g, sx + SW - 22, sy + 28, 6, 0xFFEAF2FF);
            disc(g, sx + SW - 19, sy + 26, 5, top);
        } else {
            // Soft sunlit clouds
            rrect(g, sx + 10, sy + 24, 34, 8, 0x30FFFFFF);
            rrect(g, sx + 16, sy + 20, 22, 6, 0x26FFFFFF);
            rrect(g, sx + SW - 44, sy + 36, 32, 7, 0x28FFFFFF);
        }
    }

    private void drawStatus(GuiGraphics g, boolean home) {
        if (!home) g.fill(sx, sy, sx + SW, sy + STATUS, 0xFF0A0E15);
        g.drawString(font, clock(), sx + 5, sy + 3, 0xFFFFFFFF, home);
        // Sleek Dynamic Island pill centered in the status bar with sapphire front camera lens
        int ix = sx + SW / 2 - 17, iy = sy + 2;
        rrect(g, ix, iy, 34, 9, 0xFF05070B);
        g.fill(ix + 1, iy, ix + 33, iy + 1, 0x22FFFFFF);
        g.fill(ix + 25, iy + 3, ix + 29, iy + 7, 0xFF183663);
        g.fill(ix + 26, iy + 4, ix + 27, iy + 5, 0xFF5FA8FF);
        int bars = signal();
        for (int i = 0; i < 4; i++) {
            int h = 2 + 2 * i, x0 = sx + SW - 36 + i * 3;
            g.fill(x0, sy + 11 - h, x0 + 2, sy + 11, i < bars ? 0xFFFFFFFF : 0x55FFFFFF);
        }
        // Sleek rounded battery gauge
        rrect(g, sx + SW - 20, sy + 4, 14, 7, 0xFFD0D8E4);
        g.fill(sx + SW - 19, sy + 5, sx + SW - 7, sy + 10, 0xFF18222C);
        g.fill(sx + SW - 19, sy + 5, sx + SW - 9, sy + 10, 0xFF4CD964);
        g.fill(sx + SW - 6, sy + 6, sx + SW - 5, sy + 9, 0xFFD0D8E4);
        if (data.getInt("orders") > 0) {
            rrect(g, sx + SW - 46, sy + 4, 7, 7, 0xFFF0A830);
            g.fill(sx + SW - 43, sy + 4, sx + SW - 42, sy + 11, 0xFF8A5A10);
        }
        if (bars <= 0) smallC(g, "X", sx + SW - 50, sy + 4, 0xFFFF6B6B, 0.75F, home);
        else {
            int net = data.getInt("net");
            String label = net >= 3 ? "5G" : net == 2 ? "4G" : "2G";
            smallC(g, label, sx + SW - 51, sy + 4, net >= 3 ? 0xFF69F0AE : net == 2 ? 0xFFEAF2FF : 0xFFFFC078, 0.75F, home);
        }
    }

    private void drawNav(GuiGraphics g) {
        int y = sy + SH - NAV;
        g.fill(sx, y, sx + SW, sy + SH, 0xFF0A0E15);
        g.fill(sx, y, sx + SW, y + 1, 0x26FFFFFF);
        int third = SW / 3;
        int c1 = sx + third / 2, c2 = sx + SW / 2, c3 = sx + SW - third / 2, cc = y + NAV / 2 + 1;
        if (inside(mx, my, sx, y, third, NAV)) rrect(g, sx + 6, y + 3, third - 12, NAV - 5, 0x22FFFFFF);
        if (inside(mx, my, sx + third, y, third, NAV)) rrect(g, sx + third + 6, y + 3, third - 12, NAV - 5, 0x22FFFFFF);
        if (inside(mx, my, sx + 2 * third, y, third, NAV)) rrect(g, sx + 2 * third + 6, y + 3, third - 12, NAV - 5, 0x22FFFFFF);
        int col = 0xFFE6EDF7;
        // Back chevron
        for (int dy = -3; dy <= 3; dy++) g.fill(c1 - 2 + Math.abs(dy), cc + dy, c1 + 1 + Math.abs(dy), cc + dy + 1, col);
        // Modern home gesture pill
        rrect(g, c2 - 14, cc - 1, 28, 3, col);
        // Close X
        for (int d = -3; d <= 3; d++) {
            g.fill(c3 + d, cc + d, c3 + d + 1, cc + d + 1, col);
            g.fill(c3 + d, cc - d, c3 + d + 1, cc - d + 1, col);
        }
        hit(sx, y, third, NAV, this::back);
        hit(sx + third, y, third, NAV, this::goHome);
        hit(sx + 2 * third, y, SW - 2 * third, NAV, this::onClose);
    }

    private void drawToast(GuiGraphics g) {
        if (ticks >= toastUntil || toast.isEmpty()) return;
        String s = font.plainSubstrByWidth(toast, SW - 24);
        int w = font.width(s) + 14;
        int x = sx + (SW - w) / 2, y = sy + SH - NAV - 24;
        rrect(g, x - 1, y - 1, w + 2, 16, 0x55FFFFFF);
        rrect(g, x, y, w, 14, 0xF0182232);
        g.drawString(font, s, x + 7, y + 3, 0xFFFFFFFF, false);
    }

    // ---- home screen ----

    private void drawHome(GuiGraphics g) {
        String t = clock();
        g.pose().pushPose();
        g.pose().translate(sx + SW / 2.0F, cy + 4, 0.0F);
        g.pose().scale(2.6F, 2.6F, 1.0F);
        g.drawString(font, t, -font.width(t) / 2, 0, 0xFFFFFFFF, true);
        g.pose().popPose();
        String line = tr("gui.maniaccity.day", data.getInt("day") + 1) + "  •  " + tr("gui.maniaccity.weather." + condition())
            + " " + data.getInt("temp") + "°C";
        // Frosted glass weather & date pill under clock
        int pw = Math.min(SW - 14, font.width(line) + 14);
        int px0 = sx + (SW - pw) / 2;
        rrect(g, px0, cy + 28, pw, 13, 0x48101A2C);
        g.fill(px0 + 1, cy + 28, px0 + pw - 1, cy + 29, 0x38FFFFFF);
        g.drawCenteredString(font, fit(line, pw - 6, 1.0F), sx + SW / 2, cy + 31, 0xFFF2F6FC);
        hit(sx + 10, cy + 2, SW - 20, 42, () -> { if (installed("weather")) open("weather"); });

        List<String> grid = new ArrayList<>();
        List<String> dock = new ArrayList<>();
        for (Tag tag : data.getList("apps", Tag.TAG_STRING)) {
            String id = tag.getAsString();
            Apps.App a = Apps.get(id);
            if (a == null) continue;
            if (a.system()) dock.add(id); else grid.add(id);
        }
        if (grid.isEmpty()) {
            int yy = cy + 80;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.empty_home"), SW - 30)) {
                g.drawString(font, l, sx + 15, yy, 0xFFFFFFFF, true);
                yy += 10;
            }
        }
        for (int i = 0; i < grid.size() && i < 16; i++) {
            String id = grid.get(i);
            int ccx = sx + 20 + (i % 4) * 40, top = cy + 46 + (i / 4) * 35;
            if (inside(mx, my, ccx - 18, top - 2, 36, 35)) g.fill(ccx - 18, top - 2, ccx + 18, top + 33, 0x30FFFFFF);
            PhoneIcons.draw(g, id, ccx - 13, top, 26);
            smallC(g, fit(tr("gui.maniaccity.app." + id), 38, 0.7F), ccx, top + 28, 0xFFFFFFFF, 0.7F, true);
            hit(ccx - 18, top - 2, 36, 35, () -> open(id));
        }
        // Frosted-glass bottom dock with subtle highlight rim
        rrect(g, sx + 4, cy + CH - 31, SW - 8, 29, 0x68101826);
        g.fill(sx + 5, cy + CH - 31, sx + SW - 5, cy + CH - 30, 0x44FFFFFF);
        int nd = Math.max(1, Math.min(6, dock.size()));
        int sp = SW / nd, isz = Math.min(22, sp - 4);
        for (int i = 0; i < dock.size() && i < 6; i++) {
            String id = dock.get(i);
            int ccx = sx + sp / 2 + i * sp, itop = cy + CH - 27 + (22 - isz) / 2;
            if (inside(mx, my, ccx - sp / 2, cy + CH - 29, sp, 26)) g.fill(ccx - sp / 2 + 1, cy + CH - 29, ccx + sp / 2 - 1, cy + CH - 3, 0x33FFFFFF);
            PhoneIcons.draw(g, id, ccx - isz / 2, itop, isz);
            int unread = id.equals("mail") ? data.getInt("unread") : id.equals("messenger") ? unreadChats() : 0;
            if (unread > 0) {
                g.fill(ccx + isz / 2 - 6, itop - 2, ccx + isz / 2 + 3, itop + 6, 0xFFE5534B);
                smallC(g, String.valueOf(Math.min(9, unread)), ccx + isz / 2 - 1.5F, itop - 1, 0xFFFFFFFF, 0.75F, false);
            }
            hit(ccx - sp / 2, cy + CH - 29, sp, 26, () -> open(id));
        }
    }

    // ---- Play Market ----

    private void drawStore(GuiGraphics g) {
        int top = header(g, "store", tr("gui.maniaccity.app.store"));
        headerRight(g, com.maniaccity.util.Economy.display(data), 0xFF7CFC00);
        int cap = data.getInt("cap"), used = data.getInt("used");
        g.fill(sx, top, sx + SW, top + 14, 0xFF1B2330);
        g.drawString(font, tr("gui.maniaccity.store.storage", used, cap), sx + 5, top + 3, 0xFF9FB0C8, false);
        int bx = sx + SW - 48;
        g.fill(bx, top + 5, bx + 42, top + 9, 0xFF2D3748);
        g.fill(bx, top + 5, bx + 42 * Math.min(used, Math.max(1, cap)) / Math.max(1, cap), top + 9, used >= cap ? 0xFFE5534B : 0xFF4CAF50);
        int listTop = top + 14;
        String[] groups = {"app", "shop", "game"};
        ListTag catalog = data.getList("catalog", Tag.TAG_COMPOUND);
        int total = 0;
        List<Object[]> rows = new ArrayList<>();
        for (String grp : groups) {
            boolean first = true;
            for (Tag tag : catalog) {
                CompoundTag e = (CompoundTag) tag;
                Apps.App a = Apps.get(e.getString("id"));
                if (a == null || !a.group().equals(grp)) continue;
                if (first) { rows.add(new Object[]{"section", grp}); total += 14; first = false; }
                rows.add(new Object[]{"app", e});
                total += STORE_ROW;
            }
        }
        setScroll(total, cy + CH - listTop);
        g.enableScissor(sx, listTop, sx + SW, cy + CH);
        int yy = listTop - scroll;
        for (Object[] r : rows) {
            if ("section".equals(r[0])) {
                if (yy + 14 > listTop && yy < cy + CH) {
                    g.drawString(font, tr("gui.maniaccity.store." + r[1]), sx + 6, yy + 4, 0xFF6FA8FF, false);
                }
                yy += 14;
                continue;
            }
            CompoundTag e = (CompoundTag) r[1];
            String id = e.getString("id");
            boolean have = e.getBoolean("have");
            int price = e.getInt("price");
            if (yy + STORE_ROW > listTop && yy < cy + CH) {
                g.fill(sx + 4, yy + STORE_ROW - 1, sx + SW - 4, yy + STORE_ROW, 0xFF1F2733);
                PhoneIcons.draw(g, id, sx + 5, yy + 4, 22);
                g.drawString(font, fit(tr("gui.maniaccity.app." + id), 70, 1.0F), sx + 32, yy + 4, 0xFFFFFFFF, false);
                int ly = yy + 15;
                String desc = tr("gui.maniaccity.app." + id + ".desc");
                int shown = 0;
                for (FormattedCharSequence l : font.split(Component.literal(desc), 104)) {
                    if (shown++ >= 2) break;
                    g.pose().pushPose();
                    g.pose().translate(sx + 32, ly, 0.0F);
                    g.pose().scale(0.7F, 0.7F, 1.0F);
                    g.drawString(font, l, 0, 0, 0xFF8FA0B8, false);
                    g.pose().popPose();
                    ly += 7;
                }
                int bxx = sx + SW - 56, byy = yy + 8;
                if (have) {
                    int by2 = byy;
                    button(g, bxx, by2, 36, 15, tr("gui.maniaccity.store.open"), 0xFF2D3B52, 0xFFFFFFFF, () -> open(id));
                    button(g, bxx + 38, by2, 14, 15, "x", 0xFF6B2D2D, 0xFFFFFFFF, () -> act("uninstall", id));
                    clipLast(listTop, cy + CH);
                } else {
                    String label = price > 0 ? "$" + price : tr("gui.maniaccity.store.install");
                    button(g, bxx, byy, 52, 15, label, price > 0 ? 0xFF1C6BC4 : 0xFF1E8E5A, 0xFFFFFFFF, () -> act("install", id));
                    clipLast(listTop, cy + CH);
                }
            }
            yy += STORE_ROW;
        }
        g.disableScissor();
        scrollBar(g, listTop, cy + CH);
    }

    /** Trims the hit boxes of the buttons just added to the visible part of a list. */
    private void clipLast(int top, int bottom) {
        for (int i = hits.size() - 1; i >= 0 && i >= hits.size() - 2; i--) {
            Hit h = hits.get(i);
            if (h.y() < top || h.y() + h.h() > bottom) {
                int y1 = Math.max(h.y(), top), y2 = Math.min(h.y() + h.h(), bottom);
                hits.remove(i);
                if (y2 > y1) hits.add(i, new Hit(h.x(), y1, h.w(), y2 - y1, h.action()));
            }
        }
    }

    // ---- messenger ----

    private int unreadChats() {
        int n = 0;
        for (Tag t : data.getList("contacts", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getBoolean("unread")) n++;
        return n;
    }

    private void drawChats(GuiGraphics g) {
        int top = header(g, "messenger", tr("gui.maniaccity.app.messenger"));
        ListTag cs = data.getList("contacts", Tag.TAG_COMPOUND);
        if (cs.isEmpty()) {
            int yy = top + 14;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.no_contacts"), SW - 16)) {
                g.drawString(font, l, sx + 8, yy, 0xFFA0AEC0, false);
                yy += 10;
            }
            return;
        }
        setScroll(cs.size() * 30, cy + CH - top);
        g.enableScissor(sx, top, sx + SW, cy + CH);
        for (int i = 0; i < cs.size(); i++) {
            CompoundTag c = cs.getCompound(i);
            int ry = top - scroll + i * 30;
            if (ry + 30 < top || ry > cy + CH) continue;
            boolean hot = inside(mx, my, sx, ry, SW, 30) && my >= top;
            if (hot) g.fill(sx, ry, sx + SW, ry + 30, 0xFF1D2531);
            String name = c.getString("name");
            boolean unr = c.getBoolean("unread");
            avatar(g, sx + 6, ry + 4, 22, name);
            if (unr) rrect(g, sx + 22, ry + 3, 7, 7, 0xFF3BD16F);
            g.drawString(font, fit(name, 80, 1.0F), sx + 34, ry + 6, 0xFFFFFFFF, false);
            ListTag th = c.getList("thread", Tag.TAG_COMPOUND);
            if (!th.isEmpty()) {
                CompoundTag m = th.getCompound(th.size() - 1);
                String txt = (m.getBoolean("mine") ? "> " : "") + msgText(m);
                small(g, fit(txt, 100, 0.75F), sx + 34, ry + 18, unr ? 0xFFE2E8F0 : 0xFF8FA0B8, 0.75F);
            }
            int trust = c.getInt("trust");
            if (trust >= 0) {
                String ts = "♥ " + trust;
                g.drawString(font, ts, sx + SW - 8 - font.width(ts), ry + 11, 0xFFFF6B8A, false);
            }
            g.fill(sx + 6, ry + 29, sx + SW - 6, ry + 30, 0xFF1F2733);
            String id = c.getString("id");
            hitClip(sx, ry, SW, 30, top, cy + CH, () -> { chatId = id; open("chat"); act("chatread", id); });
        }
        g.disableScissor();
        scrollBar(g, top, cy + CH);
    }

    private static String msgText(CompoundTag m) {
        String arg = m.getString("arg");
        return arg.isEmpty() ? tr(m.getString("key")) : tr(m.getString("key"), arg);
    }

    private CompoundTag findContact() {
        for (Tag t : data.getList("contacts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            if (c.getString("id").equals(chatId)) return c;
        }
        return null;
    }

    private void drawChat(GuiGraphics g) {
        CompoundTag c = findContact();
        if (c == null) {
            back();
            return;
        }
        String name = c.getString("name");
        int top = header(g, "messenger", name);
        int trust = c.getInt("trust");
        int xw = sx + SW - 18;
        if (trust >= 0) {
            String ts = "♥ " + trust;
            g.drawString(font, ts, xw - 4 - font.width(ts), cy + 6, 0xFFFF9BB0, false);
        }
        button(g, xw, cy + 3, 14, 14, "x", 0xFF6B2D2D, 0xFFFFFFFF, () -> { act("forget", chatId); back(); });
        String offer = c.getString("offer");
        int baseChips = cy + CH - 56;
        int chipsTop = offer.isEmpty() ? baseChips : baseChips - 19;
        int yb = chipsTop - 4;
        ListTag th = c.getList("thread", Tag.TAG_COMPOUND);
        g.enableScissor(sx, top, sx + SW, chipsTop);
        for (int i = th.size() - 1; i >= 0; i--) {
            CompoundTag m = th.getCompound(i);
            boolean mine = m.getBoolean("mine");
            List<FormattedCharSequence> lines = font.split(Component.literal(msgText(m)), 112);
            int w = 0;
            for (FormattedCharSequence l : lines) w = Math.max(w, font.width(l));
            int h = lines.size() * 9 + 5;
            int yt = yb - h;
            if (yt < top - 20) break;
            int bx = mine ? sx + SW - 6 - (w + 8) : sx + 6;
            rrect(g, bx, yt, w + 8, h, mine ? 0xFF2E6B3E : 0xFF334055);
            int ly = yt + 3;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, bx + 4, ly, 0xFFFFFFFF, false);
                ly += 9;
            }
            yb = yt - 3;
        }
        g.disableScissor();
        g.fill(sx, chipsTop - 1, sx + SW, chipsTop, 0xFF1F2733);
        if (!offer.isEmpty()) {
            String yesLbl = offer.equals("hangout") ? tr("gui.maniaccity.sms.offer_yes") : tr("gui.maniaccity.sms.offer_pay", c.getInt("offerAmt"));
            button(g, sx + 4, chipsTop + 2, 74, 15, yesLbl, 0xFF287D4C, 0xFFFFFFFF, () -> act("msg", chatId + "|offer_yes"));
            button(g, sx + 82, chipsTop + 2, 74, 15, tr("gui.maniaccity.sms.offer_no"), 0xFF7A2E34, 0xFFFFFFFF, () -> act("msg", chatId + "|offer_no"));
        }
        for (int i = 0; i < KINDS.length; i++) {
            String k = KINDS[i];
            int bx = sx + 4 + (i % 2) * 78, by = baseChips + 3 + (i / 2) * 17;
            button(g, bx, by, 74, 15, tr("gui.maniaccity.sms." + k), KIND_COLORS[i], 0xFFFFFFFF, () -> act("msg", chatId + "|" + k));
        }
    }

    // ---- social feed ----

    private void drawSocial(GuiGraphics g) {
        int top = header(g, "social", tr("gui.maniaccity.app.social"));
        ListTag feed = data.getList("feed", Tag.TAG_COMPOUND);
        if (feed.isEmpty()) {
            int yy = top + 14;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.no_posts"), SW - 16)) {
                g.drawString(font, l, sx + 8, yy, 0xFFA0AEC0, false);
                yy += 10;
            }
            return;
        }
        postIndex = Math.max(0, Math.min(postIndex, feed.size() - 1));
        CompoundTag p = feed.getCompound(postIndex);
        String name = p.getString("name");
        avatar(g, sx + 6, top + 4, 16, name);
        g.drawString(font, "★ " + fit(name, 110, 1.0F), sx + 26, top + 4, 0xFFFFD700, false);
        small(g, tr("gui.maniaccity.day", p.getInt("day") + 1), sx + 26, top + 14, 0xFF8FA0B8, 0.75F);
        drawPhoto(g, sx + 4, top + 24, 152, 88, p.getInt("seed"), p.getInt("cap") < 0);
        int cap = p.getInt("cap");
        Component text = cap < 0 ? Component.translatable("social.maniaccity.memorial", name)
            : cap >= 100 ? Component.translatable("social.maniaccity.news." + (cap - 100))
            : Component.translatable("social.maniaccity.caption." + cap);
        int yy = top + 116, shown = 0;
        for (FormattedCharSequence l : font.split(text, SW - 12)) {
            if (shown++ >= 3) break;
            g.drawString(font, l, sx + 6, yy, 0xFFFFFFFF, false);
            yy += 9;
        }
        int by = cy + CH - 22;
        smallC(g, (postIndex + 1) + " / " + feed.size(), sx + SW / 2.0F, by - 10, 0xFF6F7F96, 0.8F, false);
        button(g, sx + 4, by, 18, 16, "<", 0xFF2D3B52, 0xFFFFFFFF, () -> postIndex--);
        button(g, sx + 24, by, 18, 16, ">", 0xFF2D3B52, 0xFFFFFFFF, () -> postIndex++);
        boolean liked = p.getBoolean("liked");
        button(g, sx + 46, by, 44, 16, (liked ? "♥ " : "♡ ") + p.getInt("likes"), liked ? 0xFFB03060 : 0xFF2D3B52, 0xFFFFFFFF,
            () -> act("like", String.valueOf(p.getInt("id"))));
        button(g, sx + 94, by, 62, 16, tr(p.getBoolean("follow") ? "gui.maniaccity.unfollow" : "gui.maniaccity.follow"),
            p.getBoolean("follow") ? 0xFF4A5568 : 0xFF2D5FA8, 0xFFFFFFFF, () -> act("follow", p.getString("author")));
    }

    /** The "photo" is drawn from the post seed: sky, sun, skyline and a posing figure. */
    private void drawPhoto(GuiGraphics g, int x, int y, int w, int h, int seed, boolean memorial) {
        Random r = new Random(seed);
        int sky1 = memorial ? 0xFF303030 : 0xFF000000 | (r.nextInt(120) << 16) | (80 + r.nextInt(120) << 8) | (150 + r.nextInt(100));
        int sky2 = memorial ? 0xFF1A1A1A : 0xFF000000 | (180 + r.nextInt(70) << 16) | (120 + r.nextInt(100) << 8) | (r.nextInt(150));
        g.fillGradient(x, y, x + w, y + h, sky1, sky2);
        int sunX = x + 15 + r.nextInt(w - 40), sunY = y + 8 + r.nextInt(25);
        g.fill(sunX, sunY, sunX + 14, sunY + 14, memorial ? 0xFFCCCCCC : 0xFFFFE066);
        int base = y + h - 24;
        for (int i = 0; i < 9; i++) {
            int bx = x + i * (w / 9), bh = 10 + r.nextInt(38);
            g.fill(bx, base - bh, bx + w / 9 - 2, base, memorial ? 0xFF222222
                : 0xFF000000 | (30 + r.nextInt(60) << 16) | (30 + r.nextInt(60) << 8) | (50 + r.nextInt(80)));
        }
        g.fill(x, base, x + w, y + h, memorial ? 0xFF111111 : 0xFF3C3C46);
        int fx = x + 30 + r.nextInt(w - 60);
        int shirt = memorial ? 0xFF777777 : 0xFF000000 | (r.nextInt(256) << 16) | (r.nextInt(256) << 8) | r.nextInt(256);
        g.fill(fx, base - 26, fx + 10, base - 8, shirt);
        g.fill(fx + 1, base - 36, fx + 9, base - 27, 0xFFE0B48C);
        g.fill(fx, base - 8, fx + 4, base, 0xFF222233);
        g.fill(fx + 6, base - 8, fx + 10, base, 0xFF222233);
        if (memorial) {
            g.fill(fx + 20, base - 6, fx + 23, base, 0xFFFFFFFF);
            g.fill(fx + 21, base - 9, fx + 22, base - 6, 0xFFFFAA33);
        } else {
            g.fill(fx - 6, base - 24, fx - 1, base - 20, 0xFF111111);
        }
    }

    // ---- jobs, bank, taxi, emergency ----

    private void drawJobs(GuiGraphics g) {
        int top = header(g, "jobs", tr("gui.maniaccity.app.jobs"));
        ListTag jobs = data.getList("jobs", Tag.TAG_COMPOUND);
        long cd = data.getLong("cooldown");
        int view = cy + CH - top - (cd > 0 ? 16 : 0);
        setScroll(jobs.size() * 30 + 4, view);
        g.enableScissor(sx, top, sx + SW, top + view);
        for (int i = 0; i < jobs.size(); i++) {
            CompoundTag j = jobs.getCompound(i);
            int ry = top + 4 - scroll + i * 30;
            if (ry + 28 < top || ry > top + view) continue;
            boolean hot = inside(mx, my, sx + 4, ry, SW - 8, 28) && my < top + view;
            rrect(g, sx + 4, ry, SW - 8, 28, hot ? 0xFF243044 : 0xFF1B2330);
            PhoneIcons.draw(g, "jobs", sx + 8, ry + 3, 22);
            g.drawString(font, fit(tr(j.getString("name")), 78, 1.0F), sx + 36, ry + 5, 0xFFFFFFFF, false);
            small(g, tr("gui.maniaccity.job_pay", j.getInt("pay")), sx + 36, ry + 17, 0xFF7CFC00, 0.8F);
            String lv = j.getBoolean("field") ? "+$" + (j.contains("bonus") ? j.getInt("bonus") : 60) : "Lv " + j.getInt("level");
            g.drawString(font, lv, sx + SW - 10 - font.width(lv), ry + 10, 0xFFE8B04A, false);
            String id = j.getString("id");
            hitClip(sx + 4, ry, SW - 8, 28, top, top + view, () -> {
                act("shift", id);
                if (j.getBoolean("field")) onClose();
            });
        }
        g.disableScissor();
        if (cd > 0) {
            g.fill(sx, cy + CH - 16, sx + SW, cy + CH, 0xFF3A2A10);
            g.drawCenteredString(font, tr("gui.maniaccity.shift_wait", cd), sx + SW / 2, cy + CH - 12, 0xFFFFAA55);
        }
    }

    private void drawBank(GuiGraphics g) {
        int top = header(g, "bank", tr("gui.maniaccity.app.bank"));
        int cx = sx + 8, cw = SW - 16;
        g.fillGradient(cx, top + 8, cx + cw, top + 78, 0xFF2478D8, 0xFF0E3A78);
        g.fill(cx + 1, top + 8, cx + cw - 1, top + 9, 0x55FFFFFF);
        small(g, "MANIAC BANK", cx + 8, top + 14, 0xFFFFD866, 0.9F);
        g.fill(cx + 8, top + 26, cx + 24, top + 36, 0xFFE0B040);
        g.fill(cx + 8, top + 30, cx + 24, top + 31, 0xFF8A6A10);
        g.pose().pushPose();
        g.pose().translate(cx + 8, top + 44, 0.0F);
        g.pose().scale(1.7F, 1.7F, 1.0F);
        g.drawString(font, com.maniaccity.util.Economy.display(data), 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        Minecraft mc = Minecraft.getInstance();
        String owner = mc.player == null ? "" : mc.player.getName().getString().toUpperCase();
        small(g, tr("gui.maniaccity.balance"), cx + 8, top + 62, 0xFFB8D0F0, 0.75F);
        small(g, fit(owner, 70, 0.8F), cx + cw - 8 - Math.min(70, font.width(owner) * 0.8F), top + 62, 0xFFFFFFFF, 0.8F);
        button(g, cx, top + 90, cw, 26, tr("gui.maniaccity.lottery", data.getInt("lottery")), 0xFF2E7D4F, 0xFFFFFFFF, () -> act("lottery", ""));
        if (data.getInt("orders") > 0) {
            g.drawString(font, fit(tr("gui.maniaccity.orders", data.getInt("orders"), data.getInt("arrives")), SW - 16, 1.0F),
                sx + 8, top + 124, 0xFFE0A030, false);
        }
    }

    private void drawTaxi(GuiGraphics g) {
        int top = header(g, "taxi", tr("gui.maniaccity.app.taxi"));
        ListTag taxi = data.getList("taxi", Tag.TAG_COMPOUND);
        setScroll(taxi.size() * 26 + 4, cy + CH - top);
        g.enableScissor(sx, top, sx + SW, cy + CH);
        for (int i = 0; i < taxi.size(); i++) {
            CompoundTag t = taxi.getCompound(i);
            int ry = top + 4 - scroll + i * 26;
            if (ry + 24 < top || ry > cy + CH) continue;
            boolean hot = inside(mx, my, sx + 4, ry, SW - 8, 24) && my >= top;
            rrect(g, sx + 4, ry, SW - 8, 24, hot ? 0xFF243044 : 0xFF1B2330);
            PhoneIcons.draw(g, "maps", sx + 8, ry + 4, 16);
            g.drawString(font, fit(tr(t.getString("key")), 80, 1.0F), sx + 28, ry + 8, 0xFFFFFFFF, false);
            String pr = "$" + t.getInt("price");
            g.drawString(font, pr, sx + SW - 10 - font.width(pr), ry + 8, 0xFF7CFC00, false);
            final int idx = i;
            hitClip(sx + 4, ry, SW - 8, 24, top, cy + CH, () -> act("taxi", String.valueOf(idx)));
        }
        g.disableScissor();
        scrollBar(g, top, cy + CH);
    }

    private void drawSos(GuiGraphics g) {
        int top = header(g, "sos", tr("gui.maniaccity.app.sos"));
        String[] svc = {"police", "fire", "ambulance", "lawyer"};
        int[] cols = {0xFF1E4FA8, 0xFFC4511C, 0xFF2E8B57, 0xFF6B4FA0};
        for (int i = 0; i < 4; i++) {
            String s = svc[i];
            int by = top + 10 + i * 44;
            boolean hot = inside(mx, my, sx + 8, by, SW - 16, 38);
            rrect(g, sx + 8, by, SW - 16, 38, hot ? PhoneIcons.lighten(cols[i], 22) : cols[i]);
            g.drawCenteredString(font, tr("phone.maniaccity." + s), sx + SW / 2, by + 15, 0xFFFFFFFF);
            hit(sx + 8, by, SW - 16, 38, () -> act("call", s));
        }
    }

    // ---- maps ----

    private void drawMaps(GuiGraphics g) {
        int top = header(g, "maps", tr("gui.maniaccity.app.maps"));
        int mx0 = sx + 6, my0 = top + 6, size = 148, half = size / 2;
        int ccx = mx0 + half, ccy = my0 + half;
        g.fill(mx0 - 1, my0 - 1, mx0 + size + 1, my0 + size + 1, 0xFF3A4A5E);
        g.fill(mx0, my0, mx0 + size, my0 + size, 0xFF1D3326);
        for (int i = 1; i < 4; i++) {
            g.fill(mx0 + i * size / 4, my0, mx0 + i * size / 4 + 1, my0 + size, 0xFF26402F);
            g.fill(mx0, my0 + i * size / 4, mx0 + size, my0 + i * size / 4 + 1, 0xFF26402F);
        }
        g.drawString(font, "N", ccx - 2, my0 + 2, 0xFFFF8080, false);
        int range = ZOOMS[zoom];
        List<Object[]> pins = new ArrayList<>();
        ListTag taxi = data.getList("taxi", Tag.TAG_COMPOUND);
        for (Tag t : taxi) {
            CompoundTag e = (CompoundTag) t;
            pins.add(new Object[]{e.getString("key"), e.getInt("dx"), e.getInt("dz"), false});
        }
        if (data.contains("twd")) pins.add(new Object[]{"gui.maniaccity.map.tower", data.getInt("twx"), data.getInt("twz"), true});
        for (int i = 0; i < pins.size(); i++) {
            Object[] p = pins.get(i);
            int dx = (Integer) p[1], dz = (Integer) p[2];
            boolean tower = (Boolean) p[3];
            double sc = (half - 5) / (double) range;
            double fx = dx * sc, fz = dz * sc;
            boolean far = Math.abs(fx) > half - 5 || Math.abs(fz) > half - 5;
            if (far) {
                double k = (half - 5) / Math.max(Math.abs(fx), Math.abs(fz));
                fx *= k;
                fz *= k;
            }
            int pxx = ccx + (int) fx, pyy = ccy + (int) fz;
            int col = tower ? (far ? 0xFF4A8FA8 : 0xFF33D6FF) : (far ? 0xFF8A6A3A : 0xFFFFA43A);
            if (tower) {
                g.fill(pxx - 1, pyy - 3, pxx + 2, pyy + 4, col);
                g.fill(pxx - 3, pyy - 1, pxx + 4, pyy + 2, col);
            } else {
                g.fill(pxx - 2, pyy - 2, pxx + 3, pyy + 3, col);
            }
            if (i == pinIndex) {
                g.fill(pxx - 4, pyy - 4, pxx + 5, pyy - 3, 0xFFFFFFFF);
                g.fill(pxx - 4, pyy + 4, pxx + 5, pyy + 5, 0xFFFFFFFF);
                g.fill(pxx - 4, pyy - 4, pxx - 3, pyy + 5, 0xFFFFFFFF);
                g.fill(pxx + 4, pyy - 4, pxx + 5, pyy + 5, 0xFFFFFFFF);
            }
            final int idx = i;
            hit(pxx - 4, pyy - 4, 9, 9, () -> pinIndex = idx);
        }
        g.fill(ccx - 2, ccy - 2, ccx + 3, ccy + 3, 0xFFFFFFFF);
        g.fill(ccx - 1, ccy - 1, ccx + 2, ccy + 2, 0xFFE5534B);
        int ty = my0 + size + 4;
        g.drawString(font, "X " + data.getInt("px") + "  Y " + data.getInt("py") + "  Z " + data.getInt("pz"), sx + 6, ty, 0xFFD0DAE8, false);
        if (pinIndex >= 0 && pinIndex < pins.size()) {
            Object[] p = pins.get(pinIndex);
            int dx = (Integer) p[1], dz = (Integer) p[2];
            int dist = (int) Math.sqrt((double) dx * dx + (double) dz * dz);
            g.drawString(font, fit(tr((String) p[0]) + "  " + dist + " m " + dir8(dx, dz), SW - 12, 1.0F), sx + 6, ty + 11, 0xFFFFC66B, false);
        } else {
            small(g, tr("gui.maniaccity.map.hint"), sx + 6, ty + 12, 0xFF6F7F96, 0.8F);
        }
        button(g, sx + SW - 40, cy + CH - 17, 16, 14, "-", 0xFF2D3B52, 0xFFFFFFFF, () -> zoom = Math.min(ZOOMS.length - 1, zoom + 1));
        button(g, sx + SW - 22, cy + CH - 17, 16, 14, "+", 0xFF2D3B52, 0xFFFFFFFF, () -> zoom = Math.max(0, zoom - 1));
        small(g, tr("gui.maniaccity.map.range", range), sx + SW - 100, cy + CH - 13, 0xFF6F7F96, 0.8F);
    }

    // ---- weather ----

    private void drawWeather(GuiGraphics g) {
        int top = header(g, "weather", tr("gui.maniaccity.app.weather"));
        String cond = condition();
        int cx = sx + SW / 2, iy = top + 38;
        g.fillGradient(sx, top, sx + SW, top + 86, cond.equals("night") ? 0xFF0C1330 : cond.equals("clear") ? 0xFF2E7BC4 : 0xFF3C4654,
            cond.equals("night") ? 0xFF1B2A55 : cond.equals("clear") ? 0xFF7FB8EE : 0xFF5C6878);
        switch (cond) {
            case "clear" -> {
                disc(g, cx, iy, 11, 0xFFFFE066);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    int rx = cx + (int) Math.round(Math.cos(a) * 17), ry = iy + (int) Math.round(Math.sin(a) * 17);
                    g.fill(rx - 1, ry - 1, rx + 2, ry + 2, 0xFFFFE066);
                }
            }
            case "night" -> {
                disc(g, cx, iy, 11, 0xFFEEE8C0);
                disc(g, cx + 6, iy - 3, 10, 0xFF142048);
            }
            default -> {
                int cloud = cond.equals("storm") ? 0xFF5A6070 : 0xFF9AA6B8;
                disc(g, cx - 11, iy + 2, 8, cloud);
                disc(g, cx + 1, iy - 5, 11, cloud);
                disc(g, cx + 13, iy + 3, 7, cloud);
                g.fill(cx - 11, iy + 2, cx + 14, iy + 10, cloud);
                for (int i = 0; i < 5; i++) {
                    int dx = cx - 14 + i * 7, dy = iy + 14 + ((ticks / 2 + i * 5) % 12);
                    g.fill(dx, dy, dx + 1, dy + 4, 0xFF6FB6FF);
                }
                if (cond.equals("storm")) {
                    g.fill(cx - 1, iy + 8, cx + 3, iy + 14, 0xFFFFE066);
                    g.fill(cx - 4, iy + 13, cx + 1, iy + 17, 0xFFFFE066);
                    g.fill(cx - 2, iy + 16, cx + 1, iy + 24, 0xFFFFE066);
                }
            }
        }
        String temp = data.getInt("temp") + "°C";
        g.pose().pushPose();
        g.pose().translate(cx, top + 92, 0.0F);
        g.pose().scale(2.4F, 2.4F, 1.0F);
        g.drawString(font, temp, -font.width(temp) / 2, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
        g.drawCenteredString(font, tr("gui.maniaccity.weather." + cond), cx, top + 114, 0xFFE8EEF8);
        g.drawCenteredString(font, tr("gui.maniaccity.day", data.getInt("day") + 1) + "  " + clock(), cx, top + 128, 0xFF9FB0C8);
        g.drawCenteredString(font, tr("gui.maniaccity.weather.signal", signal()), cx, top + 142, 0xFF9FB0C8);
    }

    // ---- online shops ----

    private void drawShop(GuiGraphics g, String id) {
        int top = header(g, id, tr("gui.maniaccity.app." + id));
        headerRight(g, com.maniaccity.util.Economy.display(data), 0xFF7CFC00);
        boolean ready = market != null && id.equals(market.getString("id"));
        int orders = data.getInt("orders");
        int footer = orders > 0 ? 12 : 0;
        g.fill(sx, top, sx + SW, top + 12, 0xFF1B2330);
        if (ready) {
            small(g, tr("gui.maniaccity.shop.courier", market.getInt("delay"), market.getInt("fee")), sx + 5, top + 3, 0xFF9FB0C8, 0.85F);
        } else {
            small(g, tr("gui.maniaccity.shop.loading"), sx + 5, top + 3, 0xFF9FB0C8, 0.85F);
        }
        int listTop = top + 12;
        int viewBottom = cy + CH - footer;
        ListTag offers = ready ? market.getList("offers", Tag.TAG_COMPOUND) : new ListTag();
        setScroll(offers.size() * 24, viewBottom - listTop);
        g.enableScissor(sx, listTop, sx + SW, viewBottom);
        for (int i = 0; i < offers.size() && i < offerStacks.size(); i++) {
            CompoundTag o = offers.getCompound(i);
            ItemStack st = offerStacks.get(i);
            int ry = listTop - scroll + i * 24;
            if (ry + 24 < listTop || ry > viewBottom) continue;
            boolean hot = inside(mx, my, sx, ry, SW, 24) && my >= listTop && my < viewBottom;
            if (hot) {
                g.fill(sx, ry, sx + SW, ry + 24, 0xFF1D2531);
                tip = st;
            }
            g.renderItem(st, sx + 5, ry + 4);
            String nm = st.getHoverName().getString() + (st.getCount() > 1 ? " x" + st.getCount() : "");
            g.drawString(font, fit(nm, 88, 1.0F), sx + 26, ry + 4, 0xFFFFFFFF, false);
            int sale = o.getInt("sale");
            if (sale > 0) small(g, "-" + sale + "%", sx + 26, ry + 15, 0xFFFF6B6B, 0.85F);
            String pr = "$" + o.getInt("price");
            g.drawString(font, pr, sx + SW - 6 - font.width(pr), ry + 8, 0xFF7CFC00, false);
            g.fill(sx + 4, ry + 23, sx + SW - 4, ry + 24, 0xFF1F2733);
            final int idx = i;
            hitClip(sx, ry, SW, 24, listTop, viewBottom, () -> act("buy", id + "|" + idx));
        }
        g.disableScissor();
        scrollBar(g, listTop, viewBottom);
        if (footer > 0) {
            g.fill(sx, cy + CH - footer, sx + SW, cy + CH, 0xFF3A2A10);
            small(g, fit(tr("gui.maniaccity.orders", orders, data.getInt("arrives")), SW - 8, 0.85F), sx + 4, cy + CH - 9, 0xFFFFC66B, 0.85F);
        }
    }

    // ---- games ----

    private void drawGame(GuiGraphics g, String id) {
        int top = header(g, id, tr("gui.maniaccity.app." + id));
        if (game == null) return;
        int best = Math.max(data.getCompound("scores").getInt(id), sentScore);
        g.fill(sx, top, sx + SW, top + 12, 0xFF1B2330);
        small(g, tr("gui.maniaccity.game.score", game.score(), Math.max(best, game.score())), sx + 5, top + 3, 0xFFD0DAE8, 0.85F);
        button(g, sx + SW - 40, top + 1, 36, 10, tr("gui.maniaccity.game.new"), 0xFF2D5FA8, 0xFFFFFFFF, () -> { reportScore(); game.restart(); sentScore = 0; });
        int gx = sx, gy = top + 12;
        game.render(g, font, gx, gy, mx, my);
        hit(gx, gy, PhoneGames.W, PhoneGames.H, (a, b, c) -> {
            if (game == null) return;
            if (c == 0) {
                dragging = true;
                dragX = (int) a;
                dragY = (int) b;
            }
            game.click((int) a - gx, (int) b - gy, c);
        });
    }

    // ---- mail ----

    private static Object[] mailArgs(CompoundTag m) {
        ListTag a = m.getList("a", Tag.TAG_STRING);
        Object[] out = new Object[a.size()];
        for (int i = 0; i < out.length; i++) {
            String s = a.getString(i);
            out[i] = s.startsWith("@") ? tr(s.substring(1)) : s;
        }
        return out;
    }

    private void drawMail(GuiGraphics g) {
        int top = header(g, "mail", tr("gui.maniaccity.app.mail"));
        ListTag ms = data.getList("mail", Tag.TAG_COMPOUND);
        if (ms.isEmpty()) {
            int yy = top + 14;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.mail.empty"), SW - 16)) {
                g.drawString(font, l, sx + 8, yy, 0xFFA0AEC0, false);
                yy += 10;
            }
            return;
        }
        int rowH = 30;
        setScroll(ms.size() * rowH, cy + CH - top);
        g.enableScissor(sx, top, sx + SW, cy + CH);
        for (int i = 0; i < ms.size(); i++) {
            CompoundTag m = ms.getCompound(i);
            int ry = top - scroll + i * rowH;
            if (ry + rowH < top || ry > cy + CH) continue;
            boolean hot = inside(mx, my, sx, ry, SW, rowH) && my >= top;
            if (hot) g.fill(sx, ry, sx + SW, ry + rowH, 0xFF1D2531);
            boolean read = m.getBoolean("r");
            if (!read) g.fill(sx + 5, ry + 11, sx + 10, ry + 16, 0xFF4FC3F7);
            String subject = tr(m.getString("k") + ".s", mailArgs(m));
            g.drawString(font, fit(subject, SW - 26, 1.0F), sx + 15, ry + 5, read ? 0xFFA0AEC0 : 0xFFFFFFFF, false);
            small(g, tr("gui.maniaccity.mail.day", m.getInt("d") + 1), sx + 15, ry + 18, 0xFF6F8099, 0.75F);
            g.fill(sx + 6, ry + rowH - 1, sx + SW - 6, ry + rowH, 0xFF1F2733);
            int idx = m.getInt("i");
            hitClip(sx, ry, SW, rowH, top, cy + CH, () -> {
                mailIndex = idx;
                open("mailview");
                act("mailread", String.valueOf(idx));
            });
        }
        g.disableScissor();
        scrollBar(g, top, cy + CH);
    }

    private void drawMailView(GuiGraphics g) {
        int top = header(g, "mail", tr("gui.maniaccity.app.mail"));
        CompoundTag mail = null;
        for (Tag t : data.getList("mail", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) t;
            if (m.getInt("i") == mailIndex) mail = m;
        }
        if (mail == null) {
            g.drawString(font, tr("gui.maniaccity.mail.gone"), sx + 8, top + 14, 0xFFA0AEC0, false);
            return;
        }
        Object[] a = mailArgs(mail);
        String subject = tr(mail.getString("k") + ".s", a);
        String body = tr(mail.getString("k") + ".b", a);
        int bottom = cy + CH - 22;
        List<FormattedCharSequence> subj = font.split(Component.literal(subject), SW - 16);
        List<FormattedCharSequence> lines = font.split(Component.literal(body), SW - 16);
        setScroll(subj.size() * 10 + 24 + lines.size() * 10, bottom - top);
        g.enableScissor(sx, top, sx + SW, bottom);
        int yy = top + 6 - scroll;
        for (FormattedCharSequence l : subj) {
            g.drawString(font, l, sx + 8, yy, 0xFFFFFFFF, false);
            yy += 10;
        }
        small(g, tr("gui.maniaccity.mail.day", mail.getInt("d") + 1), sx + 8, yy + 1, 0xFF6F8099, 0.75F);
        yy += 12;
        g.fill(sx + 8, yy, sx + SW - 8, yy + 1, 0xFF2D3748);
        yy += 5;
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, sx + 8, yy, 0xFFC8D2E0, false);
            yy += 10;
        }
        g.disableScissor();
        scrollBar(g, top, bottom);
        int idx = mailIndex;
        button(g, sx + 8, cy + CH - 19, SW - 16, 16, tr("gui.maniaccity.mail.delete"), 0xFF6B2D2D, 0xFFFFFFFF, () -> {
            act("maildel", String.valueOf(idx));
            back();
        });
    }

    // ---- the city ----

    private int cityBar(GuiGraphics g, int yy, String label, float v, int color) {
        small(g, fit(label, 58, 0.8F), sx + 8, yy + 1, 0xFF9FB0C8, 0.8F);
        int bx = sx + 70, bw = SW - 78;
        g.fill(bx, yy, bx + bw, yy + 9, 0xFF1B2230);
        g.fill(bx + 1, yy + 1, bx + 1 + Math.round((bw - 2) * Math.max(0.0F, Math.min(100.0F, v)) / 100.0F), yy + 8, color);
        small(g, String.valueOf(Math.round(v)), bx + 3, yy + 1.5F, 0xFFFFFFFF, 0.75F);
        return yy + 13;
    }

    private void drawCity(GuiGraphics g) {
        int top = header(g, "city", tr("gui.maniaccity.app.city"));
        if (!data.contains("cv")) {
            int yy = top + 14;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.city.none"), SW - 16)) {
                g.drawString(font, l, sx + 8, yy, 0xFFA0AEC0, false);
                yy += 10;
            }
            return;
        }
        CompoundTag cv = data.getCompound("cv");
        boolean res = cv.getBoolean("res");
        setScroll(res ? 280 : 150, cy + CH - top);
        g.enableScissor(sx, top, sx + SW, cy + CH);
        int yy = top + 6 - scroll;
        g.drawString(font, fit(cv.getString("name"), SW - 16, 1.0F), sx + 8, yy, 0xFFFFFFFF, false);
        yy += 12;
        String status = res ? tr("gui.maniaccity.city.resident") : cv.getBoolean("other") ? tr("gui.maniaccity.city.other") : tr("gui.maniaccity.city.tourist");
        small(g, status, sx + 8, yy, res ? 0xFF7CFC00 : 0xFFE8B84A, 0.85F);
        yy += 12;
        int phase = cv.getInt("phase");
        String vote = phase == 0 ? tr("gui.maniaccity.city.next", cv.getInt("next")) : tr("gui.maniaccity.city.phase." + phase);
        small(g, fit(vote, SW - 16, 0.85F), sx + 8, yy, phase == 0 ? 0xFF9FB0C8 : 0xFFFFD866, 0.85F);
        yy += 12;
        yy = cityBar(g, yy, tr("gui.maniaccity.city.approval"), cv.getInt("approval"), 0xFF4C9F70);
        if (res) {
            yy += 4;
            yy = cityBar(g, yy, tr("gui.maniaccity.city.respect"), cv.getFloat("respect"), 0xFF5B8FD6);
            yy = cityBar(g, yy, tr("gui.maniaccity.city.popularity"), cv.getFloat("pop"), 0xFF6FCF7F);
            for (int i = 0; i < 3; i++) yy = cityBar(g, yy, tr("civic.class." + i), cv.getFloat("rep" + i), 0xFF8E7CC3);
            yy += 6;
            g.drawString(font, tr("gui.maniaccity.city.donate"), sx + 8, yy, 0xFFFFFFFF, false);
            yy += 12;
            int[] amounts = {50, 200, 1000};
            int bw = (SW - 16 - 8) / 3;
            for (int ch = 0; ch < 3; ch++) {
                small(g, tr("gui.maniaccity.city.ch." + ch), sx + 8, yy, 0xFF9FB0C8, 0.8F);
                yy += 9;
                for (int i = 0; i < 3; i++) {
                    String id = ch + ":" + amounts[i];
                    button(g, sx + 8 + i * (bw + 4), yy, bw, 14, "$" + amounts[i], 0xFF2D5F4A, 0xFFFFFFFF, () -> act("donate", id));
                    clipLast(top, cy + CH);
                }
                yy += 19;
            }
        } else {
            yy += 6;
            for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.city.get_passport"), SW - 16)) {
                g.drawString(font, l, sx + 8, yy, 0xFFC8D2E0, false);
                yy += 10;
            }
            yy += 4;
        }
        yy += 4;
        button(g, sx + 8, yy, SW - 16, 16, tr("gui.maniaccity.city.window"), 0xFF3A5A8A, 0xFFFFFFFF, () -> act("civic_open", ""));
        clipLast(top, cy + CH);
        yy += 20;
        if (cv.getBoolean("gov")) {
            button(g, sx + 8, yy, SW - 16, 16, tr("gui.maniaccity.city.cabinet"), 0xFF8A5A1A, 0xFFFFFFFF, () -> act("civic_open", "rule"));
            clipLast(top, cy + CH);
        }
        g.disableScissor();
        scrollBar(g, top, cy + CH);
    }

    // ---- no signal ----

    private void drawNoSignal(GuiGraphics g) {
        while (hits.size() > pageHitStart) hits.remove(hits.size() - 1);
        int top = cy + 20;
        g.fill(sx, top, sx + SW, cy + CH, 0xFF141A23);
        int bx = sx + SW / 2 - 16, by = top + 26;
        for (int i = 0; i < 4; i++) {
            int h = 6 + 6 * i;
            g.fill(bx + i * 9, by + 26 - h, bx + i * 9 + 7, by + 26, 0xFF3A4556);
        }
        for (int k = 0; k < 30; k++) g.fill(bx - 2 + k, by + 28 - k, bx + k + 1, by + 30 - k, 0xFFE5534B);
        g.drawCenteredString(font, tr("gui.maniaccity.no_signal_title"), sx + SW / 2, top + 64, 0xFFFFFFFF);
        int yy = top + 80;
        for (FormattedCharSequence l : font.split(Component.translatable("gui.maniaccity.no_signal_text"), SW - 24)) {
            g.drawString(font, l, sx + 12, yy, 0xFF9FB0C8, false);
            yy += 10;
        }
        yy += 6;
        String hint = data.contains("twd")
            ? tr("gui.maniaccity.nearest_tower", data.getInt("twd"), dir8(data.getInt("twx"), data.getInt("twz")))
            : tr("gui.maniaccity.no_tower");
        for (FormattedCharSequence l : font.split(Component.literal(hint), SW - 24)) {
            g.drawString(font, l, sx + 12, yy, 0xFFFFC66B, false);
            yy += 10;
        }
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (inside((int) mouseX, (int) mouseY, h.x(), h.y(), h.w(), h.h())) {
                h.action().on(mouseX, mouseY, button);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            dragging = false;
            if (game != null) game.drag((int) mouseX - dragX, (int) mouseY - dragY);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        String page = stack.peek();
        if ("social".equals(page)) {
            int n = data.getList("feed", Tag.TAG_COMPOUND).size();
            postIndex = Math.max(0, Math.min(Math.max(0, n - 1), postIndex + (delta < 0 ? 1 : -1)));
            return true;
        }
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (delta * 16)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (game != null && game.key(key)) return true;
        if (key == 259) {
            back();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
