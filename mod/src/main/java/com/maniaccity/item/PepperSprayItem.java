package com.maniaccity.item;

import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** Short-range cone: victims go blind and slow for a few seconds. Works on citizens, police and players. */
public class PepperSprayItem extends Item {
    public static final int RANGE = 5;

    public PepperSprayItem(Properties props) {
        super(props.stacksTo(1).durability(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        ServerLevel sl = (ServerLevel) level;
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (int i = 1; i <= RANGE; i++) {
            sl.sendParticles(ParticleTypes.CLOUD, eye.x + look.x * i, eye.y + look.y * i - 0.2D, eye.z + look.z * i,
                3, 0.15D * i, 0.1D * i, 0.15D * i, 0.01D);
        }
        sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 1.6F);
        boolean hitCitizen = false;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), x -> x != player && x.isAlive())) {
            Vec3 to = e.getEyePosition().subtract(eye);
            double d = to.length();
            if (d > RANGE || d < 0.1D || to.normalize().dot(look) < 0.75D) continue;
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 160, 0));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 1));
            e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
            if (e instanceof CitizenEntity) hitCitizen = true;
        }
        if (hitCitizen) CityData.get(sl.getServer()).addSuspicion(player.getUUID(), 4.0f);
        player.getCooldowns().addCooldown(this, 40);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.maniaccity.pepper").withStyle(ChatFormatting.GRAY));
    }
}
