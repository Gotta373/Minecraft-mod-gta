package com.maniaccity.client;

import com.maniaccity.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A seller's counter or a shop window: item icon and price button, 18 offers per page. Prices are checked again on the server.
 * A window sends the position of the case instead of a vendor id.
 */
public class ShopScreen extends Screen {
    private static final int PER_PAGE = 18, COLS = 3, ROW_H = 24;
    private final int vendor;
    private final boolean hasPos;
    private final long pos;
    private final String name;
    private final List<ItemStack> stacks = new ArrayList<>();
    private final List<Integer> prices = new ArrayList<>();
    private int page;

    public ShopScreen(CompoundTag data) {
        super(Component.translatable(data.getString("title")));
        this.vendor = data.getInt("vendor");
        this.hasPos = data.contains("pos");
        this.pos = data.getLong("pos");
        this.name = data.getString("name");
        ListTag list = data.getList("offers", Tag.TAG_COMPOUND);
        for (Tag t : list) {
            CompoundTag e = (CompoundTag) t;
            stacks.add(ItemStack.of(e.getCompound("item")));
            prices.add(e.getInt("price"));
        }
    }

    private int pages() {
        return Math.max(1, (stacks.size() + PER_PAGE - 1) / PER_PAGE);
    }

    private int cols() {
        return stacks.size() > 8 ? COLS : 2;
    }

    private int x0() {
        return width / 2 - cols() * 135 / 2 + 5;
    }

    private int y0() {
        int rows = (Math.min(PER_PAGE, stacks.size()) + cols() - 1) / cols();
        return Math.max(40, height / 2 - rows * ROW_H / 2 - 10);
    }

    @Override
    protected void init() {
        int from = page * PER_PAGE, to = Math.min(stacks.size(), from + PER_PAGE);
        for (int i = from; i < to; i++) {
            final int idx = i;
            int x = x0() + ((i - from) % cols()) * 135, y = y0() + ((i - from) / cols()) * ROW_H;
            addRenderableWidget(Button.builder(Component.literal("$" + prices.get(i)), b -> {
                CompoundTag t = new CompoundTag();
                if (hasPos) t.putLong("pos", pos); else t.putInt("vendor", vendor);
                t.putInt("index", idx);
                Net.sendToServer("buy", t);
            }).bounds(x + 22, y, 100, 20).build());
        }
        if (pages() > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> { page = Math.max(0, page - 1); rebuildWidgets(); })
                .bounds(width / 2 - 90, height - 30, 40, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> { page = Math.min(pages() - 1, page + 1); rebuildWidgets(); })
                .bounds(width / 2 + 50, height - 30, 40, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.maniaccity.close"), b -> onClose())
            .bounds(width / 2 - 40, height - 30, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, name.isEmpty() ? title : title.copy().append(" — " + name), width / 2, 12, 0xFFFFFF);
        g.drawCenteredString(font, ClientState.balance() + (pages() > 1 ? "   " + (page + 1) + "/" + pages() : ""), width / 2, 24, 0x7CFC00);
        int from = page * PER_PAGE, to = Math.min(stacks.size(), from + PER_PAGE);
        for (int i = from; i < to; i++) {
            int x = x0() + ((i - from) % cols()) * 135, y = y0() + ((i - from) / cols()) * ROW_H;
            g.renderItem(stacks.get(i), x + 2, y + 2);
            g.renderItemDecorations(font, stacks.get(i), x + 2, y + 2);
        }
        super.render(g, mx, my, pt);
        for (int i = from; i < to; i++) {
            int x = x0() + ((i - from) % cols()) * 135, y = y0() + ((i - from) / cols()) * ROW_H;
            if (mx >= x && mx <= x + 20 && my >= y && my <= y + 20) g.renderTooltip(font, stacks.get(i), mx, my);
        }
    }
}
