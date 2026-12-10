package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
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

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Occupation: your gang takes a district. Place the flag inside a city (needs a crew of henchmen and some cash);
 * every morning the neighbourhood pays protection money (dirty). Police notice sooner or later (see OccupationMechanic).
 * Breaking the flag ends the occupation.
 */
public class GangFlagBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(6.0D, 0.0D, 6.0D, 10.0D, 16.0D, 10.0D);

    public GangFlagBlock() {
        super(BlockBehaviour.Properties.of().strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    public static String key(Level level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity who, ItemStack stack) {
        if (level.isClientSide || !(who instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) return;
        PlayerData pd = PlayerData.get(sl.getServer());
        PlayerData.Profile pr = pd.profile(p.getUUID());
        CityData cd = CityData.get(sl.getServer());
        boolean inCity = false;
        for (CityInfo info : cd.cities) {
            if (info.dim().equals(sl.dimension().location().toString())
                && Math.abs(pos.getX() - (info.ox() + CityInfo.SIZE / 2)) < CityInfo.SIZE / 2 + 4
                && Math.abs(pos.getZ() - (info.oz() + CityInfo.SIZE / 2)) < CityInfo.SIZE / 2 + 4) { inCity = true; break; }
        }
        String why = null;
        if (!inCity) why = "msg.maniaccity.occupy_nocity";
        else if (pr.crew.size() < Tuning.OCCUPY_CREW_MIN) why = "msg.maniaccity.occupy_crew";
        else if (nearOther(pd, sl, pos, p.getUUID())) why = "msg.maniaccity.occupy_taken";
        else if (!com.maniaccity.util.Economy.take(p, Tuning.OCCUPY_COST)) why = "msg.maniaccity.occupy_poor";
        if (why != null) {
            sl.removeBlock(pos, false);
            ItemStack back = new ItemStack(this);
            com.maniaccity.util.ItemHelper.give(p, back);
            p.displayClientMessage(Component.translatable(why, Tuning.OCCUPY_COST, Tuning.OCCUPY_CREW_MIN), true);
            return;
        }
        pd.flags.put(key(level, pos), p.getUUID());
        pd.setDirty();
        cd.addSuspicion(p.getUUID(), 6.0f);
        p.sendSystemMessage(Component.translatable("msg.maniaccity.occupy_ok", Tuning.OCCUPY_RADIUS, Tuning.OCCUPY_DAILY_INCOME));
    }

    private static boolean nearOther(PlayerData pd, ServerLevel sl, BlockPos pos, UUID me) {
        String prefix = sl.dimension().location() + "|";
        for (String k : pd.flags.keySet()) {
            if (!k.startsWith(prefix)) continue;
            String[] xyz = k.substring(prefix.length()).split(",");
            int dx = Integer.parseInt(xyz[0]) - pos.getX(), dz = Integer.parseInt(xyz[2]) - pos.getZ();
            if (dx * dx + dz * dz < 4 * Tuning.OCCUPY_RADIUS * Tuning.OCCUPY_RADIUS / 4) return true;
        }
        return false;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        PlayerData pd = PlayerData.get(sp.server);
        UUID owner = pd.flags.get(key(level, pos));
        if (owner == null) return InteractionResult.PASS;
        sp.displayClientMessage(Component.translatable(owner.equals(sp.getUUID()) ? "msg.maniaccity.occupy_yours" : "msg.maniaccity.occupy_other",
            Tuning.OCCUPY_DAILY_INCOME), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            PlayerData pd = PlayerData.get(sl.getServer());
            if (pd.flags.remove(key(level, pos)) != null) pd.setDirty();
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
