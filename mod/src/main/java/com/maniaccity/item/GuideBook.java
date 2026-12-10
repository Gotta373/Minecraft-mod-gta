package com.maniaccity.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The guide: a vanilla written book whose pages are translatable components, so everyone reads it in their own language.
 * Pages are lang keys "guide.maniaccity.p1" .. "p{PAGES}".
 */
public final class GuideBook {
    private GuideBook() {}

    public static final int PAGES = 33;

    public static ItemStack create() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Maniac City");
        tag.putString("author", "Maniac City");
        tag.putInt("generation", 0);
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        for (int i = 1; i <= PAGES; i++) {
            pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.translatable("guide.maniaccity.p" + i))));
        }
        tag.put("pages", pages);
        book.setHoverName(Component.translatable("item.maniaccity.guide"));
        return book;
    }
}
