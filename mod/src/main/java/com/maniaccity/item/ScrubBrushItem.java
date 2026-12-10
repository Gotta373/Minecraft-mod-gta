package com.maniaccity.item;

import com.maniaccity.block.BloodBlock;
import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Scrubs blood off surfaces. A water bucket in the other hand cleans three layers at once. */
public class ScrubBrushItem extends Item {
    public ScrubBrushItem(Properties props) {
        super(props); // durability already limits the stack to 1; calling stacksTo after durability() throws
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;

        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModBlocks.BLOOD.get())) {
            pos = pos.relative(ctx.getClickedFace());
            state = level.getBlockState(pos);
        }
        if (!state.is(ModBlocks.BLOOD.get())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        boolean water = player.getOffhandItem().is(Items.WATER_BUCKET) || player.getMainHandItem().is(Items.WATER_BUCKET);
        int lvl = state.getValue(BloodBlock.LEVEL) - (water ? 3 : 1);
        if (lvl <= 0) {
            level.removeBlock(pos, false); // BloodBlock.onRemove destroys the evidence
        } else {
            level.setBlock(pos, state.setValue(BloodBlock.LEVEL, lvl), 3);
        }
        ((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 8, 0.3, 0.05, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.8F, 1.0F);
        ItemStack stack = ctx.getItemInHand();
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(ctx.getHand()));
        return InteractionResult.CONSUME;
    }
}
