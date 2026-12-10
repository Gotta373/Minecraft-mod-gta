package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.data.PlayerData;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Economy;
import com.maniaccity.util.OilMarket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

import java.util.Comparator;

/** Petrol pump. Right click fills the car you sit in (or the nearest one within 6 blocks) and charges money. */
public class FuelPumpBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 16.0D, 13.0D);

    public FuelPumpBlock() {
        super(BlockBehaviour.Properties.of().strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p)) return InteractionResult.CONSUME;
        PlayerData pd = PlayerData.get(p.server);
        ItemStack held = p.getMainHandItem();
        if (held.getItem() instanceof com.maniaccity.item.FlameCanItem can) {
            can.fill(p, held, pos);
            return InteractionResult.CONSUME;
        }
        if (held.getItem() instanceof com.maniaccity.item.FuelCanItem) {
            com.maniaccity.item.FuelCanItem.fill(p,held,pos);
            return InteractionResult.CONSUME;
        }
        if (held.is(ModItems.OIL_BARREL.get())) { // sell crude to the station
            int n = 1; // Includes stacks left over from older saves.
            long sum = (long) n * OilMarket.barrelPrice(pd);
            held.shrink(n);
            OilMarket.stockIn(pd, n);
            if (p.isShiftKeyDown()) { // off the books: more cash, but it is dirty
                long dirty = Math.round(sum * 1.3D);
                Economy.addDirty(p, dirty);
                p.displayClientMessage(Component.translatable("msg.maniaccity.oil_smuggled", n, dirty), true);
            } else {
                Economy.addIncome(p, sum);
                p.displayClientMessage(Component.translatable("msg.maniaccity.oil_sold", n, sum), true);
            }
            return InteractionResult.CONSUME;
        }
        if (com.maniaccity.phone.CityJobs.onFuelPump(p, pos)) {
            return InteractionResult.CONSUME;
        }
        CarEntity car = p.getVehicle() instanceof CarEntity c ? c
            : level.getEntitiesOfClass(CarEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(8.0D)).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))).orElse(null);
        if (car != null && car.isTanker() && p.getUUID().equals(car.getOwner())
            && car.getCisternFuel() >= Tuning.LITERS_PER_BARREL) {
            if (car.isEngineOn()) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.pump_engine_on"), true);
                return InteractionResult.CONSUME;
            }
            if (car.isShiftLoan() || car.isShiftCargo()) {
                p.displayClientMessage(Component.translatable("cityjob.maniaccity.wrong_station"), true);
                return InteractionResult.CONSUME;
            }
            int barrels = (int) (car.getCisternFuel() / Tuning.LITERS_PER_BARREL);
            float drained = -car.addCisternFuel(-barrels * Tuning.LITERS_PER_BARREL);
            long sum = Math.round((double) barrels * OilMarket.barrelPrice(pd) * 1.25D);
            OilMarket.stockIn(pd, barrels);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.1F, 0.6F);
            if (p.isShiftKeyDown()) {
                long dirty = Math.round(sum * 1.25D);
                Economy.addDirty(p, dirty);
                p.displayClientMessage(Component.translatable("msg.maniaccity.cistern_smuggled", Math.round(drained), dirty), true);
            } else {
                Economy.addIncome(p, sum);
                p.displayClientMessage(Component.translatable("msg.maniaccity.cistern_sold", Math.round(drained), sum), true);
            }
            return InteractionResult.CONSUME;
        }
        int price = OilMarket.pricePerLiter(pd);
        if (car == null) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_no_car", price), true);
            return InteractionResult.CONSUME;
        }
        if (car.isEngineOn()) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_engine_on"), true);
            return InteractionResult.CONSUME;
        }
        int missing = (int) Math.floor(car.getTank() - car.getFuel());
        int afford = (int) Math.min(Integer.MAX_VALUE, Economy.balance(p) / price);
        int liters = Math.min(missing, afford);
        if (missing <= 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_full"), true);
        } else if (liters <= 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_no_money", price), true);
        } else if (Economy.take(p, (long) liters * price)) {
            car.addFuel(liters);
            OilMarket.stockOut(pd, liters);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 0.7F);
            p.displayClientMessage(Component.translatable("msg.maniaccity.pump_filled", liters, liters * price), true);
        }
        return InteractionResult.CONSUME;
    }
}
