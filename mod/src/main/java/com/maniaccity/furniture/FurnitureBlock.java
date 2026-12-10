package com.maniaccity.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Базовый блок мебели: смотрит на игрока, имеет хитбокс из модели, может быть сиденьем. */
public class FurnitureBlock extends HorizontalDirectionalBlock {
    protected final Map<Direction, VoxelShape> shapes;
    protected final double seatHeight;

    public FurnitureBlock(Properties props, double[] box, double[] box2, double seatHeight) {
        super(props);
        this.shapes = makeShapes(box, box2);
        this.seatHeight = seatHeight;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** box задан для модели, повёрнутой на север; поворачиваем для остальных сторон. */
    public static Map<Direction, VoxelShape> makeShapes(double[] box, double[] box2) {
        Map<Direction, VoxelShape> map = new EnumMap<>(Direction.class);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = rotated(box, d);
            if (box2 != null) s = Shapes.or(s, rotated(box2, d));
            map.put(d, s);
        }
        return map;
    }

    public static VoxelShape rotated(double[] b, Direction d) {
        double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
        return switch (d) {
            case EAST -> Block.box(16 - z2, b[1], x1, 16 - z1, b[4], x2);
            case SOUTH -> Block.box(16 - x2, b[1], 16 - z2, 16 - x1, b[4], 16 - z1);
            case WEST -> Block.box(z1, b[1], 16 - x2, z2, b[4], 16 - x1);
            default -> Block.box(x1, b[1], z1, x2, b[4], z2);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (seatHeight > 0 && !player.isShiftKeyDown()) return SeatEntity.sit(level, pos, seatHeight / 16.0, player);
        return InteractionResult.PASS;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
