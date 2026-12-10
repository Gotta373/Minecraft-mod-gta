package com.maniaccity.client;

import com.maniaccity.Tuning;
import com.maniaccity.casino.CasinoService;
import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Casino GUI: slots, roulette and blackjack. Pure display, the server rolls everything. */
public class CasinoScreen extends Screen {
    private static final int[] BETS = {10, 50, 100, 250, 500, 1000};
    private static final String[] SYMBOLS = {"C", "L", "B", "BAR", "7", "♦"};
    private static final int[] SYMBOL_COLORS = {0xFFE53935, 0xFFFDD835, 0xFFFFB300, 0xFF8D6E63, 0xFFD50000, 0xFF40C4FF};
    private static final String SUITS = "♠♥♦♣";
    private static final String RANKS = "A23456789TJQK";

    private String tab = "slots";
    private int betIdx = 1;
    private boolean useDirty;
    private long balance, dirtyBalance, lastPay;
    private String mk = "";
    private int[] reels = {0, 1, 2};
    private int rouletteNum = -1;
    private int[] player = new int[0], dealer = new int[0];
    private boolean active;
    private EditBox number;

    public CasinoScreen(CompoundTag data) {
        super(Component.translatable("casino.maniaccity.title"));
        update(data);
    }

    public void update(CompoundTag d) {
        balance = d.getLong("balance");
        dirtyBalance = d.getLong("dirtyBalance");
        mk = d.getString("mk");
        lastPay = d.getLong("pay");
        active = d.getBoolean("active");
        if (d.contains("reels")) reels = d.getIntArray("reels");
        if (d.contains("num")) rouletteNum = d.getInt("num");
        if (d.contains("pl")) player = d.getIntArray("pl");
        if (d.contains("de")) dealer = d.getIntArray("de");
        if (d.contains("game")) tab = d.getString("game");
        if (minecraft != null) rebuildWidgets();
    }

    private int bet() { return Math.min(BETS[betIdx], Tuning.CASINO_MAX_BET); }

    private void act(String a, String choice) {
        CompoundTag t = new CompoundTag();
        t.putString("a", a);
        t.putInt("bet", bet());
        t.putString("choice", choice);
        t.putBoolean("dirty", useDirty);
        Net.sendToServer("casino", t);
    }

    @Override
    protected void init() {
        int cx = width / 2, top = height / 2 - 100;
        String[] tabs = {"slots", "roulette", "blackjack"};
        for (int i = 0; i < 3; i++) {
            final String t = tabs[i];
            Button b = Button.builder(Component.translatable("casino.maniaccity.tab." + t), x -> { if (!active) { tab = t; rebuildWidgets(); } })
                .bounds(cx - 150 + i * 100, top + 14, 98, 18).build();
            b.active = !active && !tab.equals(t);
            addRenderableWidget(b);
        }
        addRenderableWidget(Button.builder(Component.translatable("casino.maniaccity.bet", bet()), x -> {
            if (!active) { betIdx = (betIdx + 1) % BETS.length; rebuildWidgets(); }
        }).bounds(cx - 150, top + 150, 90, 20).build());
        addRenderableWidget(Button.builder(Component.translatable(useDirty ? "casino.maniaccity.chips_dirty" : "casino.maniaccity.chips_clean"), x -> {
            if (!active) { useDirty = !useDirty; rebuildWidgets(); }
        }).bounds(cx - 55, top + 150, 110, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("casino.maniaccity.leave"), x -> onClose())
            .bounds(cx + 60, top + 150, 90, 20).build());
        switch (tab) {
            case "slots" -> addRenderableWidget(Button.builder(Component.translatable("casino.maniaccity.spin"), x -> act("slots", ""))
                .bounds(cx - 50, top + 118, 100, 22).build());
            case "roulette" -> {
                String[] ch = {"red", "black", "even", "odd", "low", "high"};
                for (int i = 0; i < ch.length; i++) {
                    final String c = ch[i];
                    addRenderableWidget(Button.builder(Component.translatable("casino.maniaccity.r." + c), x -> act("roulette", c))
                        .bounds(cx - 150 + i * 50, top + 90, 48, 20).build());
                }
                number = new EditBox(font, cx - 150, top + 118, 40, 20, Component.empty());
                number.setMaxLength(2);
                number.setFilter(s -> s.matches("\\d{0,2}"));
                addRenderableWidget(number);
                addRenderableWidget(Button.builder(Component.translatable("casino.maniaccity.r.number"), x -> {
                    String n = number.getValue();
                    if (!n.isEmpty() && Integer.parseInt(n) <= 36) act("roulette", "n:" + n);
                }).bounds(cx - 106, top + 118, 100, 20).build());
            }
            case "blackjack" -> {
                Button deal = Button.builder(Component.translatable("casino.maniaccity.bj.deal"), x -> act("bj_deal", ""))
                    .bounds(cx - 150, top + 118, 90, 22).build();
                Button hit = Button.builder(Component.translatable("casino.maniaccity.bj.hit"), x -> act("bj_hit", ""))
                    .bounds(cx - 45, top + 118, 90, 22).build();
                Button stand = Button.builder(Component.translatable("casino.maniaccity.bj.stand"), x -> act("bj_stand", ""))
                    .bounds(cx + 60, top + 118, 90, 22).build();
                deal.active = !active;
                hit.active = active;
                stand.active = active;
                addRenderableWidget(deal);
                addRenderableWidget(hit);
                addRenderableWidget(stand);
            }
            default -> {}
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int cx = width / 2, top = height / 2 - 100;
        g.fill(cx - 160, top, cx + 160, top + 180, 0xEE0E3B1F);
        g.fill(cx - 160, top, cx + 160, top + 2, 0xFFD4AF37);
        g.fill(cx - 160, top + 178, cx + 160, top + 180, 0xFFD4AF37);
        g.drawCenteredString(font, title, cx, top + 4, 0xFFD4AF37);
        g.drawString(font, Component.translatable("casino.maniaccity.balance", balance), cx - 150, top + 36, 0x7CFC00);
        if (dirtyBalance > 0 || useDirty) {
            g.drawString(font, Component.translatable("casino.maniaccity.dirty", dirtyBalance), cx + 10, top + 36, 0xE57373);
        }
        switch (tab) {
            case "slots" -> {
                for (int i = 0; i < 3; i++) {
                    int x = cx - 78 + i * 54, y = top + 52;
                    g.fill(x, y, x + 50, y + 52, 0xFFF5F5F5);
                    int s = reels.length > i ? Math.max(0, Math.min(5, reels[i])) : 0;
                    g.fill(x + 3, y + 3, x + 47, y + 49, 0xFF222222);
                    g.pose().pushPose();
                    g.pose().translate(x + 25, y + 18, 0);
                    g.pose().scale(2.0F, 2.0F, 1.0F);
                    g.drawCenteredString(font, SYMBOLS[s], 0, 0, SYMBOL_COLORS[s]);
                    g.pose().popPose();
                }
            }
            case "roulette" -> {
                if (rouletteNum >= 0) {
                    boolean red = java.util.Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36).contains(rouletteNum);
                    int col = rouletteNum == 0 ? 0xFF2E7D32 : red ? 0xFFC62828 : 0xFF212121;
                    g.fill(cx - 22, top + 52, cx + 22, top + 84, col);
                    g.pose().pushPose();
                    g.pose().translate(cx, top + 62, 0);
                    g.pose().scale(2.0F, 2.0F, 1.0F);
                    g.drawCenteredString(font, String.valueOf(rouletteNum), 0, 0, 0xFFFFFF);
                    g.pose().popPose();
                }
            }
            case "blackjack" -> {
                drawHand(g, dealer, cx - 150, top + 50, "casino.maniaccity.bj.dealer", active);
                drawHand(g, player, cx - 150, top + 84, "casino.maniaccity.bj.you", false);
            }
            default -> {}
        }
        if (!mk.isEmpty()) {
            int color = mk.equals("win") ? 0x7CFC00 : mk.equals("lose") || mk.equals("no_money") ? 0xFF5555 : 0xFFD54F;
            g.drawCenteredString(font, Component.translatable("casino.maniaccity.msg." + mk, lastPay), cx, top + 142, color);
        }
        super.render(g, mx, my, partial);
    }

    private void drawHand(GuiGraphics g, int[] cards, int x, int y, String label, boolean hideSecond) {
        g.drawString(font, Component.translatable(label), x, y, 0xFFFFFF);
        List<Integer> shown = new ArrayList<>();
        for (int c : cards) if (c >= 0) shown.add(c);
        for (int i = 0; i < cards.length; i++) {
            int cx = x + 60 + i * 26;
            g.fill(cx, y - 4, cx + 22, y + 26, cards[i] < 0 ? 0xFF1565C0 : 0xFFF5F5F5);
            if (cards[i] >= 0) {
                int suit = cards[i] / 13;
                int col = suit == 1 || suit == 2 ? 0xFFC62828 : 0xFF111111;
                g.drawString(font, String.valueOf(RANKS.charAt(cards[i] % 13)), cx + 3, y, col, false);
                g.drawString(font, String.valueOf(SUITS.charAt(suit)), cx + 3, y + 12, col, false);
            }
        }
        if (!hideSecond && cards.length > 0) {
            g.drawString(font, "= " + CasinoService.total(shown), x + 60 + cards.length * 26 + 4, y + 6, 0xFFD54F);
        }
    }
}
