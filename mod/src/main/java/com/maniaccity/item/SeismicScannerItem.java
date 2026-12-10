package com.maniaccity.item;

import com.maniaccity.util.OilField;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right click: how much oil lies under your feet and where the richest field within ~130 blocks is. */
public class SeismicScannerItem extends Item {
    public SeismicScannerItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel sl)) return InteractionResultHolder.success(stack);
        int rx = Math.floorDiv(player.getBlockX(), OilField.REGION), rz = Math.floorDiv(player.getBlockZ(), OilField.REGION);
        int here = OilField.rating(sl, rx, rz);
        int best = -1, bx = 0, bz = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int r = OilField.rating(sl, rx + dx, rz + dz);
                double d = Math.hypot(dx, dz);
                if (r > best || (r == best && d < Math.hypot(bx, bz))) { best = r; bx = dx; bz = dz; }
            }
        }
        player.displayClientMessage(Component.translatable("msg.maniaccity.scan_here", here, OilField.yield(here)), false);
        if (bx == 0 && bz == 0) {
            player.displayClientMessage(Component.translatable("msg.maniaccity.scan_best_here"), true);
        } else {
            String dir = (bz < 0 ? "N" : bz > 0 ? "S" : "") + (bx > 0 ? "E" : bx < 0 ? "W" : "");
            player.displayClientMessage(Component.translatable("msg.maniaccity.scan_best", best, OilField.yield(best), dir,
                (int) (Math.hypot(bx, bz) * OilField.REGION)), true);
        }
        player.getCooldowns().addCooldown(this, 40);
        return InteractionResultHolder.success(stack);
    }
}
