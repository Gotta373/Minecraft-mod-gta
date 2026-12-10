package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.casino.CasinoService;
import com.maniaccity.data.PlayerData;
import com.maniaccity.util.Economy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
 * The casino's licence desk. Click to buy the casino. The owner clicks to collect the vault (declared income);
 * Shift + click launders dirty money through the house (daily cap, the house keeps a cut, the tax office watches).
 */
public class CasinoDeedBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 6.0D, 14.0D, 14.0D, 10.0D);

    public CasinoDeedBlock() {
        super(BlockBehaviour.Properties.of().strength(3.0F, 8.0F).sound(SoundType.METAL).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.CONSUME;
        }
        PlayerData pd = PlayerData.get(sl.getServer());
        String key = CasinoService.siteKey(sl, pos);
        PlayerData.Casino c = pd.casinos.get(key);
        if (c == null) {
            if (!Economy.take(p, Tuning.CASINO_PRICE)) return InteractionResult.CONSUME;
            c = new PlayerData.Casino();
            c.owner = p.getUUID();
            c.ownerName = p.getGameProfile().getName();
            pd.casinos.put(key, c);
            pd.setDirty();
            p.displayClientMessage(Component.translatable("msg.maniaccity.casino_bought", Tuning.CASINO_PRICE), false);
        } else if (!c.owner.equals(p.getUUID())) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.casino_owned_by", c.ownerName), true);
        } else if (p.isShiftKeyDown()) {
            PlayerData.Profile pr = pd.profile(p.getUUID());
            long room = Tuning.LAUNDER_DAILY_CAP - pr.laundered;
            long amount = Math.min(pr.dirty, room);
            if (amount <= 0) {
                p.displayClientMessage(Component.translatable(pr.dirty <= 0 ? "msg.maniaccity.launder_nothing" : "msg.maniaccity.launder_cap"), true);
            } else {
                pr.dirty -= amount;
                pr.laundered += amount;
                long clean = Math.round(amount * Tuning.LAUNDER_CUT);
                pr.money += clean;
                pd.setDirty();
                p.displayClientMessage(Component.translatable("msg.maniaccity.launder_done", amount, clean), false);
            }
        } else {
            long v = Math.max(0, c.vault);
            if (v > 0) {
                c.vault = 0;
                pd.setDirty();
                Economy.addIncome(p, v);
                p.displayClientMessage(Component.translatable("msg.maniaccity.casino_collected", v), true);
            } else {
                p.displayClientMessage(Component.translatable("msg.maniaccity.casino_vault", c.vault), true);
            }
        }
        return InteractionResult.CONSUME;
    }
}
