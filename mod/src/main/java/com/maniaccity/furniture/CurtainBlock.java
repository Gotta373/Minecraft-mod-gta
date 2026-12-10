package com.maniaccity.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Шторы: ставятся сеткой любого размера под окно.
 * По ширине складываются в одно полотно (shape), карниз рисуется только у верхнего ряда (top),
 * ПКМ раздвигает/задвигает всё полотно целиком.
 */
public class CurtainBlock extends FurnitureBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final EnumProperty<SofaBlock.Shape> SHAPE = SofaBlock.SHAPE;
    private static final int MAX_TOGGLE = 64;

    public CurtainBlock(Properties props, double[] box) {
        super(props, box, null, 0);
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(SHAPE, SofaBlock.Shape.SINGLE).setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN, SHAPE, TOP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        Direction f = s.getValue(FACING);
        BlockPos pos = ctx.getClickedPos();
        boolean open = false;
        for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, f.getClockWise(), f.getCounterClockWise()}) {
            BlockState n = ctx.getLevel().getBlockState(pos.relative(d));
            if (connects(n, f)) { open = n.getValue(OPEN); break; }
        }
        return update(s.setValue(OPEN, open), ctx.getLevel(), pos);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return update(state, level, pos);
    }

    private BlockState update(BlockState state, BlockGetter level, BlockPos pos) {
        Direction f = state.getValue(FACING);
        boolean minus = connects(level.getBlockState(pos.relative(f.getCounterClockWise())), f);
        boolean plus = connects(level.getBlockState(pos.relative(f.getClockWise())), f);
        SofaBlock.Shape shape = minus && plus ? SofaBlock.Shape.MIDDLE : plus ? SofaBlock.Shape.LEFT : minus ? SofaBlock.Shape.RIGHT : SofaBlock.Shape.SINGLE;
        boolean top = !connects(level.getBlockState(pos.above()), f);
        return state.setValue(SHAPE, shape).setValue(TOP, top);
    }

    private static boolean connects(BlockState s, Direction facing) {
        return s.getBlock() instanceof CurtainBlock && s.getValue(FACING) == facing;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Direction f = state.getValue(FACING);
        boolean open = !state.getValue(OPEN);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        seen.add(pos);
        Direction[] dirs = {Direction.UP, Direction.DOWN, f.getClockWise(), f.getCounterClockWise()};
        while (!queue.isEmpty() && seen.size() <= MAX_TOGGLE) {
            BlockPos p = queue.poll();
            level.setBlock(p, level.getBlockState(p).setValue(OPEN, open), Block.UPDATE_CLIENTS);
            for (Direction d : dirs) {
                BlockPos n = p.relative(d);
                if (!seen.contains(n) && connects(level.getBlockState(n), f)) {
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, open ? 1.2F : 0.9F);
        return InteractionResult.CONSUME;
    }
}
