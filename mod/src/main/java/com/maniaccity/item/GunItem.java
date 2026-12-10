package com.maniaccity.item;

import com.maniaccity.data.CityData;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Firearm with magazines, R-key reloading, multi-pellet shotgun support, Kevlar vest protection, and hit-zone damage:
 * - Left Click: Fire. Right Click (hold): ADS zoom. Press R: Reload magazine from 9x18 ammo in inventory.
 * - Headshot: always lethal to ordinary citizens (vitalDamage).
 * - Chest/Lungs: lethal unless wearing Kevlar Vest (which absorbs 65% of chest damage!).
 * - Limbs: 2-3 shots.
 */
public class GunItem extends Item {
    private final int cooldownTicks;
    private final int magSize;
    private final int pellets;
    private final double spread;
    private final double range;
    private final float vitalDamage;
    private final float limbDamage;
    private final float pitch;

    public GunItem(int cooldownTicks, int magSize, int pellets, double spread, double range,
                   float vitalDamage, float limbDamage, float pitch, Properties props) {
        super(props.stacksTo(1));
        this.cooldownTicks = cooldownTicks;
        this.magSize = magSize;
        this.pellets = pellets;
        this.spread = spread;
        this.range = range;
        this.vitalDamage = vitalDamage;
        this.limbDamage = limbDamage;
        this.pitch = pitch;
    }

    public int magSize() { return magSize; }

    public int getAmmo(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains("Ammo")) return magSize;
        return Math.max(0, Math.min(magSize, tag.getInt("Ammo")));
    }

    public void setAmmo(ItemStack stack, int count) {
        stack.getOrCreateTag().putInt("Ammo", Math.max(0, Math.min(magSize, count)));
    }

    public static int countReserve(Player player) {
        Item ammo = ModItems.PISTOL_AMMO.get();
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammo)) total += s.getCount();
        }
        return total;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    /** Reloads the held gun from 9x18 ammo in inventory when the player presses R. */
    public static void tryReload(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem gun)) return;
        int cur = gun.getAmmo(stack);
        if (cur >= gun.magSize) return;
        ServerLevel sl = player.serverLevel();
        if (player.getAbilities().instabuild) {
            gun.setAmmo(stack, gun.magSize);
            player.getCooldowns().addCooldown(gun, 18);
            sl.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.8F, 1.7F);
            return;
        }
        int need = gun.magSize - cur;
        int taken = takeAmmo(player, need);
        if (taken <= 0) {
            sl.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 1.5F);
            player.displayClientMessage(Component.translatable("msg.maniaccity.no_ammo"), true);
            return;
        }
        gun.setAmmo(stack, cur + taken);
        player.getCooldowns().addCooldown(gun, 22);
        sl.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.8F, 1.7F);
        player.displayClientMessage(Component.translatable("msg.maniaccity.reloaded", cur + taken, gun.magSize), true);
    }

    /** Fires the held gun on Left Click. */
    public static void tryFire(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem gun)) return;
        if (player.getCooldowns().isOnCooldown(gun)) return;
        ServerLevel sl = player.serverLevel();
        int cur = gun.getAmmo(stack);
        if (cur <= 0) {
            sl.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 1.6F);
            player.displayClientMessage(Component.translatable("msg.maniaccity.empty_mag"), true);
            return;
        }
        if (!player.getAbilities().instabuild) gun.setAmmo(stack, cur - 1);
        player.getCooldowns().addCooldown(gun, gun.cooldownTicks);

        double sp = player.isUsingItem() ? gun.spread * 0.45D : gun.spread;
        Vec3 eye = player.getEyePosition();
        Vec3 baseDir = player.getLookAngle();
        sl.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, gun.pellets > 1 ? 1.1F : 0.75F, gun.pitch);
        sl.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.4F, gun.pitch + 0.35F);
        Vec3 muzzle = eye.add(baseDir.scale(0.8D));
        sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, gun.pellets > 1 ? 7 : 3, 0.05, 0.05, 0.05, 0.02);
        sl.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, gun.pellets > 1 ? 10 : 5, 0.09, 0.09, 0.09, 0.02);

        for (int i = 0; i < gun.pellets; i++) {
            Vec3 dir = baseDir;
            if (sp > 0.0D) {
                dir = dir.add(
                    (player.getRandom().nextDouble() - 0.5D) * sp,
                    (player.getRandom().nextDouble() - 0.5D) * sp,
                    (player.getRandom().nextDouble() - 0.5D) * sp
                ).normalize();
            }
            firePellet(sl, player, eye, dir, gun.range, gun.vitalDamage, gun.limbDamage);
        }
        CityData cd = CityData.get(sl.getServer());
        int cidx = cd.nearestCity(com.maniaccity.util.Levels.dimOf(sl), player.position(), 380.0D);
        if (cidx >= 0 && !com.maniaccity.world.CityProfile.of(cd.cities.get(cidx)).lawless()) {
            com.maniaccity.mechanic.WitnessMechanic.reportIfSeen(sl, player, 4.0F);
        }
    }

    private static int takeAmmo(Player player, int max) {
        Item ammo = ModItems.PISTOL_AMMO.get();
        int got = 0;
        for (int i = 0; i < player.getInventory().getContainerSize() && got < max; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammo) && !s.isEmpty()) {
                int take = Math.min(max - got, s.getCount());
                s.shrink(take);
                got += take;
            }
        }
        return got;
    }

    /** Fires a gunshot from an NPC (police, SWAT, or bandit) toward target. */
    public static void fireNpc(ServerLevel sl, LivingEntity shooter, LivingEntity target, float vitalDmg, float limbDmg, double spread) {
        Vec3 start = shooter.getEyePosition();
        Vec3 aim = target.getEyePosition().subtract(0.0D, 0.35D, 0.0D).subtract(start).normalize();
        if (spread > 0.0D) {
            aim = aim.add(
                (shooter.getRandom().nextDouble() - 0.5D) * spread,
                (shooter.getRandom().nextDouble() - 0.5D) * spread * 0.6D,
                (shooter.getRandom().nextDouble() - 0.5D) * spread
            ).normalize();
        }
        sl.playSound(null, shooter.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7F, 1.35F);
        sl.playSound(null, shooter.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.7F);
        Vec3 muzzle = start.add(aim.scale(0.8D));
        sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.04, 0.04, 0.04, 0.02);
        sl.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 4, 0.07, 0.07, 0.07, 0.02);
        firePellet(sl, shooter, start, aim, 36.0D, vitalDmg, limbDmg);
    }

    private static void firePellet(ServerLevel sl, LivingEntity shooter, Vec3 start, Vec3 dir, double range,
                                   float vitalDmg, float limbDmg) {
        Vec3 end = start.add(dir.scale(range));
        BlockHitResult blockHit = sl.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        Vec3 hitEnd = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation();

        AABB search = shooter.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0D);
        EntityHitResult entHit = ProjectileUtil.getEntityHitResult(sl, shooter, start, hitEnd, search,
            e -> (e instanceof LivingEntity || e instanceof com.maniaccity.transit.BusEntity)
                && e.isAlive() && !e.isSpectator() && e != shooter && !e.isPassengerOfSameVehicle(shooter));

        Vec3 finalEnd = entHit != null ? entHit.getLocation() : hitEnd;
        boolean breaksGlass = shooter.getMainHandItem().is(ModItems.SAWED_OFF.get());
        double dist = start.distanceTo(finalEnd);
        for (double d = 1.8D; d < Math.min(dist, 32.0D); d += 2.6D) {
            Vec3 p = start.add(dir.scale(d));
            sl.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }

        if (entHit != null && entHit.getEntity() instanceof com.maniaccity.transit.BusEntity bus) {
            bus.hurt(shooter instanceof Player pl ? sl.damageSources().playerAttack(pl) : sl.damageSources().mobAttack(shooter), 14F);
            return;
        }
        if (entHit != null && entHit.getEntity() instanceof com.maniaccity.entity.CarEntity car) {
            double hitY = entHit.getLocation().y;
            // Cabin / window shot with a driver or passenger inside -> shatters glass & shoots the occupant!
            if (breaksGlass && hitY >= car.getY() + 0.72D && !car.getPassengers().isEmpty()) {
                LivingEntity occupant = null;
                for (net.minecraft.world.entity.Entity pas : car.getPassengers()) {
                    if (pas instanceof LivingEntity le && le.isAlive() && le != shooter) { occupant = le; break; }
                }
                if (occupant != null) {
                    sl.playSound(null, car.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 1.2F);
                    boolean wasMoving = car.isDriving() || car.getForwardSpeed() > 0.08D;
                    var src = shooter instanceof Player pl ? sl.damageSources().playerAttack(pl) : sl.damageSources().mobAttack(shooter);
                    occupant.invulnerableTime = 0;
                    occupant.hurt(src, vitalDmg);
                    sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, entHit.getLocation().x, hitY, entHit.getLocation().z, 8, 0.2, 0.2, 0.2, 0.05);
                    if (shooter instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.translatable("msg.maniaccity.hit_driver"), true);
                    }
                    if (!occupant.isAlive() && wasMoving) {
                        car.loseControl(shooter.getRandom().nextBoolean() ? 1.0F : -1.0F);
                    }
                    car.bulletDamage(sl, 6.0F, shooter);
                    return;
                }
            }
            // Body / engine shot -> damages, sets on fire & detonates the car!
            car.bulletDamage(sl, 14.0F, shooter);
            return;
        }
        if (entHit != null && entHit.getEntity() instanceof LivingEntity target) {
            double hitY = entHit.getLocation().y;
            double relH = (hitY - target.getY()) / Math.max(0.5D, target.getBbHeight());
            boolean head = relH >= 0.72D;
            boolean chest = !head && relH >= 0.45D;
            boolean kevlar = chest && target.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.KEVLAR_VEST.get());
            float dmg = head ? vitalDmg : chest ? (kevlar ? vitalDmg * 0.35F : vitalDmg) : limbDmg;
            var src = shooter instanceof Player pl ? sl.damageSources().playerAttack(pl) : sl.damageSources().mobAttack(shooter);
            target.invulnerableTime = 0;
            target.hurt(src, dmg);
            sl.sendParticles(kevlar ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR,
                entHit.getLocation().x, hitY, entHit.getLocation().z, (head || chest) ? 7 : 3, 0.15, 0.15, 0.15, 0.05);
            if (shooter instanceof ServerPlayer sp) {
                if (head) sp.displayClientMessage(Component.translatable("msg.maniaccity.hit_head"), true);
                else if (kevlar) sp.displayClientMessage(Component.translatable("msg.maniaccity.hit_kevlar"), true);
                else if (chest) sp.displayClientMessage(Component.translatable("msg.maniaccity.hit_chest"), true);
            }
        } else if (blockHit.getType() == HitResult.Type.BLOCK) {
            var pos = blockHit.getBlockPos();
            var state = sl.getBlockState(pos);
            if (breaksGlass && (state.is(net.minecraftforge.common.Tags.Blocks.GLASS)
                || state.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES) || state.is(net.minecraft.world.level.block.Blocks.TINTED_GLASS))
                && (shooter instanceof Player p ? p.mayBuild() && sl.mayInteract(p,pos)
                    : net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(sl,shooter))) {
                sl.destroyBlock(pos,false,shooter);
            }
            Vec3 loc = blockHit.getLocation();
            sl.sendParticles(ParticleTypes.SMOKE, loc.x, loc.y, loc.z, 3, 0.04, 0.04, 0.04, 0.01);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(Component.translatable("tooltip.maniaccity.gun_mag", getAmmo(stack), magSize).withStyle(ChatFormatting.YELLOW));
        tips.add(Component.translatable("tooltip.maniaccity.gun_ammo").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.maniaccity.gun_zones").withStyle(ChatFormatting.DARK_RED));
    }
}
