package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Intercity & Village Highway Planner: city-building has been removed; mayors use this screen exclusively
 * to choose highway quality and construct illuminated highways to neighboring cities and nearby villages.
 */
public class PlannerScreen extends Screen {
    private record Target(int idx, String name, int dist, boolean has, boolean village, boolean bandit, long[] prices) {}

    private int roadClass = 2;
    private boolean creative;
    private long treasury;
    private final List<Target> targets = new ArrayList<>();
    private final List<Button> roadButtons = new ArrayList<>();
    private final List<Button> targetButtons = new ArrayList<>();

    public PlannerScreen(CompoundTag data) {
        super(Component.translatable("civic.map.hw_title"));
        update(data);
    }

    public void update(CompoundTag t) {
        creative = t.getBoolean("creative");
        treasury = t.getLong("treasury");
        roadClass = Math.max(0, Math.min(3, t.getInt("roadClass")));
        targets.clear();
        ListTag hw = t.getList("highways", Tag.TAG_COMPOUND);
        for (Tag e : hw) {
            CompoundTag c = (CompoundTag) e;
            targets.add(new Target(c.getInt("idx"), c.getString("name"), c.getInt("dist"),
                c.getBoolean("has"), false, false, c.getLongArray("prices")));
        }
        ListTag vh = t.getList("villages", Tag.TAG_COMPOUND);
        for (Tag e : vh) {
            CompoundTag c = (CompoundTag) e;
            targets.add(new Target(c.getInt("idx"), c.getString("name"), c.getInt("dist"),
                c.getBoolean("has"), true, c.getBoolean("bandit"), c.getLongArray("prices")));
        }
        if (minecraft != null) rebuildWidgets();
    }

    @Override
    protected void init() {
        roadButtons.clear();
        targetButtons.clear();
        int w = Math.min(420, width - 24);
        int x0 = (width - w) / 2;
        int y0 = 36;

        // Road class selector (0..3)
        int bw = (w - 18) / 4;
        for (int q = 0; q < 4; q++) {
            final int fq = q;
            Button b = addRenderableWidget(Button.builder(Component.translatable("civic.q." + q), btn -> send("ringroad", Integer.toString(fq)))
                .bounds(x0 + q * (bw + 6), y0 + 28, bw, 20).build());
            b.active = q != roadClass;
            roadButtons.add(b);
        }

        // City & Village highway order buttons
        int rowY = y0 + 72;
        for (int i = 0; i < targets.size() && rowY + 22 < height - 36; i++) {
            Target tg = targets.get(i);
            long price = roadClass < tg.prices().length ? tg.prices()[roadClass] : 0L;
            String priceStr = creative ? Component.translatable("civic.free").getString() : "$" + price;
            String prefix = tg.village()
                ? (tg.bandit() ? "[☠] " : "[⌂] ")
                : "[★] ";
            String status = tg.has() ? " ✓ " : " ";
            String label = prefix + tg.name() + " (" + tg.dist() + "m)" + status + priceStr;
            final Target ft = tg;
            Button b = addRenderableWidget(Button.builder(Component.literal(label), btn -> {
                String action = ft.village() ? "hw_v" : "hw";
                send(action, ft.idx() + "." + roadClass);
            }).bounds(x0, rowY, w, 20).build());
            b.active = creative || treasury >= price;
            targetButtons.add(b);
            rowY += 24;
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose())
            .bounds((width - 120) / 2, height - 30, 120, 20).build());
    }

    private void send(String a, String arg) {
        CompoundTag t = new CompoundTag();
        t.putString("a", a);
        t.putString("arg", arg);
        Net.sendToServer("planner_act", t);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int w = Math.min(440, width - 16);
        int x0 = (width - w) / 2;
        g.fill(x0, 16, x0 + w, height - 10, 0xD8101622);
        g.renderOutline(x0, 16, w, height - 26, 0xFF3A4B68);
        g.drawCenteredString(font, title, width / 2, 24, 0xFFEAF0F8);
        String money = creative ? Component.translatable("civic.free").getString() : "$" + treasury;
        g.drawCenteredString(font, Component.translatable("civic.map.hw_sub", money), width / 2, 46, 0xFF9BB0CC);
        g.drawString(font, Component.translatable("civic.map.hw_targets"), x0 + 12, 92, 0xFFE8B84A);
        if (targets.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("civic.map.hw_none"), width / 2, 126, 0xFF8FA0B8);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
