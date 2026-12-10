package com.maniaccity.library;

import com.maniaccity.ManiacCity;
import com.maniaccity.api.Identified;
import com.maniaccity.api.SimpleRegistry;
import net.minecraft.resources.ResourceLocation;

/**
 * === JOB LIBRARY ===
 * One line per job. A job is a mini-game ("game" is a type known to client/MiniGameScreen:
 * ore, sum, change, simon, reaction) paid per shift. Add a lang key "job.maniaccity.<id>".
 *
 *   pay        dollars for a perfect shift at level 0 (each level adds 20 %)
 *   maxScore   perfect score of the game
 *   minTicks   fastest believable shift; the server rejects faster results
 */
public final class Jobs {
    private Jobs() {}

    public record Job(ResourceLocation id, String game, int pay, int maxScore, int minTicks) implements Identified {
        public String translationKey() { return "job." + id.getNamespace() + "." + id.getPath(); }
    }

    public static final SimpleRegistry<Job> REGISTRY = new SimpleRegistry<>("job");

    private static Job job(String path, String game, int pay, int maxScore, int minTicks) {
        return REGISTRY.register(new Job(new ResourceLocation(ManiacCity.MODID, path), game, pay, maxScore, minTicks));
    }

    public static final Job MINER      = job("miner",      "ore",      70, 15, 300);
    public static final Job ACCOUNTANT = job("accountant", "sum",     110, 5, 60);
    public static final Job CASHIER    = job("cashier",    "change",   80, 5, 60);
    public static final Job COOK       = job("cook",       "simon",    95, 5, 80);
    public static final Job SECURITY   = job("security",   "reaction", 90, 5, 100);

    public static void bootstrap() {}
}
