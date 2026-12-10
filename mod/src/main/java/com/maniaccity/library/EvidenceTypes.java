package com.maniaccity.library;

import com.maniaccity.ManiacCity;
import com.maniaccity.api.EvidenceType;
import com.maniaccity.api.SimpleRegistry;
import net.minecraft.resources.ResourceLocation;

/**
 * === EVIDENCE LIBRARY ===
 * reg(id, smell, halfLifeDays, visible, visibleTicks, suspicionWeight, clueChance)
 * Add a lang key "evidence.maniaccity.<id>" if you show the name anywhere.
 */
public final class EvidenceTypes {
    private EvidenceTypes() {}

    public static final SimpleRegistry<EvidenceType> REGISTRY = new SimpleRegistry<>("evidence type");

    private static EvidenceType reg(String path, float smell, float halfLifeDays, boolean visible,
                                    int visibleTicks, float weight, float clue) {
        return REGISTRY.register(new EvidenceType(new ResourceLocation(ManiacCity.MODID, path),
            smell, halfLifeDays, visible, visibleTicks, weight, clue));
    }

    public static final EvidenceType CORPSE    = reg("corpse",    30f, 3.0f, true,  0,    15f, 0.50f);
    public static final EvidenceType BLOOD     = reg("blood",      0f, 1.0f, true,  0,     6f, 0.40f);
    public static final EvidenceType BODY_PART = reg("body_part", 20f, 2.0f, true,  0,    20f, 0.70f);
    public static final EvidenceType ORGAN     = reg("organ",     40f, 1.5f, true,  0,    20f, 0.70f);
    public static final EvidenceType GRAVE     = reg("grave",     14f, 5.0f, true,  0,    12f, 0.35f);
    public static final EvidenceType SMOKE     = reg("smoke",     25f, 0.1f, true,  1200, 10f, 0.40f);
    public static final EvidenceType MISSING   = reg("missing",    0f, 1.0f, false, 0,     5f, 0.60f);

    public static void bootstrap() {}
}
