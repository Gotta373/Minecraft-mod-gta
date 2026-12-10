package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Shops;
import com.maniaccity.util.Economy;
import com.maniaccity.util.ItemHelper;
import com.maniaccity.util.LosHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/**
 * Shop window: 0 phones, 1 clothes, 2 tools, 3 jewellery. Right click opens the shop menu of that kind,
 * Shift + right click smashes the glass and grabs the exhibit (witnesses call the police). The shop restocks it later.
 */
public class DisplayCaseBlock extends Block {
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 3);
    public static final BooleanProperty LOOTED = BooleanProperty.create("looted");

    public DisplayCaseBlock() {
        super(BlockBehaviour.Properties.of().strength(1.0F, 3.0F).sound(SoundType.GLASS).noOcclusion().randomTicks());
        registerDefaultState(stateDefinition.any().setValue(KIND, 0).setValue(LOOTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(KIND, LOOTED);
    }

    private static ItemStack exhibit(BlockState state, BlockPos pos, int[] priceOut) {
        Shops.bootstrap();
        List<Shops.Offer> list = Shops.caseOffers(state.getValue(KIND));
        Shops.Offer o = list.get(Math.floorMod(pos.getX() * 31 + pos.getZ() * 17 + pos.getY(), list.size()));
        priceOut[0] = o.price();
        return o.stack().get();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ServerLevel sl = (ServerLevel) level;
        if (state.getValue(LOOTED)) {
            sp.displayClientMessage(Component.translatable("msg.maniaccity.case_empty"), true);
            return InteractionResult.CONSUME;
        }
        if (!player.isShiftKeyDown()) {
            com.maniaccity.phone.ShopService.openCase(sp, pos, state.getValue(KIND));
            return InteractionResult.CONSUME;
        }
        int[] price = new int[1];
        ItemStack stack = exhibit(state, pos, price);
        // smash and grab
        sl.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        ItemHelper.give(sp, stack);
        sl.setBlock(pos, state.setValue(LOOTED, true), 3);
        CityData data = CityData.get(sl.getServer());
        boolean seen = !sl.getEntitiesOfClass(CitizenEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(Tuning.WITNESS_RADIUS),
            c -> c.isAlive() && LosHelper.canSee(c, player.getEyePosition(), Tuning.WITNESS_RADIUS)).isEmpty();
        if (seen) {
            data.addSuspicion(sp.getUUID(), 12.0f);
            Dispatcher.call(sl, DispatchType.POLICE, net.minecraft.world.phys.Vec3.atCenterOf(pos), sp.getUUID());
        }
        sp.displayClientMessage(Component.translatable("msg.maniaccity.case_smash"), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd) {
        if (state.getValue(LOOTED) && rnd.nextInt(6) == 0) level.setBlock(pos, state.setValue(LOOTED, false), 3);
    }
}
