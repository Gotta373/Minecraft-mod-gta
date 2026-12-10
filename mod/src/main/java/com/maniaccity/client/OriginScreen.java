package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Full-screen cinematic first-join Origin Selection screen with 3 custom pixel-art cards:
 * 0 = City Resident ($250, cracked old phone, spawns in a city)
 * 1 = Village Resident ($50, button phone with calls/jobs/taxi only, spawns in a village)
 * 2 = Forest Resident ($0, no phone, nothing — spawns in the wilderness)
 */
public class OriginScreen extends Screen {
    private static final ResourceLocation[] ART = {
        new ResourceLocation(ManiacCity.MODID, "textures/gui/origin_city.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/gui/origin_village.png"),
        new ResourceLocation(ManiacCity.MODID, "textures/gui/origin_forest.png")
    };
    private static final String[] KEYS = {"city", "village", "forest"};
    private static final int[] ACCENTS = {0xFF4FC3F7, 0xFFFFB74D, 0xFF81C784};

    private int cardW, cardH, startX, startY, gap;
    private boolean sent;

    public OriginScreen() {
        super(Component.translatable("gui.maniaccity.origin.title"));
    }

    @Override
    protected void init() {
        gap = Math.max(10, width / 40);
        int topMargin = 42;
        int botMargin = 20;
        int availW = width - 40;
        int availH = height - topMargin - botMargin;
        cardW = Math.max(96, (availW - gap * 2) / 3);
        cardH = Math.max(140, availH);
        // Keep a sleek cinematic tall card proportion while filling the screen
        if (cardW > (int) (cardH * 0.85F)) cardW = (int) (cardH * 0.85F);
        int totalW = cardW * 3 + gap * 2;
        startX = (width - totalW) / 2;
        startY = topMargin + Math.max(0, (availH - cardH) / 2);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    private int hoveredCard(double mx, double my) {
        for (int i = 0; i < 3; i++) {
            int cx = startX + i * (cardW + gap);
            if (mx >= cx && mx <= cx + cardW && my >= startY && my <= startY + cardH) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !sent) {
            int idx = hoveredCard(mx, my);
            if (idx >= 0) {
                sent = true;
                CompoundTag tag = new CompoundTag();
                tag.putInt("origin", idx);
                Net.sendToServer("pick_origin", tag);
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // Deep cinematic backdrop
        g.fillGradient(0, 0, width, height, 0xFF060911, 0xFF0E1422);

        // Header
        g.drawCenteredString(font, Component.translatable("gui.maniaccity.origin.title"), width / 2, 12, 0xFFF4F7FC);
        g.drawCenteredString(font, Component.translatable("gui.maniaccity.origin.sub"), width / 2, 25, 0xFF93A4BE);

        int hov = hoveredCard(mx, my);
        for (int i = 0; i < 3; i++) {
            int cx = startX + i * (cardW + gap);
            int cy = startY;
            boolean hot = (i == hov);
            int lift = hot ? -4 : 0;
            int y = cy + lift;

            // Drop shadow
            g.fill(cx + 4, y + 6, cx + cardW + 4, y + cardH + 6, 0x88000000);

            // Pixel-art illustration filling the entire card
            g.blit(ART[i], cx, y, cardW, cardH, 0.0F, 0.0F, 256, 384, 256, 384);

            // Soft bottom cinematic gradient for readable text
            int gradTop = y + (int) (cardH * 0.48F);
            g.fillGradient(cx, gradTop, cx + cardW, y + cardH, 0x00070B14, 0xEE070B14);
            g.fill(cx, y + cardH - 68, cx + cardW, y + cardH, 0xAA070B14);

            // Glowing border frame
            int border = hot ? ACCENTS[i] : 0xFF2E3A50;
            g.renderOutline(cx, y, cardW, cardH, border);
            if (hot) g.renderOutline(cx - 1, y - 1, cardW + 2, cardH + 2, (ACCENTS[i] & 0x00FFFFFF) | 0x88000000);

            // Card text block
            String k = KEYS[i];
            int textY = y + cardH - 62;
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.origin." + k + ".name"), cx + cardW / 2, textY, 0xFFFFFFFF);
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.origin." + k + ".perk"), cx + cardW / 2, textY + 13, ACCENTS[i]);

            List<FormattedCharSequence> lines = font.split(Component.translatable("gui.maniaccity.origin." + k + ".desc"), cardW - 14);
            int ly = textY + 26;
            for (int li = 0; li < Math.min(2, lines.size()); li++) {
                g.drawCenteredString(font, lines.get(li), cx + cardW / 2, ly, 0xFFCFD8E6);
                ly += 10;
            }

            // Bottom "SELECT" pill highlight on hover
            if (hot) {
                int bw = Math.min(cardW - 20, 92);
                int bx = cx + (cardW - bw) / 2;
                int by = y + 10;
                g.fill(bx, by, bx + bw, by + 15, (ACCENTS[i] & 0x00FFFFFF) | 0xDD000000);
                g.drawCenteredString(font, Component.translatable("gui.maniaccity.origin.pick"), cx + cardW / 2, by + 4, 0xFF081018);
            }
        }
        super.render(g, mx, my, pt);
    }
}
