package com.maniaccity.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Диван: соседние секции с тем же направлением соединяются в один длинный диван. */
public class SofaBlock extends FurnitureBlock {
    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);

    public SofaBlock(Properties props, double[] box, double[] box2, double seatHeight) {
        super(props, box, box2, seatHeight);
        registerDefaultState(defaultBlockState().setValue(SHAPE, Shape.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s.setValue(SHAPE, computeShape(ctx.getLevel(), ctx.getClickedPos(), s.getValue(FACING)));
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(SHAPE, computeShape(level, pos, state.getValue(FACING)));
    }

    /** Сторона модели -x = facing.getCounterClockWise(). */
    public static Shape computeShape(BlockGetter level, BlockPos pos, Direction facing) {
        boolean minus = connects(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
        boolean plus = connects(level.getBlockState(pos.relative(facing.getClockWise())), facing);
        if (minus && plus) return Shape.MIDDLE;
        if (plus) return Shape.LEFT;
        if (minus) return Shape.RIGHT;
        return Shape.SINGLE;
    }

    private static boolean connects(BlockState s, Direction facing) {
        return s.getBlock() instanceof SofaBlock && s.getValue(FACING) == facing;
    }

    public enum Shape implements StringRepresentable {
        SINGLE("single"), LEFT("left"), MIDDLE("middle"), RIGHT("right");
        private final String name;
        Shape(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
    }
}
