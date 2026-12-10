package com.maniaccity.item;

import com.maniaccity.car.CarDef;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Places one model of the car catalogue. The paint colour travels in the "Color" tag (random if the stack has none). */
public class CarItem extends Item {
    private final CarDef def;

    public CarItem(Properties props, CarDef def) {
        super(props.stacksTo(1));
        this.def = def;
    }

    public CarDef def() { return def; }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        CarEntity car = ModEntities.CAR.get().create(level);
        if (car == null) return InteractionResult.FAIL;
        car.setModel(def);
        car.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, ctx.getHorizontalDirection().toYRot(), 0.0F);
        if (!level.getWorldBorder().isWithinBounds(car.getBoundingBox()) || !level.noCollision(car, car.getBoundingBox())
            || !level.getEntitiesOfClass(CarEntity.class, car.getBoundingBox()).isEmpty()) {
            if (ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.translatable("dealer.maniaccity.space"), true);
            return InteractionResult.FAIL;
        }
        if (ctx.getPlayer() != null) car.setOwner(ctx.getPlayer().getUUID());
        ItemStack stack = ctx.getItemInHand();
        net.minecraft.nbt.CompoundTag tag = stack.getTag();
        car.setColor(tag != null && tag.contains("Color") ? tag.getInt("Color") : level.random.nextInt(def.palette.length));
        if (tag != null) {
            if (tag.hasUUID("Registration")) car.setRegistration(tag.getUUID("Registration"));
            if (tag.contains("Fuel")) car.addFuel(tag.getFloat("Fuel") - car.getFuel());
            if (tag.contains("Condition")) car.setCondition(tag.getFloat("Condition"));
            if (tag.contains("EngineLevel")) car.setEngineLevel(tag.getInt("EngineLevel"));
            if (tag.contains("TireLevel")) car.setTireLevel(tag.getInt("TireLevel"));
            if (tag.contains("Radio")) car.setRadio(tag.getInt("Radio"));
            if (tag.contains("Auto")) car.setAuto(tag.getBoolean("Auto"));
            if (tag.contains("Cistern")) car.addCisternFuel(tag.getFloat("Cistern"));
        }
        car.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.SPAWN_EGG, null, null);
        if (!level.addFreshEntity(car)) return InteractionResult.FAIL;
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("car.maniaccity.class." + def.cls.key).withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("tooltip.maniaccity.car_stats", def.topKmh(), def.seats.length, Math.round(def.tank)).withStyle(ChatFormatting.GRAY));
        if (com.maniaccity.car.Cars.FUEL_TANKER.equals(def.id)) {
            int cargo = stack.getTag() != null ? Math.round(stack.getTag().getFloat("Cistern")) : 0;
            tips.add(Component.translatable("tooltip.maniaccity.tanker_cistern", cargo, Math.round(CarEntity.CISTERN_CAPACITY))
                .withStyle(ChatFormatting.GOLD));
        }
    }
}
