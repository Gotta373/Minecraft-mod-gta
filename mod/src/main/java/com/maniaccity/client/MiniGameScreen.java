package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Five tiny work mini-games: ore (miner), sum (accountant), change (cashier), simon (cook), reaction (security). */
public class MiniGameScreen extends Screen {
    private final String job, game;
    private final int max;
    private final Random rnd;

    private int score, ticks, round;
    private boolean finished, sent;

    // ore
    private int oreX, oreY, oreMoveAt;
    // quiz
    private int correctIndex;
    private String question = "";
    // simon
    private final List<Integer> seq = new ArrayList<>();
    private int showIndex, inputIndex, phaseTick;
    private boolean showing;
    private int flash = -1;
    // reaction
    private int goAt, goStart = -1, pauseUntil;

    private static final int[] COLORS = {0xFFE53935, 0xFF43A047, 0xFF1E88E5, 0xFFFDD835};

    public MiniGameScreen(String job, String game, int max, int seed) {
        super(Component.translatable("job." + job.replace(':', '.')));
        this.job = job;
        this.game = game;
        this.max = max;
        this.rnd = new Random(seed);
    }

    @Override
    protected void init() {
        clearWidgets();
        if (!finished) setupRound();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void setupRound() {
        switch (game) {
            case "ore" -> moveOre();
            case "sum", "change" -> newQuestion();
            case "simon" -> startSimonRound();
            case "reaction" -> startReactionRound();
            default -> finish();
        }
    }

    // ---- shared ----
    private void finish() {
        if (finished) return;
        finished = true;
        clearWidgets();
        if (!sent) {
            sent = true;
            CompoundTag t = new CompoundTag();
            t.putString("job", job);
            t.putInt("score", Math.min(score, max));
            Net.sendToServer("finish", t);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.maniaccity.close"), b -> onClose())
            .bounds(width / 2 - 40, height / 2 + 30, 80, 20).build());
    }

    @Override
    public void tick() {
        ticks++;
        if (finished) return;
        switch (game) {
            case "ore" -> {
                if (ticks >= 400) finish();
                else if (ticks >= oreMoveAt) moveOre();
            }
            case "simon" -> tickSimon();
            case "reaction" -> tickReaction();
            default -> {}
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 20, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("gui.maniaccity.score", Math.min(score, max), max), width / 2, 34, 0xAAFFAA);
        if (finished) {
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.shift_over"), width / 2, height / 2 - 10, 0xFFFF55);
        } else {
            switch (game) {
                case "ore" -> {
                    g.drawCenteredString(font, Component.translatable("gui.maniaccity.time", (400 - ticks) / 20), width / 2, 48, 0xFFFFFF);
                    g.fill(oreX, oreY, oreX + 28, oreY + 28, 0xFF555555);
                    g.fill(oreX + 5, oreY + 5, oreX + 11, oreY + 11, 0xFF33E0E0);
                    g.fill(oreX + 16, oreY + 14, oreX + 23, oreY + 21, 0xFF33E0E0);
                }
                case "sum", "change" -> g.drawCenteredString(font, question, width / 2, height / 2 - 50, 0xFFFFFF);
                case "simon" -> {
                    for (int i = 0; i < 4; i++) {
                        int x = width / 2 - 50 + (i % 2) * 52, y = height / 2 - 40 + (i / 2) * 52;
                        int c = COLORS[i];
                        if (flash != i) c = (c & 0xFF000000) | ((c & 0xFEFEFE) >> 1);
                        g.fill(x, y, x + 48, y + 48, c);
                    }
                    g.drawCenteredString(font, Component.translatable(showing ? "gui.maniaccity.watch" : "gui.maniaccity.repeat"), width / 2, height / 2 + 72, 0xFFFFFF);
                }
                case "reaction" -> {
                    boolean go = goStart >= 0;
                    g.fill(width / 2 - 60, height / 2 - 40, width / 2 + 60, height / 2 + 40, go ? 0xFF43A047 : 0xFFE53935);
                    g.drawCenteredString(font, Component.translatable(go ? "gui.maniaccity.click_now" : "gui.maniaccity.wait"), width / 2, height / 2 - 4, 0xFFFFFF);
                }
                default -> {}
            }
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!finished) {
            switch (game) {
                case "ore" -> {
                    if (mx >= oreX && mx <= oreX + 28 && my >= oreY && my <= oreY + 28) {
                        score++;
                        moveOre();
                        return true;
                    }
                }
                case "simon" -> {
                    if (!showing) {
                        for (int i = 0; i < 4; i++) {
                            int x = width / 2 - 50 + (i % 2) * 52, y = height / 2 - 40 + (i / 2) * 52;
                            if (mx >= x && mx <= x + 48 && my >= y && my <= y + 48) {
                                pressSimon(i);
                                return true;
                            }
                        }
                    }
                }
                case "reaction" -> {
                    if (ticks >= pauseUntil) {
                        if (goStart >= 0 && ticks - goStart <= 14) score++;
                        round++;
                        goStart = -1;
                        pauseUntil = ticks + 20;
                        if (round >= max) finish(); else goAt = ticks + 20 + rnd.nextInt(40) + 20;
                        return true;
                    }
                }
                default -> {}
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    // ---- ore ----
    private void moveOre() {
        oreX = width / 2 - 120 + rnd.nextInt(212);
        oreY = height / 2 - 50 + rnd.nextInt(110);
        oreMoveAt = ticks + 16;
    }

    // ---- quiz ----
    private void newQuestion() {
        if (round >= max) {
            finish();
            return;
        }
        clearWidgets();
        int answer;
        if (game.equals("sum")) {
            int a = 10 + rnd.nextInt(90), b = 10 + rnd.nextInt(90), c = 10 + rnd.nextInt(90);
            answer = a + b + c;
            question = a + " + " + b + " + " + c + " = ?";
        } else {
            int price = 5 + rnd.nextInt(90);
            int paid = price < 50 ? 50 : 100;
            answer = paid - price;
            question = Component.translatable("gui.maniaccity.change_q", price, paid).getString();
        }
        correctIndex = rnd.nextInt(4);
        for (int i = 0; i < 4; i++) {
            int shown = i == correctIndex ? answer : Math.max(1, answer + (rnd.nextBoolean() ? 1 : -1) * (1 + rnd.nextInt(12)) * (i + 1));
            if (i != correctIndex && shown == answer) shown++;
            final int idx = i;
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(shown)), b -> {
                if (idx == correctIndex) score++;
                round++;
                newQuestion();
            }).bounds(width / 2 - 75 + (i % 2) * 80, height / 2 - 20 + (i / 2) * 26, 70, 20).build());
        }
    }

    // ---- simon ----
    private void startSimonRound() {
        if (round >= max) {
            finish();
            return;
        }
        seq.clear();
        for (int i = 0; i < round + 2; i++) seq.add(rnd.nextInt(4));
        showing = true;
        showIndex = 0;
        phaseTick = ticks + 15;
        inputIndex = 0;
        flash = -1;
    }

    private void tickSimon() {
        if (!showing || ticks < phaseTick) return;
        if (flash >= 0) {
            flash = -1;
            phaseTick = ticks + 6;
            showIndex++;
        } else if (showIndex < seq.size()) {
            flash = seq.get(showIndex);
            phaseTick = ticks + 14;
        } else {
            showing = false;
        }
    }

    private void pressSimon(int i) {
        flash = i;
        if (seq.get(inputIndex) != i) {
            finish();
            return;
        }
        inputIndex++;
        if (inputIndex >= seq.size()) {
            score++;
            round++;
            startSimonRound();
        }
    }

    // ---- reaction ----
    private void startReactionRound() {
        goStart = -1;
        pauseUntil = ticks + 20;
        goAt = ticks + 40 + rnd.nextInt(40);
    }

    private void tickReaction() {
        if (goStart < 0 && ticks >= goAt && ticks >= pauseUntil) goStart = ticks;
        if (goStart >= 0 && ticks - goStart > 40) { // too slow: round lost
            round++;
            goStart = -1;
            pauseUntil = ticks + 20;
            if (round >= max) finish(); else goAt = ticks + 40 + rnd.nextInt(40);
        }
    }
}
