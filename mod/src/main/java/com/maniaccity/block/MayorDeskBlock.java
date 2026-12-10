package com.maniaccity.block;

import com.maniaccity.mechanic.Government;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

/**
 * The desk in the town hall opens the town hall window: the passport office, the state of the city, the elections and, for
 * the ruler, the cabinet (budget, taxes, police, laws, government posts, rallies, building). See civic/CivicService.
 */
public class MayorDeskBlock extends Block {
    public MayorDeskBlock() {
        super(BlockBehaviour.Properties.of().strength(3.0F, 12.0F).sound(SoundType.WOOD));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.CONSUME;
        }
        Government.useDesk(p, sl, pos);
        return InteractionResult.CONSUME;
    }
}
