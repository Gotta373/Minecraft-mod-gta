package com.maniaccity.api;

import net.minecraft.resources.ResourceLocation;

/**
 * Kind of evidence.
 *
 * @param baseSmell        smell strength; effective smell is also the dog detection radius in blocks
 * @param halfLifeDays     in-game days for the smell to halve
 * @param visible          can citizens see it with their eyes (when exposed)
 * @param visibleTicks     how long it stays visible after creation (0 = forever)
 * @param suspicionWeight  suspicion added to the culprit when a clue is found
 * @param clueChance       0..1 chance that analysis yields a clue
 */
public record EvidenceType(ResourceLocation id, float baseSmell, float halfLifeDays, boolean visible,
                           int visibleTicks, float suspicionWeight, float clueChance) implements Identified {

    public String translationKey() { return "evidence." + id.getNamespace() + "." + id.getPath(); }
}
