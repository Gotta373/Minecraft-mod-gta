package com.maniaccity.client;

import com.maniaccity.car.CarClass;
import com.maniaccity.car.CarDef;
import com.maniaccity.item.CarItem;
import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The server owns the stock and prices. Sorting, paging and class filters never change the offer's server index. */
public final class DealerScreen extends Screen {
    private record Offer(int index, ItemStack stack, CarDef car, int price) {}
    private static final int ROW = 37;
    private final List<Offer> stock = new ArrayList<>(), visible = new ArrayList<>();
    private final List<CarClass> filters = new ArrayList<>();
    private final List<Button> buyButtons = new ArrayList<>();
    private final int vendor;
    private final String focus;
    private int filter, page, pending, highlight = -1;
    private boolean first = true;
    private Component status = Component.empty();

    public DealerScreen(CompoundTag data) {
        super(Component.translatable("dealer.maniaccity.title"));
        vendor = data.getInt("vendor");
        focus = data.getString("focus");
        ClientState.money = data.getLong("money");
        ClientState.cents = data.getInt("cents");
        int idx = 0;
        for (Tag t : data.getList("offers", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag)t;
            ItemStack stack = ItemStack.of(e.getCompound("item"));
            if (stack.getItem() instanceof CarItem item) {
                stock.add(new Offer(idx, stack, item.def(), e.getInt("price")));
                if (!filters.contains(item.def().cls)) filters.add(item.def().cls);
                if (focus.equals(item.def().id)) highlight = idx;
            }
            idx++;
        }
        stock.sort(Comparator.comparingInt(Offer::price));
    }

    private int span() { return Math.min(410, width - 10); }
    private int left() { return (width - span()) / 2; }
    private int rows() { return Math.max(1, Math.min(7, (height - 96) / ROW)); }
    private int top() { return Math.max(2, (height - (90 + rows() * ROW)) / 2); }
    private int pages() { return Math.max(1, (visible.size() + rows() - 1) / rows()); }
    private Component category() { return filter == 0 ? Component.translatable("dealer.maniaccity.all")
        : Component.translatable("car.maniaccity.class." + filters.get(filter - 1).key); }
    private void pageBy(int n) { page = Math.max(0, Math.min(pages() - 1, page + n)); rebuildWidgets(); }

    @Override protected void init() {
        visible.clear();
        buyButtons.clear();
        for (Offer o : stock) if (filter == 0 || o.car.cls == filters.get(filter - 1)) visible.add(o);
        if (first) {
            for (int i = 0; i < visible.size(); i++) if (visible.get(i).index == highlight) page = i / rows();
            first = false;
        }
        page = Math.min(page, pages() - 1);
        int l = left(), r = l + span(), t = top();
        addRenderableWidget(Button.builder(category().copy().append("  ›"), b -> {
            filter = (filter + 1) % (filters.size() + 1); page = 0; rebuildWidgets();
        }).bounds(l + 8, t + 24, Math.min(span() - 60, 152), 18).build());
        for (int i = page * rows(); i < Math.min(visible.size(), (page + 1) * rows()); i++) {
            Offer o = visible.get(i);
            int y = t + 48 + i % rows() * ROW;
            Button buy = addRenderableWidget(Button.builder(Component.literal("$" + o.price), b -> {
                pending = 30;
                updateButtons();
                CompoundTag request = new CompoundTag();
                request.putInt("vendor", vendor); request.putInt("index", o.index);
                Net.sendToServer("buy", request);
            }).bounds(r - 80, y + 7, 71, 20).build());
            buyButtons.add(buy);
        }
        updateButtons();
        int foot = t + 48 + rows() * ROW + 2;
        addRenderableWidget(Button.builder(Component.literal("‹"), b -> pageBy(-1)).bounds(l + 8, foot, 24, 18).build()).active = page > 0;
        addRenderableWidget(Button.builder(Component.literal("›"), b -> pageBy(1)).bounds(l + 85, foot, 24, 18).build()).active = page + 1 < pages();
        addRenderableWidget(Button.builder(Component.translatable("gui.maniaccity.close"), b -> onClose()).bounds(r - 80, foot, 71, 18).build());
    }

    private void updateButtons() {
        for (int i = 0; i < buyButtons.size(); i++) buyButtons.get(i).active = pending == 0 && ClientState.money >= visible.get(page * rows() + i).price;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { if (pending > 0) pending--; updateButtons(); }
    @Override public boolean mouseScrolled(double x, double y, double wheel) { pageBy(wheel > 0 ? -1 : 1); return true; }
    public void receipt(CompoundTag t) {
        String key = t.getString("key");
        status = key.equals("msg.maniaccity.bought") ? Component.translatable(key, Component.Serializer.fromJson(t.getString("model")), t.getInt("price"))
            : Component.translatable(key, t.getInt("price"));
        pending = 0; updateButtons();
    }
    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        renderBackground(g);
        int l = left(), r = l + span(), t = top(), foot = t + 50 + rows() * ROW;
        g.fill(l, t, r, foot + 35, 0xFA14202B);
        g.fill(l, t, r, t + 2, 0xFF57DCC4);
        g.drawString(font, title, l + 9, t + 9, 0xF2F7FA);
        String wallet = ClientState.balance();
        g.drawString(font, wallet, r - 10 - font.width(wallet), t + 9, 0x75E6B3);
        g.drawString(font, Component.literal((page + 1) + " / " + pages()), l + 38, foot + 5, 0xC5D4DD);
        g.drawString(font, font.plainSubstrByWidth(status.getString(), span() - 18), l + 9, foot + 22, 0x95E4D6);
        for (int i = page * rows(); i < Math.min(visible.size(), (page + 1) * rows()); i++) {
            Offer o = visible.get(i);
            int y = t + 48 + i % rows() * ROW, text = l + 34;
            g.fill(l + 5, y, r - 5, y + ROW - 2, o.index == highlight ? 0xFF304856 : 0xFF223442);
            g.fill(l + 5, y, l + 7, y + ROW - 2, 0xFF000000 | o.car.palette[0]);
            g.renderItem(o.stack, l + 12, y + 9);
            g.drawString(font, font.plainSubstrByWidth(o.stack.getHoverName().getString(), r - 84 - text), text, y + 2, 0xFFFFFF);
            g.drawString(font, Component.translatable("car.maniaccity.class." + o.car.cls.key), text, y + 13, 0x78DCC8);
            String spec = Component.translatable("tooltip.maniaccity.car_stats", o.car.topKmh(), o.car.seats.length, Math.round(o.car.tank)).getString();
            g.drawString(font, font.plainSubstrByWidth(spec, r - 84 - text), text, y + 24, 0xCDD7E0);
        }
        super.render(g, mx, my, dt);
    }
}
