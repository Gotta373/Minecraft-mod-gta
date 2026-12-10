package com.maniaccity.api;

import com.maniaccity.ManiacCity;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.entity.CitizenEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** A citizen job: stats, uniform, AI goals and which villager jobs convert into it. */
public final class Profession implements Identified {
    @FunctionalInterface
    public interface GoalFactory {
        Goal create(CitizenEntity citizen);
    }

    public record GoalEntry(int priority, GoalFactory factory) {}

    private final ResourceLocation id;
    private final double maxHealth;
    private final double attackDamage;
    private final boolean law;
    private final boolean famous;
    private final boolean scheduled;
    @javax.annotation.Nullable private final DispatchType responds;
    private final float investigationSkill;
    private final List<GoalEntry> goals;
    private final Map<EquipmentSlot, Supplier<ItemStack>> gear;
    private final List<String> villagerSources;

    private Profession(Builder b) {
        this.id = b.id;
        this.maxHealth = b.maxHealth;
        this.attackDamage = b.attackDamage;
        this.law = b.law;
        this.famous = b.famous;
        this.scheduled = b.scheduled;
        this.responds = b.responds;
        this.investigationSkill = b.skill;
        this.goals = Collections.unmodifiableList(new ArrayList<>(b.goals));
        this.gear = Collections.unmodifiableMap(new EnumMap<>(b.gear));
        this.villagerSources = Collections.unmodifiableList(new ArrayList<>(b.villagerSources));
    }

    @Override public ResourceLocation id() { return id; }
    public String translationKey() { return "profession." + id.getNamespace() + "." + id.getPath(); }
    public double maxHealth() { return maxHealth; }
    public double attackDamage() { return attackDamage; }
    /** Police-like: arrests wanted players, can be searched for by the arrest logic. */
    public boolean isLaw() { return law; }
    public boolean isFamous() { return famous; }
    public boolean isScheduled() { return scheduled; }
    /** Multiplier on the chance that analysing evidence yields a clue. */
    public float investigationSkill() { return investigationSkill; }
    /** Which emergency calls this profession answers (null = none). */
    @javax.annotation.Nullable public DispatchType responds() { return responds; }
    public List<GoalEntry> goals() { return goals; }
    public Map<EquipmentSlot, Supplier<ItemStack>> gear() { return gear; }
    /** Vanilla villager profession paths (e.g. "armorer") that convert into this profession. */
    public List<String> villagerSources() { return villagerSources; }

    public static Builder builder(String path) {
        return new Builder(new ResourceLocation(ManiacCity.MODID, path));
    }

    public static final class Builder {
        private final ResourceLocation id;
        private double maxHealth = 20.0;
        private double attackDamage = 2.0;
        private boolean law = false;
        private boolean famous = false;
        private boolean scheduled = false;
        @javax.annotation.Nullable private DispatchType responds;
        private float skill = 1.0f;
        private final List<GoalEntry> goals = new ArrayList<>();
        private final Map<EquipmentSlot, Supplier<ItemStack>> gear = new EnumMap<>(EquipmentSlot.class);
        private final List<String> villagerSources = new ArrayList<>();

        private Builder(ResourceLocation id) { this.id = id; }

        public Builder health(double v) { this.maxHealth = v; return this; }
        public Builder attack(double v) { this.attackDamage = v; return this; }
        public Builder law() { this.law = true; return this; }
        /** Celebrity: sparkles, starred name, and killing them is a media event. */
        /** Follows the daily schedule: home at night, work (or park) by day. */
        public Builder scheduled() { this.scheduled = true; return this; }
        public Builder famous() { this.famous = true; return this; }
        public Builder skill(float v) { this.skill = v; return this; }
        public Builder responds(DispatchType t) { this.responds = t; return this; }
        public Builder goal(int priority, GoalFactory factory) { goals.add(new GoalEntry(priority, factory)); return this; }
        public Builder gear(EquipmentSlot slot, Supplier<ItemStack> stack) { gear.put(slot, stack); return this; }
        public Builder fromVillager(String... paths) { villagerSources.addAll(Arrays.asList(paths)); return this; }

        public Profession build() { return new Profession(this); }
    }
}
