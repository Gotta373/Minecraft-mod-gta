package com.maniaccity.item;

import com.maniaccity.data.PlayerData;
import com.maniaccity.util.Economy;
import com.maniaccity.util.OilMarket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

public final class FlameCanItem extends Item {
    private final int capacity;
    public FlameCanItem(Properties properties, int capacity) {
        super(properties);
        this.capacity = capacity;
    }
    public int fuel(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getInt("Fuel"), 0, capacity) : 0;
    }
    public void setFuel(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt("Fuel", Mth.clamp(value, 0, capacity));
    }
    public void fill(ServerPlayer player, ItemStack stack, BlockPos pos) {
        var data = PlayerData.get(player.server);
        int price = Math.max(1, OilMarket.pricePerLiter(data));
        int current = fuel(stack), missing = capacity - current;
        int amount = (int)Math.min(missing, Math.max(0, Economy.balance(player) / price));
        if (missing == 0) player.displayClientMessage(Component.translatable("msg.maniaccity.pump_full"), true);
        else if (amount == 0) player.displayClientMessage(Component.translatable("msg.maniaccity.pump_no_money", price), true);
        else if (Economy.take(player, (long)amount * price)) {
            setFuel(stack, current + amount);
            OilMarket.stockOut(data, amount);
            player.level().playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, .7F, .85F);
            player.displayClientMessage(Component.translatable("msg.maniaccity.pump_filled", amount, amount * price), true);
        }
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable("fuel.can.level", fuel(stack), capacity));
    }
    @Override public boolean isBarVisible(ItemStack stack) { return fuel(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F * fuel(stack) / capacity); }
    @Override public int getBarColor(ItemStack stack) { return 0xe5ad45; }
}
