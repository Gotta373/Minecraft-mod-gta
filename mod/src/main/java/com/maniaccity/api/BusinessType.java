package com.maniaccity.api;

import com.maniaccity.ManiacCity;
import net.minecraft.resources.ResourceLocation;

/**
 * A business a player can run from a Business Terminal.
 *
 * @param smellMask  0..1, how much it hides evidence smell within 24 blocks
 * @param trustPerDay trust every nearby citizen gains daily (legal businesses only)
 * @param buysOrgans the terminal buys organs from the owner (black market)
 */
public record BusinessType(ResourceLocation id, boolean legal, int setupCost, int incomeEmeralds,
                           int incomeIntervalTicks, float smellMask, float trustPerDay,
                           boolean buysOrgans) implements Identified {

    public String translationKey() { return "business." + id.getNamespace() + "." + id.getPath(); }

    public static Builder builder(String path) {
        return new Builder(new ResourceLocation(ManiacCity.MODID, path));
    }

    public static final class Builder {
        private final ResourceLocation id;
        private boolean legal = true;
        private int cost = 16;
        private int income = 1;
        private int interval = 2400;
        private float mask = 0f;
        private float trust = 0f;
        private boolean organs = false;

        private Builder(ResourceLocation id) { this.id = id; }

        public Builder illegal() { this.legal = false; return this; }
        public Builder cost(int emeralds) { this.cost = emeralds; return this; }
        public Builder income(int emeralds, int intervalTicks) { this.income = emeralds; this.interval = intervalTicks; return this; }
        public Builder mask(float v) { this.mask = v; return this; }
        public Builder trust(float v) { this.trust = v; return this; }
        public Builder buysOrgans() { this.organs = true; return this; }

        public BusinessType build() {
            return new BusinessType(id, legal, cost, income, interval, mask, trust, organs);
        }
    }
}
