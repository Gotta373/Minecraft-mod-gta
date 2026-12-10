package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.data.PlayerData;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Levels;
import com.maniaccity.util.OilField;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Oil derrick. Its yield depends on the deposit under it (see OilField and the seismic scanner). Oil accrues
 * while you are away; right click collects barrels, sneak + right click shows the status.
 */
public class OilDerrickBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 16.0D, 15.0D);

    public OilDerrickBlock() {
        super(BlockBehaviour.Properties.of().strength(3.0F, 8.0F).sound(SoundType.METAL).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    private static String key(ServerLevel sl, BlockPos pos) {
        return PlayerData.propKey(Levels.dimOf(sl), pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel sl && placer instanceof ServerPlayer p) {
            PlayerData pd = PlayerData.get(sl.getServer());
            PlayerData.Derrick d = new PlayerData.Derrick();
            d.owner = p.getUUID();
            d.last = sl.getGameTime();
            pd.derricks.put(key(sl, pos), d);
            pd.setDirty();
            int rating = OilField.ratingAt(sl, pos.getX(), pos.getZ());
            p.displayClientMessage(Component.translatable(OilField.yield(rating) > 0 ? "msg.maniaccity.derrick_ok" : "msg.maniaccity.derrick_dry",
                OilField.yield(rating)), true);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            PlayerData pd = PlayerData.get(sl.getServer());
            if (pd.derricks.remove(key(sl, pos)) != null) pd.setDirty();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.CONSUME;
        }
        PlayerData pd = PlayerData.get(sl.getServer());
        PlayerData.Derrick d = pd.derricks.get(key(sl, pos));
        if (d == null) { // placed without an owner (command, structure): the first visitor claims it
            d = new PlayerData.Derrick();
            d.owner = p.getUUID();
            d.last = sl.getGameTime();
            pd.derricks.put(key(sl, pos), d);
        }
        if (!d.owner.equals(p.getUUID())) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.derrick_not_yours"), true);
            return InteractionResult.CONSUME;
        }
        int yield = OilField.yield(OilField.ratingAt(sl, pos.getX(), pos.getZ()));
        long periods = (sl.getGameTime() - d.last) / Tuning.DERRICK_INTERVAL;
        if (periods > 0) {
            d.stored = (int) Math.min(Tuning.DERRICK_CAP, d.stored + periods * yield);
            d.last += periods * Tuning.DERRICK_INTERVAL;
        }
        pd.setDirty();
        if (p.isShiftKeyDown() || yield == 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.derrick_status", yield, d.stored), true);
        } else if (d.stored > 0) {
            com.maniaccity.entity.CarEntity tanker = sl.getEntitiesOfClass(com.maniaccity.entity.CarEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(9.0D),
                e -> e.isAlive() && e.isTanker() && p.getUUID().equals(e.getOwner()) && !e.isShiftLoan()
                    && !e.isShiftCargo() && !com.maniaccity.phone.CityJobs.assigned(e)).stream()
                .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)))
                .orElse(null);
            if (tanker != null) {
                if (tanker.isEngineOn()) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.pump_engine_on"), true);
                    return InteractionResult.CONSUME;
                }
                int space = (int) ((tanker.getCisternMax() - tanker.getCisternFuel()) / Tuning.LITERS_PER_BARREL);
                if (space <= 0) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.cistern_full"), true);
                    return InteractionResult.CONSUME;
                }
                int n = Math.min(d.stored, space);
                d.stored -= n;
                pd.setDirty();
                float added = tanker.addCisternFuel(n * Tuning.LITERS_PER_BARREL);
                sl.playSound(null, pos, net.minecraft.sounds.SoundEvents.BUCKET_FILL, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.7F);
                p.displayClientMessage(Component.translatable("msg.maniaccity.derrick_pumped_tanker",
                    Math.round(added), Math.round(tanker.getCisternFuel()), Math.round(tanker.getCisternMax())), true);
                return InteractionResult.CONSUME;
            }
            d.stored -= 1;
            pd.setDirty();
            ItemStack out = new ItemStack(ModItems.OIL_BARREL.get(), 1);
            if (!p.getInventory().add(out)) p.drop(out, false);
            p.displayClientMessage(Component.translatable("msg.maniaccity.derrick_one_barrel", d.stored), true);
        } else {
            p.displayClientMessage(Component.translatable("msg.maniaccity.derrick_empty"), true);
        }
        return InteractionResult.CONSUME;
    }
}
