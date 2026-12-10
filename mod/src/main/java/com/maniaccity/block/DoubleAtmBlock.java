package com.maniaccity.block;

import com.maniaccity.market.CashMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/**
 * Two-block-tall cash machine: a cabinet below and the screen on top. The bank session is always bound to the lower half.
 * A lower half without a top (ATMs from worlds before 0.15.1) keeps working as a single cabinet.
 */
public class DoubleAtmBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public DoubleAtmBlock() {
        super(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(3).lightLevel(s -> 5));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF); }

    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos pos = c.getClickedPos();
        if (pos.getY() >= c.getLevel().getMaxBuildHeight() - 1 || !c.getLevel().getBlockState(pos.above()).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    /** The screen disappears with its cabinet. A cabinet keeps standing when its screen is lost. */
    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER && dir == Direction.DOWN
            && !(other.is(this) && other.getValue(HALF) == DoubleBlockHalf.LOWER)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            BlockPos top = pos.above();
            BlockState t = level.getBlockState(top);
            if (t.is(this) && t.getValue(HALF) == DoubleBlockHalf.UPPER) {
                level.setBlock(top, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, top, Block.getId(t));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos at, Player p, InteractionHand hand, BlockHitResult hit) {
        if (p instanceof ServerPlayer sp) CashMachine.open(sp, s.getValue(HALF) == DoubleBlockHalf.UPPER ? at.below() : at);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) { return PushReaction.BLOCK; }
}
