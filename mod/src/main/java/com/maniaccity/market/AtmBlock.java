package com.maniaccity.market;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

public final class AtmBlock extends HorizontalDirectionalBlock {
    public AtmBlock() {
        super(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(3).lightLevel(s -> 5));
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos at,Player p,InteractionHand hand,BlockHitResult hit){
        if(p instanceof ServerPlayer sp) CashMachine.open(sp,at);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
