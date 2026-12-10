package com.maniaccity.block;

import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A price list: the displayed stacks are samples, and purchases use the player's city wallet. */
public class CanteenCounterBlock extends Block {
    private record Dish(Item food, int price) {}
    private static final Dish[] MENU = {new Dish(Items.BREAD,1), new Dish(Items.BAKED_POTATO,1),
        new Dish(Items.APPLE,1), new Dish(Items.PUMPKIN_PIE,2), new Dish(Items.RABBIT_STEW,2)};

    public CanteenCounterBlock() { super(Properties.of().strength(2).sound(SoundType.WOOD)); }

    @Override public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && hand == InteractionHand.MAIN_HAND)
            sp.openMenu(new SimpleMenuProvider((id,inv,p) -> new CounterMenu(id,inv,pos), Component.translatable("menu.maniaccity.canteen")));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static class CounterMenu extends ChestMenu {
        private final BlockPos counter;
        public CounterMenu(int id, Inventory inv, BlockPos pos) {
            super(MenuType.GENERIC_9x1,id,inv,new SimpleContainer(9),1);
            counter = pos.immutable();
            for (int i=0;i<MENU.length;i++) {
                Dish dish = MENU[i];
                ItemStack icon = new ItemStack(dish.food());
                icon.setHoverName(Component.translatable("menu.maniaccity.dish",icon.getHoverName(),dish.price()));
                getSlot(i+2).set(icon);
            }
        }
        @Override public boolean stillValid(Player p) {
            return p.level().getBlockState(counter).getBlock() instanceof CanteenCounterBlock
                && p.distanceToSqr(counter.getX()+.5,counter.getY()+.5,counter.getZ()+.5) <= 64;
        }
        @Override public void clicked(int slot, int button, ClickType type, Player player) {
            if (!(player instanceof ServerPlayer sp)) return;
            if (slot >= 2 && slot < MENU.length+2 && button == 0 && type == ClickType.PICKUP
                && getCarried().isEmpty() && stillValid(sp) && !sp.isSpectator()) {
                Dish dish = MENU[slot-2];
                var food = new ItemStack(dish.food());
                var inv = sp.getInventory();
                if (inv.getFreeSlot() < 0 && inv.getSlotWithRemainingSpace(food) < 0)
                    sp.displayClientMessage(Component.translatable("msg.maniaccity.canteen_full"),true);
                else if (Economy.take(sp,dish.price())) {
                    inv.add(food);
                    sp.displayClientMessage(Component.translatable("msg.maniaccity.canteen_bought",dish.food().getDescription(),dish.price()),true);
                }
            }
            sendAllDataToRemote(); // vanilla chest client predicts a normal pickup; restore its cursor and samples
        }
        @Override public ItemStack quickMoveStack(Player p,int slot) { return ItemStack.EMPTY; }
    }
}
