package com.maniaccity.entity;

import com.maniaccity.registry.ModEntities;
import com.maniaccity.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Physics hand grenade: bounces realistically off floors and walls with metallic clinks and a smoking fuse,
 * then detonates after 2.25s with massive blast damage. Only windows within 5 blocks are shattered.
 */
public class GrenadeEntity extends ThrowableItemProjectile {
    private int fuse = 45;

    public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
        super(type, level);
    }

    public GrenadeEntity(Level level, LivingEntity owner) {
        super(ModEntities.GRENADE.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.GRENADE.get();
    }

    @Override
    protected float getGravity() {
        return 0.045F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15D, getZ(), 0.0D, 0.03D, 0.0D);
            if (fuse % 4 == 0) level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15D, getZ(), 0.0D, 0.01D, 0.0D);
        } else {
            if (--fuse <= 0) detonate();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        Vec3 v = getDeltaMovement();
        Direction dir = hit.getDirection();
        double bx = dir.getAxis() == Direction.Axis.X ? -v.x * 0.45D : v.x * 0.65D;
        double by = dir.getAxis() == Direction.Axis.Y ? -v.y * 0.40D : v.y * 0.65D;
        double bz = dir.getAxis() == Direction.Axis.Z ? -v.z * 0.45D : v.z * 0.65D;
        if (Math.abs(by) < 0.06D && dir == Direction.UP) {
            by = 0.0D;
            bx *= 0.72D;
            bz *= 0.72D;
        }
        setDeltaMovement(bx, by, bz);
        if (!level().isClientSide && v.lengthSqr() > 0.03D) {
            level().playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.35F, 2.0F);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * 0.28D, Math.min(0, v.y) - 0.04D, v.z * 0.28D);
    }

    private void detonate() {
        if (!(level() instanceof ServerLevel sl)) { discard(); return; }
        double x = getX(), y = getY() + 0.25D, z = getZ();
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 2, 0.4, 0.3, 0.4, 0.0);
        sl.sendParticles(ParticleTypes.FLAME, x, y, z, 36, 1.2, 0.8, 1.2, 0.18);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.4D, z, 28, 1.4, 0.9, 1.4, 0.06);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 0.6D, z, 14, 0.9, 0.7, 0.9, 0.03);
        // Zero block destruction, full blast sound & shockwave
        sl.explode(this, x, y, z, 2.8F, Level.ExplosionInteraction.NONE);

        breakWindows(sl, x, y, z, 5.0D);

        double radius = 6.8D;
        AABB box = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (e instanceof CarEntity car) {
                car.bulletDamage(sl, 75.0F, getOwner());
                continue;
            }
            double dist = Math.sqrt(e.distanceToSqr(x, y, z));
            if (dist > radius) continue;
            float dmg = (float) Math.max(6.0D, 28.0D * (1.0D - dist / (radius + 0.8D)));
            e.invulnerableTime = 0;
            e.hurt(sl.damageSources().explosion(this, getOwner()), dmg);
            Vec3 push = e.position().subtract(x, y, z).normalize().scale(0.85D * (1.0D - dist / radius));
            e.push(push.x, 0.45D, push.z);
        }
        discard();
    }

    /** The blast wave shatters glass (blocks and panes) nearby; walls, doors and iron bars stay intact. */
    private void breakWindows(ServerLevel sl, double x, double y, double z, double r) {
        BlockPos.betweenClosed(BlockPos.containing(x - r, y - r, z - r), BlockPos.containing(x + r, y + r, z + r)).forEach(pos -> {
            double d = Math.sqrt(pos.distToCenterSqr(x, y, z));
            if (d > r) return;
            BlockState s = sl.getBlockState(pos);
            boolean glass = s.is(BlockTags.IMPERMEABLE) || s.getBlock() instanceof IronBarsBlock && !s.is(Blocks.IRON_BARS);
            // certain close in, a fading chance towards the edge
            if (glass && (d < r * 0.6D || sl.random.nextDouble() < (r - d) / (r * 0.4D))) sl.destroyBlock(pos, false, this);
        });
    }
}
