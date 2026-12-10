package com.maniaccity.item;

import com.maniaccity.alcohol.IntoxicationService;
import com.maniaccity.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import javax.annotation.Nullable;
import java.util.List;

public final class AlcoholItem extends Item {
    private static final String LEFT = "RemainingDrinkMl";
    private final int volume;
    private final int serving;
    private final double abv;
    private final boolean can;

    public AlcoholItem(Properties properties, int volume, int serving, double abv, boolean can) {
        super(properties.stacksTo(1));
        this.volume = volume;
        this.serving = serving;
        this.abv = abv;
        this.can = can;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack) { return 26; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        if (!(living instanceof Player player)) return stack;
        int left = remaining(stack);
        int sip = Math.min(left, serving);
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
            serverPlayer.awardStat(Stats.ITEM_USED.get(this));
            IntoxicationService.drink(serverPlayer, sip, abv);
            serverPlayer.gameEvent(GameEvent.DRINK);
        }
        if (player.getAbilities().instabuild) return stack;
        if (left == sip) return new ItemStack(can ? ModItems.EMPTY_DRINK_CAN.get() : Items.GLASS_BOTTLE);
        stack.getOrCreateTag().putInt(LEFT, left - sip);
        return stack;
    }

    @Override public boolean isBarVisible(ItemStack stack) { return remaining(stack) < volume; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13.0F * remaining(stack) / volume); }
    @Override public int getBarColor(ItemStack stack) { return 0xE0AC59; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        String strength = abv == (int) abv ? Integer.toString((int) abv) : Double.toString(abv);
        tips.add(Component.translatable("tooltip.maniaccity.alcohol.abv", strength).withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.maniaccity.alcohol.remaining", remaining(stack), volume).withStyle(ChatFormatting.GRAY));
    }

    private int remaining(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(LEFT)
            ? Math.max(1, Math.min(volume, stack.getTag().getInt(LEFT))) : volume;
    }
}
