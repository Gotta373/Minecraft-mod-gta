package com.maniaccity.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;
import com.maniaccity.transit.BusEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Server-controlled Minecraft flame and block ignition. */
public final class FlameProjectorItem extends Item {
    private static final int MAX = 120, PULSES_PER_UNIT = 10;
    public FlameProjectorItem(Properties properties) { super(properties.stacksTo(1)); }
    private static int charge(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getInt("Charge"), 0, MAX) : 0;
    }
    public boolean hasCharge(ItemStack stack) { return charge(stack) > 0; }
    public void reload(ServerPlayer player) {
        ItemStack weapon = player.getMainHandItem();
        if (weapon.getItem() != this || player.isUsingItem() || player.getCooldowns().isOnCooldown(this)) return;
        int current = charge(weapon);
        if (MAX - current < PULSES_PER_UNIT) return;
        ItemStack source = player.getOffhandItem();
        if (!(source.getItem() instanceof FlameCanItem off && off.fuel(source) > 0)) {
            source = ItemStack.EMPTY;
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                ItemStack candidate = player.getInventory().items.get(i);
                if (candidate.getItem() instanceof FlameCanItem can && can.fuel(candidate) > 0) {
                    source = candidate;
                    break;
                }
            }
        }
        if (!(source.getItem() instanceof FlameCanItem can)) {
            player.displayClientMessage(Component.translatable("flame.maniaccity.no_can"), true);
            return;
        }
        int amount = Math.min(can.fuel(source), (MAX - current) / PULSES_PER_UNIT);
        can.setFuel(source, can.fuel(source) - amount);
        int loaded = current + amount * PULSES_PER_UNIT;
        weapon.getOrCreateTag().putInt("Charge", loaded);
        player.getCooldowns().addCooldown(this, 16);
        player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, .6F, 1.3F);
        player.displayClientMessage(Component.translatable("flame.maniaccity.charge", loaded, MAX), true);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || charge(stack) <= 0) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }
    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player) || remaining % 4 != 0) return;
        int current = charge(stack);
        if (current <= 0) { user.stopUsingItem(); return; }
        stack.getOrCreateTag().putInt("Charge", current - 1);
        Vec3 start = user.getEyePosition(), dir = user.getLookAngle();
        var surface = server.clip(new ClipContext(start, start.add(dir.scale(5)), ClipContext.Block.OUTLINE,
            ClipContext.Fluid.ANY, user));
        Vec3 end = surface.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(server, user, start, end,
            new AABB(start, end).inflate(.5), e -> (e instanceof LivingEntity || e instanceof BusEntity)
                && e.isAlive() && e.isPickable() && !e.isSpectator()
                && e != user && !e.isPassengerOfSameVehicle(user));
        if (hit != null && hit.getEntity() instanceof BusEntity bus) {
            bus.hurt(server.damageSources().playerAttack(player), 7F);
        } else if (hit != null && hit.getEntity() instanceof LivingEntity target && !target.fireImmune()
            && (!(target instanceof Player other) || player.canHarmPlayer(other))) {
            if (target.hurt(server.damageSources().playerAttack(player), 5F)) target.setSecondsOnFire(5);
        } else if (hit == null && surface.getType() == HitResult.Type.BLOCK && remaining % 12 == 0
            && server.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
            var block = surface.getBlockPos();
            var face = surface.getDirection();
            var fireAt = block.relative(face);
            if (!server.getFluidState(block).is(FluidTags.WATER) && server.isEmptyBlock(fireAt)
                && server.getBlockState(block).isFlammable(server,block,face)
                && server.mayInteract(player,block) && server.mayInteract(player,fireAt)
                && player.mayUseItemAt(fireAt,face,stack)) {
                var fire = BaseFireBlock.getState(server,fireAt);
                if (fire.canSurvive(server,fireAt)) server.setBlock(fireAt,fire,Block.UPDATE_ALL);
            }
        }
        double reach = start.distanceTo(hit == null ? end : hit.getLocation());
        for (double i = .6; i < reach; i += .65) {
            Vec3 p = start.add(dir.scale(i));
            server.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 3, .14, .14, .14, .01);
        }
        if (remaining % 20 == 0) {
            server.playSound(null, user.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .55F, .9F);
            com.maniaccity.mechanic.WitnessMechanic.reportIfSeen(server, player, 4F);
        }
        if (current == 1) user.stopUsingItem();
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable("flame.maniaccity.charge", charge(stack), MAX));
        text.add(Component.translatable("flame.maniaccity.controls"));
    }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F * charge(stack) / MAX); }
    @Override public int getBarColor(ItemStack stack) { return 0xe58638; }
}
