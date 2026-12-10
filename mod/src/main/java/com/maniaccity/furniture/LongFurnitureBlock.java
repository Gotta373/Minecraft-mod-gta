package com.maniaccity.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/** Мебель длиной в 2 блока (кровать, ванна): игрок ставит ножную часть, изголовье появляется позади. */
public class LongFurnitureBlock extends FurnitureBlock {
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    private final Map<Direction, VoxelShape> headShapes;

    public LongFurnitureBlock(Properties props, double[] box, double[] box2, double seatHeight) {
        super(props, box, null, seatHeight);
        this.headShapes = makeShapes(box2, null);
        registerDefaultState(defaultBlockState().setValue(PART, BedPart.FOOT));
    }

    private static Direction toOther(BlockState state) {
        Direction f = state.getValue(FACING);
        return state.getValue(PART) == BedPart.FOOT ? f.getOpposite() : f;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PART) == BedPart.HEAD ? headShapes.get(state.getValue(FACING)) : super.getShape(state, level, pos, ctx);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        BlockPos head = ctx.getClickedPos().relative(s.getValue(FACING).getOpposite());
        if (!ctx.getLevel().getBlockState(head).canBeReplaced(ctx) || !ctx.getLevel().getWorldBorder().isWithinBounds(head)) return null;
        return s.setValue(PART, BedPart.FOOT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.relative(state.getValue(FACING).getOpposite()), state.setValue(PART, BedPart.HEAD), Block.UPDATE_ALL);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == toOther(state)) {
            boolean ok = neighbor.is(this) && neighbor.getValue(PART) != state.getValue(PART) && neighbor.getValue(FACING) == state.getValue(FACING);
            return ok ? state : Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == BedPart.HEAD) {
            BlockPos foot = pos.relative(toOther(state));
            BlockState b = level.getBlockState(foot);
            if (b.is(this) && b.getValue(PART) == BedPart.FOOT) {
                level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, foot, Block.getId(b));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
