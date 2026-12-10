package com.maniaccity.util;

import com.maniaccity.data.CityData;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Arrest takes every item. Money lives in the bank account and stays available for lawyers and bribes.
 * Body parts, organs, bags and killing tools are destroyed as evidence; the rest waits in a locker until release.
 */
public final class Locker {
    private Locker() {}

    public static void confiscate(CityData data, ServerPlayer p) {
        ListTag list = data.lockers.computeIfAbsent(p.getUUID(), k -> new ListTag());
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof EvidenceItem) {
                data.destroy(EvidenceItem.getEvidenceId(s));
            } else if (s.getItem() instanceof ButcherBagItem) {
                for (ItemStack inner : ButcherBagItem.contents(s)) data.destroy(EvidenceItem.getEvidenceId(inner));
            } else if (s.is(ModItems.CLEAVER.get()) || s.is(ModItems.SCALPEL.get())) {
                // destroyed as a weapon
            } else {
                list.add(s.save(new CompoundTag()));
            }
            inv.setItem(i, ItemStack.EMPTY);
        }
        data.setDirty();
    }

    public static void restore(CityData data, ServerPlayer p) {
        ListTag list = data.lockers.remove(p.getUUID());
        if (list == null) return;
        for (Tag t : list) ItemHelper.give(p, ItemStack.of((CompoundTag) t));
        data.setDirty();
    }
}
