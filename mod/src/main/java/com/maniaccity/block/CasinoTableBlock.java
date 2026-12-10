package com.maniaccity.block;

import com.maniaccity.casino.CasinoService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;

/** Casino table: opens the gambling screen (slots, roulette, blackjack). Only works inside a city's casino. */
public class CasinoTableBlock extends Block {
    public CasinoTableBlock() {
        super(BlockBehaviour.Properties.of().strength(2.0F, 6.0F).sound(SoundType.WOOD));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p) {
            CasinoService.open(p);
        }
        return InteractionResult.CONSUME;
    }
}
