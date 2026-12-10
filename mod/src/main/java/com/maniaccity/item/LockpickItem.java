package com.maniaccity.item;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.LosHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Opens iron doors (cells!) without redstone. May fail, break, and be seen. */
public class LockpickItem extends Item {
    public LockpickItem(Properties props) {
        super(props.stacksTo(16));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (player == null || !(state.getBlock() instanceof DoorBlock door)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ServerLevel sl = (ServerLevel) level;

        boolean seen = !sl.getEntitiesOfClass(CitizenEntity.class, player.getBoundingBox().inflate(12.0D),
            c -> c.isAlive() && LosHelper.canSee(c, player.getEyePosition(), 12.0D)).isEmpty();
        if (sl.random.nextFloat() < Tuning.LOCKPICK_SUCCESS) {
            door.setOpen(player, level, state, pos, !state.getValue(DoorBlock.OPEN));
            level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.6F, 1.4F);
            if (seen) CityData.get(sl.getServer()).addSuspicion(player.getUUID(), 6f);
            if (seen && player instanceof ServerPlayer) Dispatcher.call(sl, DispatchType.POLICE, player.position(), player.getUUID());
        } else {
            level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
            if (sl.random.nextFloat() < 0.3f) ctx.getItemInHand().shrink(1);
            if (seen) Dispatcher.call(sl, DispatchType.POLICE, player.position(), player.getUUID());
        }
        return InteractionResult.CONSUME;
    }
}
