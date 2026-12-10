package com.maniaccity.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** A body part or organ. Carries the id of its {@link com.maniaccity.data.Evidence} in NBT. */
public class EvidenceItem extends Item {
    private final boolean organ;
    private final int load;

    public EvidenceItem(Properties props, boolean organ, int load) {
        super(props.stacksTo(1));
        this.organ = organ;
        this.load = load;
    }

    public boolean isOrgan() { return organ; }

    /** Weight points: carrying lots of load in a bag slows the player. */
    public int load() { return load; }

    @Nullable
    public static UUID getEvidenceId(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t != null && t.hasUUID("Evidence") ? t.getUUID("Evidence") : null;
    }

    public static void setEvidence(ItemStack stack, UUID evidence, String victimName) {
        CompoundTag t = stack.getOrCreateTag();
        t.putUUID("Evidence", evidence);
        t.putString("VictimName", victimName);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        CompoundTag t = stack.getTag();
        if (t != null && !t.getString("VictimName").isEmpty()) {
            tips.add(Component.translatable("tooltip.maniaccity.victim", t.getString("VictimName"))
                .withStyle(ChatFormatting.DARK_RED));
        }
        tips.add(Component.translatable("tooltip.maniaccity.smells").withStyle(ChatFormatting.GRAY));
    }
}
