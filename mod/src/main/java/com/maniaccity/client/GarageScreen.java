package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Workshop: repair, tune, repaint, sell the car parked next to the desk. */
public class GarageScreen extends Screen {
    private CompoundTag d;

    public GarageScreen(CompoundTag data) {
        super(Component.translatable("garage.maniaccity.title"));
        this.d = data;
    }

    public void update(CompoundTag data) {
        this.d = data;
        if (minecraft != null) rebuildWidgets();
    }

    private void act(String a) {
        CompoundTag t = new CompoundTag();
        t.putString("a", a);
        Net.sendToServer("garage", t);
    }

    @Override
    protected void init() {
        int cx = width / 2, top = height / 2 - 80;
        boolean car = d.getBoolean("car");
        boolean emergency = d.getBoolean("emergency");
        addRenderableWidget(Button.builder(Component.translatable("garage.maniaccity.close"), b -> onClose()).bounds(cx - 50, top + 154, 100, 20).build());
        if (!car) return;
        Button repair = Button.builder(Component.translatable("garage.maniaccity.repair", d.getInt("repair")), b -> act("repair"))
            .bounds(cx - 150, top + 40, 145, 20).build();
        repair.active = d.getInt("repair") > 0;
        Button engine = Button.builder(Component.translatable("garage.maniaccity.engine", d.getInt("enginePrice")), b -> act("engine"))
            .bounds(cx + 5, top + 40, 145, 20).build();
        engine.active = !emergency && d.getInt("eng") < 3;
        Button tires = Button.builder(Component.translatable("garage.maniaccity.tires", d.getInt("tirePrice")), b -> act("tires"))
            .bounds(cx - 150, top + 64, 145, 20).build();
        tires.active = !emergency && d.getInt("tires") < 3;
        Button paint = Button.builder(Component.translatable("garage.maniaccity.repaint", d.getInt("repaintPrice")), b -> act("repaint"))
            .bounds(cx + 5, top + 64, 145, 20).build();
        paint.active = d.getBoolean("canPaint");
        String pk = d.getBoolean("legal") ? "garage.maniaccity.replate" : "garage.maniaccity.legalize";
        Button plate = Button.builder(Component.translatable(pk, d.getInt("platePrice")), b -> act("replate"))
            .bounds(cx - 150, top + 88, 300, 20).build();
        plate.active = d.getBoolean("canPlate");
        Component sell = Component.translatable(d.getBoolean("legal") ? "garage.maniaccity.sell" : "garage.maniaccity.chop", d.getInt("value"));
        Button sellBtn = Button.builder(sell, b -> act("sell")).bounds(cx - 150, top + 112, 300, 20).build();
        sellBtn.active = !d.getBoolean("shiftLoan");
        addRenderableWidget(repair);
        addRenderableWidget(engine);
        addRenderableWidget(tires);
        addRenderableWidget(paint);
        addRenderableWidget(plate);
        addRenderableWidget(sellBtn);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int cx = width / 2, top = height / 2 - 80;
        g.fill(cx - 160, top - 6, cx + 160, top + 180, 0xEE1B1F24);
        g.fill(cx - 160, top - 6, cx + 160, top - 4, 0xFFFFC107);
        net.minecraft.network.chat.MutableComponent head = Component.literal("").append(title);
        if (d.getBoolean("car")) head.append(" - ").append(Component.translatable("car.maniaccity." + d.getString("carId")));
        g.drawCenteredString(font, head, cx, top + 4, 0xFFC107);
        if (!d.getBoolean("car")) {
            g.drawCenteredString(font, Component.translatable("garage.maniaccity.no_car"), cx, top + 60, 0xFF8A80);
        } else {
            int cond = Math.round(d.getFloat("cond"));
            g.drawCenteredString(font, d.getString("plate") + "   VIN: " + d.getString("vin"), cx, top + 30, 0xB0BEC5);
            g.drawString(font, Component.translatable("garage.maniaccity.condition", cond), cx - 150, top + 22, cond < 40 ? 0xFF5555 : 0x9CCC65);
            g.drawString(font, Component.translatable("garage.maniaccity.levels", d.getInt("eng"), d.getInt("tires")), cx + 5, top + 22, 0xBDBDBD);
        }
        String msg = d.getString("msg");
        if (!msg.isEmpty()) g.drawCenteredString(font, Component.translatable("garage.maniaccity.msg." + msg), cx, top + 138, 0xFFD54F);
        super.render(g, mx, my, partial);
    }
}
