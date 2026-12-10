package com.maniaccity.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.maniaccity.util.ItemHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Bag for carrying body parts and organs. Sneak + right click stores the item from the other hand,
 * plain right click takes the last item out. {@code packaging} multiplies the smell of what is inside.
 */
public class ButcherBagItem extends Item {
    private final float packaging;
    private final int capacity;

    public ButcherBagItem(Properties props, float packaging, int capacity) {
        super(props.stacksTo(1));
        this.packaging = packaging;
        this.capacity = capacity;
    }

    public float packaging() { return packaging; }
    public int capacity() { return capacity; }

    public static List<ItemStack> contents(ItemStack bag) {
        List<ItemStack> out = new ArrayList<>();
        CompoundTag t = bag.getTag();
        if (t == null) return out;
        for (Tag e : t.getList("Contents", Tag.TAG_COMPOUND)) {
            out.add(ItemStack.of((CompoundTag) e));
        }
        return out;
    }

    private static void write(ItemStack bag, List<ItemStack> items) {
        ListTag list = new ListTag();
        for (ItemStack s : items) list.add(s.save(new CompoundTag()));
        bag.getOrCreateTag().put("Contents", list);
    }

    public static int load(ItemStack bag) {
        int sum = 0;
        for (ItemStack s : contents(bag)) {
            if (s.getItem() instanceof EvidenceItem ei) sum += ei.load();
        }
        return sum;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bag = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(bag);

        List<ItemStack> items = contents(bag);
        if (player.isShiftKeyDown()) {
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack in = player.getItemInHand(other);
            if (in.getItem() instanceof EvidenceItem && items.size() < capacity) {
                items.add(in.copy());
                in.shrink(1);
                write(bag, items);
                player.displayClientMessage(Component.translatable("msg.maniaccity.bag_stored", items.size(), capacity), true);
                return InteractionResultHolder.consume(bag);
            }
            player.displayClientMessage(Component.translatable("msg.maniaccity.bag_cannot_store"), true);
            return InteractionResultHolder.fail(bag);
        }
        if (items.isEmpty()) {
            player.displayClientMessage(Component.translatable("msg.maniaccity.bag_empty"), true);
            return InteractionResultHolder.fail(bag);
        }
        ItemStack out = items.remove(items.size() - 1);
        write(bag, items);
        ItemHelper.give(player, out);
        player.displayClientMessage(Component.translatable("msg.maniaccity.bag_taken", items.size(), capacity), true);
        return InteractionResultHolder.consume(bag);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || entity.tickCount % 40 != 0 || !(entity instanceof LivingEntity le)) return;
        int load = load(stack);
        if (load >= 14) le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, true, false, true));
        else if (load >= 8) le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.maniaccity.bag_contents", contents(stack).size(), capacity)
            .withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.maniaccity.bag_usage").withStyle(ChatFormatting.DARK_GRAY));
    }
}
