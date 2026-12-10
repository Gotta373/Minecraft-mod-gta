package com.maniaccity.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.UUID;

/** A dead citizen lying on the ground. Disposal methods act on it by right clicking. */
public class CorpseEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_PROFESSION =
        SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_NAME =
        SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ORGANS =
        SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SKIN =
        SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.INT);

    @Nullable private UUID evidenceId;
    private static final EntityDataAccessor<Integer> DATA_LOOK =
        SynchedEntityData.defineId(CorpseEntity.class, EntityDataSerializers.INT);
    @Nullable private UUID victimId;

    public CorpseEntity(EntityType<? extends CorpseEntity> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_PROFESSION, "maniaccity:civilian");
        entityData.define(DATA_NAME, "");
        entityData.define(DATA_ORGANS, 0);
        entityData.define(DATA_SKIN, -1);
        entityData.define(DATA_LOOK, 0);
    }

    public String getProfessionId() { return entityData.get(DATA_PROFESSION); }
    public void setProfessionId(String id) { entityData.set(DATA_PROFESSION, id); }
    public String getVictimName() { return entityData.get(DATA_NAME); }
    public void setVictimName(String n) { entityData.set(DATA_NAME, n); }
    public int getSkin() { return entityData.get(DATA_SKIN); }
    public int getLook() { return entityData.get(DATA_LOOK); }
    public void setLook(int look) { entityData.set(DATA_LOOK, look); }
    public void setSkin(int skin) { entityData.set(DATA_SKIN, skin); }
    public int getOrgansTaken() { return entityData.get(DATA_ORGANS); }
    public void setOrgansTaken(int n) { entityData.set(DATA_ORGANS, n); }

    @Nullable public UUID getEvidenceId() { return evidenceId; }
    public void setEvidenceId(@Nullable UUID id) { this.evidenceId = id; }
    @Nullable public UUID getVictimId() { return victimId; }
    public void setVictimId(@Nullable UUID id) { this.victimId = id; }

    @Override
    public boolean isPickable() { return true; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public void tick() {
        super.tick();
        if (isPassenger()) return;
        if ((tickCount + getId()) % 40 == 0 && level() instanceof net.minecraft.server.level.ServerLevel sl
            && StreetCleanup.outOfSight(sl, this)) { collect(); return; }
        // Visible bodies need a crew even when there is no loaded NPC witness.
        // Dispatcher merges repeated requests; carried/buried bodies do not reveal themselves.
        if ((tickCount == 1 || (tickCount + getId()) % 100 == 0)
            && level() instanceof net.minecraft.server.level.ServerLevel sl && sl.noCollision(this)
            && sl.players().stream().anyMatch(p -> p.distanceToSqr(this) <= StreetCleanup.DISTANCE * StreetCleanup.DISTANCE
                && p.hasLineOfSight(this))) {
            com.maniaccity.dispatch.Dispatcher.call(sl, com.maniaccity.dispatch.DispatchType.MEDIC, position(), null);
        }
        if (onGround() && getDeltaMovement().horizontalDistanceSqr() < 1.0e-6 && (tickCount + getId()) % 10 != 0) return;
        if (!isNoGravity()) {
            setDeltaMovement(getDeltaMovement().add(0.0D, -0.04D, 0.0D));
        }
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.5D));
    }

    public void collect() {
        if (level() instanceof net.minecraft.server.level.ServerLevel sl && evidenceId != null)
            com.maniaccity.data.CityData.get(sl.getServer()).destroy(evidenceId);
        discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_PROFESSION, tag.getString("Profession"));
        entityData.set(DATA_NAME, tag.getString("VictimName"));
        entityData.set(DATA_ORGANS, tag.getInt("Organs"));
        if (tag.contains("Skin")) entityData.set(DATA_SKIN, tag.getInt("Skin"));
        setLook(tag.getInt("Look"));
        evidenceId = tag.hasUUID("Evidence") ? tag.getUUID("Evidence") : null;
        victimId = tag.hasUUID("Victim") ? tag.getUUID("Victim") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Profession", entityData.get(DATA_PROFESSION));
        tag.putString("VictimName", entityData.get(DATA_NAME));
        tag.putInt("Organs", entityData.get(DATA_ORGANS));
        tag.putInt("Skin", entityData.get(DATA_SKIN));
        tag.putInt("Look", getLook());
        if (evidenceId != null) tag.putUUID("Evidence", evidenceId);
        if (victimId != null) tag.putUUID("Victim", victimId);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
