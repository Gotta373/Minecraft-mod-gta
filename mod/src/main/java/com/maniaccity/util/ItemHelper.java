package com.maniaccity.util;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ItemHelper {
    private ItemHelper() {}

    public static int count(Player p, Item item) {
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Removes up to amount items; returns how many were removed. */
    public static int consume(Player p, Item item, int amount) {
        int left = amount;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        return amount - left;
    }

    public static void give(Player p, Item item, int amount) {
        int left = amount;
        while (left > 0) {
            int n = Math.min(64, left);
            give(p, new ItemStack(item, n));
            left -= n;
        }
    }

    public static void give(Player p, ItemStack stack) {
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false);
        }
    }
}
