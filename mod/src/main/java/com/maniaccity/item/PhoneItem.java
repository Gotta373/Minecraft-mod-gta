package com.maniaccity.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Right click to open the phone screen.
 * Supports normal smartphones (tier 0..3), the starter cracked old phone (cracked=true: random shutoffs),
 * and the village button phone (balance and work shifts).
 */
public class PhoneItem extends Item {
    private final int tier;
    private final boolean cracked;
    private final boolean buttonOnly;

    public PhoneItem(Properties props) { this(props, 0, false, false); }

    public PhoneItem(Properties props, int tier) { this(props, tier, false, false); }

    public PhoneItem(Properties props, int tier, boolean cracked, boolean buttonOnly) {
        super(props.stacksTo(1));
        this.tier = tier;
        this.cracked = cracked;
        this.buttonOnly = buttonOnly;
    }

    public int tier() { return tier; }
    public boolean isCracked() { return cracked; }
    public boolean isButtonOnly() { return buttonOnly; }

    /** The best phone the player carries (-1 when none). Better phones give cheaper taxis and a nicer screen. */
    public static int bestTier(Player p) {
        int best = -1;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).getItem() instanceof PhoneItem ph) best = Math.max(best, ph.tier);
        }
        return best;
    }

    /** Taxi discount in percent per tier. */
    public static int taxiDiscount(int tier) {
        return switch (tier) { case 1 -> 15; case 2 -> 30; case 3 -> 50; default -> 0; };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            com.maniaccity.phone.PhoneService.open(sp, hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        if (cracked) {
            tips.add(Component.translatable("tooltip.maniaccity.phone_cracked").withStyle(ChatFormatting.GRAY));
        } else if (buttonOnly) {
            tips.add(Component.translatable("tooltip.maniaccity.phone_button").withStyle(ChatFormatting.GRAY));
        } else {
            tips.add(Component.translatable("tooltip.maniaccity.phone").withStyle(ChatFormatting.GRAY));
            if (tier > 0) tips.add(Component.translatable("tooltip.maniaccity.phone_perk", taxiDiscount(tier)).withStyle(ChatFormatting.GOLD));
        }
    }
}
