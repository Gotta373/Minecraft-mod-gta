package com.maniaccity.entity;

import com.maniaccity.entity.goal.SniffGoal;
import com.maniaccity.entity.goal.StayNearHomeGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** A tracker dog that follows smells of evidence while a case is open. Rendered as a collared wolf. */
public class PoliceDogEntity extends Wolf {
    @Nullable private BlockPos home;

    public PoliceDogEntity(EntityType<? extends Wolf> type, Level level) {
        super(type, level);
        setTame(true);
        setCollarColor(DyeColor.BLUE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes();
    }

    @Override
    protected void registerGoals() {
        // Intentionally not calling super: no owner/target AI of vanilla wolves.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new SniffGoal(this));
        goalSelector.addGoal(6, new StayNearHomeGoal(this, this::getHome, 1.0D, 24));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    @Nullable
    public BlockPos getHome() { return home; }

    public void setHome(@Nullable BlockPos pos) { this.home = pos; }

    @Override
    public boolean removeWhenFarAway(double dist) { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.put("PoliceHome", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PoliceHome")) home = NbtUtils.readBlockPos(tag.getCompound("PoliceHome"));
    }
}
