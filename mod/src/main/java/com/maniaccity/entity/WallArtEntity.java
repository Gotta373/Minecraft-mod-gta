package com.maniaccity.entity;

import com.maniaccity.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/**
 * Lightweight flat transparent wall decal (like a frameless painting with alpha transparency):
 * - Variants 0..5: detailed street graffiti murals in poor/ghetto/industrial districts.
 * - Variants 6..11: glowing neon skyscraper & downtown advertisements mounted on facades.
 */
public class WallArtEntity extends Entity {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(WallArtEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ART_W = SynchedEntityData.defineId(WallArtEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ART_H = SynchedEntityData.defineId(WallArtEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> FACING = SynchedEntityData.defineId(WallArtEntity.class, EntityDataSerializers.INT);

    public WallArtEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static WallArtEntity create(Level level, double x, double y, double z, int variant, float w, float h, int facing) {
        WallArtEntity e = new WallArtEntity(ModEntities.WALL_ART.get(), level);
        e.setPos(x, y, z);
        e.setVariant(variant);
        e.setSize(w, h);
        e.setFacing(facing);
        return e;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(VARIANT, 0);
        entityData.define(ART_W, 4.0F);
        entityData.define(ART_H, 2.0F);
        entityData.define(FACING, 0);
    }

    public int getVariant() { return entityData.get(VARIANT); }
    /** 0-5 graffiti, 6-11 neon ads, 12-28 shopping mall neon signs (see MallSigns). */
    public static final int VARIANTS = 29;

    public void setVariant(int v) { entityData.set(VARIANT, Math.floorMod(v, VARIANTS)); }
    public float getArtW() { return entityData.get(ART_W); }
    public float getArtH() { return entityData.get(ART_H); }
    public void setSize(float w, float h) { entityData.set(ART_W, w); entityData.set(ART_H, h); }
    /** 0 = facing North (-Z), 1 = facing South (+Z), 2 = facing West (-X), 3 = facing East (+X). */
    public int getFacing() { return entityData.get(FACING); }
    public void setFacing(int f) { entityData.set(FACING, Math.floorMod(f, 4)); }
    public boolean isNeonAd() { return getVariant() >= 6; }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(12.0D);
    }

    @Override
    public void tick() {
        // Static wall decal — zero per-tick AI overhead
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distSqr) {
        return distSqr < 260.0D * 260.0D;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setVariant(tag.getInt("Var"));
        setSize(tag.contains("W") ? tag.getFloat("W") : 4.0F, tag.contains("H") ? tag.getFloat("H") : 2.0F);
        setFacing(tag.getInt("Face"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Var", getVariant());
        tag.putFloat("W", getArtW());
        tag.putFloat("H", getArtH());
        tag.putInt("Face", getFacing());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
