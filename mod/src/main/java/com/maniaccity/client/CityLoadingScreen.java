package com.maniaccity.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * Pixel-art cinematic loading screen displayed while teleporting into a city or village:
 * shows live chunk generation progress (0% -> 100%) with an animated pixel skyline / village silhouette
 * whose windows light up as chunks finish loading!
 */
public class CityLoadingScreen extends Screen {
    private int percent;
    private int done;
    private int total = 1;
    private boolean village;
    private int ticks;

    public CityLoadingScreen(CompoundTag data) {
        super(Component.translatable("gui.maniaccity.loading.city"));
        update(data);
    }

    public void update(CompoundTag data) {
        this.percent = Math.max(0, Math.min(100, data.getInt("percent")));
        this.done = data.getInt("done");
        this.total = Math.max(1, data.getInt("total"));
        this.village = data.getBoolean("village");
        if (data.getBoolean("finished")) {
            onClose();
        }
    }

    @Override
    public void tick() {
        ticks++;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // Deep pixel night sky gradient
        g.fillGradient(0, 0, width, height, 0xFF060A16, 0xFF141E36);

        // Twinkling pixel stars
        for (int i = 0; i < 48; i++) {
            int sx = (i * 97 + 19) % Math.max(1, width);
            int sy = (i * 53 + 11) % Math.max(1, height / 2);
            int alpha = ((ticks / 8 + i) % 3 == 0) ? 0xEEFFFFFF : 0x66B8D4FF;
            g.fill(sx, sy, sx + 2, sy + 2, alpha);
        }

        int cx = width / 2;
        int cy = height / 2;

        // Animated pixel skyline (city) or cottages (village) above the progress bar
        int baseY = cy - 6;
        if (village) {
            drawPixelVillage(g, cx, baseY);
        } else {
            drawPixelSkyline(g, cx, baseY);
        }

        // Title & live chunk counter
        String dots = ".".repeat((ticks / 8) % 4);
        String titleKey = village ? "gui.maniaccity.loading.village" : "gui.maniaccity.loading.city";
        g.drawCenteredString(font, Component.translatable(titleKey).getString() + dots, cx, cy + 12, 0xFFF2F6FC);

        // Pixelated progress bar
        int bw = Math.min(260, width - 48);
        int bh = 14;
        int bx = cx - bw / 2;
        int by = cy + 30;
        g.fill(bx - 2, by - 2, bx + bw + 2, by + bh + 2, 0xFF283752);
        g.fill(bx, by, bx + bw, by + bh, 0xFF0A101E);
        int fillW = (bw * percent) / 100;
        if (fillW > 0) {
            int colTop = village ? 0xFFFFCA60 : 0xFF4FC3F7;
            int colBot = village ? 0xFFE68A2E : 0xFF1E88E5;
            g.fillGradient(bx, by, bx + fillW, by + bh, colTop, colBot);
            // Pixel shimmer highlight inside progress bar
            for (int px = bx + 2; px < bx + fillW - 2; px += 8) {
                g.fill(px, by + 2, Math.min(bx + fillW, px + 4), by + 4, 0x55FFFFFF);
            }
        }
        g.drawCenteredString(font, percent + "%", cx, by + 3, 0xFFFFFFFF);

        // Chunks status text
        g.drawCenteredString(font, Component.translatable("gui.maniaccity.loading.chunks", done, total), cx, by + 22, 0xFF9BB0CC);
        super.render(g, mx, my, pt);
    }

    private void drawPixelSkyline(GuiGraphics g, int cx, int baseY) {
        int[][] towers = {
            {-116, 44, 22}, {-90, 68, 24}, {-62, 52, 20}, {-38, 86, 26},
            {-8, 62, 22}, {18, 92, 26}, {48, 56, 22}, {74, 72, 24}, {102, 46, 20}
        };
        int litThreshold = (percent * towers.length) / 100;
        for (int i = 0; i < towers.length; i++) {
            int x = cx + towers[i][0];
            int h = towers[i][1];
            int w = towers[i][2];
            int top = baseY - h;
            g.fill(x, top, x + w, baseY, 0xFF101728);
            g.fill(x, top, x + 2, baseY, 0xFF23324D);
            // Windows light up left-to-right as loading progresses!
            boolean active = i <= litThreshold;
            for (int wy = top + 6; wy < baseY - 6; wy += 8) {
                for (int wx = x + 4; wx < x + w - 4; wx += 6) {
                    boolean on = active && ((wx * 7 + wy * 13 + i) % 3 != 0);
                    int col = on ? (((wx + wy) % 4 == 0) ? 0xFF64E8FF : 0xFFFFD570) : 0xFF1B2438;
                    g.fill(wx, wy, wx + 3, wy + 4, col);
                }
            }
        }
        g.fill(cx - 126, baseY, cx + 126, baseY + 3, 0xFF2B3B58);
    }

    private void drawPixelVillage(GuiGraphics g, int cx, int baseY) {
        int[][] houses = {{-94, 34, 34}, {-42, 40, 38}, {14, 36, 36}, {64, 32, 32}};
        int litThreshold = (percent * houses.length) / 100;
        for (int i = 0; i < houses.length; i++) {
            int x = cx + houses[i][0], w = houses[i][1], h = houses[i][2];
            int top = baseY - h + 12;
            // Roof
            for (int r = 0; r < 12; r += 2) {
                g.fill(x - 2 + r, top - r, x + w + 2 - r, top - r + 2, 0xFF5D3428);
            }
            // Log walls
            g.fill(x, top, x + w, baseY, 0xFF6E4A30);
            // Glowing window
            boolean on = i <= litThreshold;
            int wc = on ? 0xFFFFD466 : 0xFF2A221E;
            g.fill(x + 6, top + 6, x + 14, top + 14, wc);
            g.fill(x + w - 14, top + 6, x + w - 6, top + 14, wc);
        }
        g.fill(cx - 110, baseY, cx + 110, baseY + 3, 0xFF3E5E32);
    }
}
