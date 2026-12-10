package com.maniaccity.entity;

import com.maniaccity.api.Profession;
import net.minecraft.util.RandomSource;

/**
 * The 90 civilian skins of the NPC pack: 3 looks x 5 social classes x 6 variants.
 * A skin is stored as one index; -1 means "this profession wears its own uniform texture".
 */
public final class Skins {
    private Skins() {}

    public static final String[] LOOKS = {"european", "asian", "black"};
    public static final String[] CLASSES = {"poor", "middle", "rich", "ghetto", "bandit"};
    public static final int POOR = 0, MIDDLE = 1, RICH = 2, GHETTO = 3, BANDIT = 4;
    public static final int VARIANTS = 6;
    public static final int COUNT = LOOKS.length * CLASSES.length * VARIANTS;

    public static int index(int look, int cls, int variant) {
        return (look * CLASSES.length + cls) * VARIANTS + variant;
    }

    /** File name (without extension) of a skin in textures/entity/npc. */
    public static String name(int skin) {
        int s = Math.floorMod(skin, COUNT);
        int variant = s % VARIANTS;
        int cls = (s / VARIANTS) % CLASSES.length;
        int look = s / (VARIANTS * CLASSES.length);
        return LOOKS[look] + "_" + CLASSES[cls] + "_" + (variant + 1);
    }

    public static int classOf(int skin) {
        return (Math.floorMod(skin, COUNT) / VARIANTS) % CLASSES.length;
    }

    /** Shared between the portrait and the model in the world. */
    public static String texture(CitizenEntity c) {
        return texture(c.getSkin(), c.getProfession().id().getPath(), c.getLook());
    }

    public static String texture(int skin, String id, int look) {
        if (skin >= 0) return "textures/entity/npc/" + name(skin) + ".png";
        switch (id) {
            case "elderly", "drug_addict", "stoner" -> { return "textures/entity/citizen/" + id + "_" + Math.floorMod(look, 3) + ".png"; }
            case "walker_woman" -> { return "textures/entity/citizen/mall_woman_" + Math.floorMod(look, 6) + ".png"; }
            case "walker_child" -> { return "textures/entity/citizen/pupil_" + (look & 3) + ".png"; }
            case "mall_woman" -> { return "textures/entity/citizen/mall_woman_" + Math.floorMod(look, 6) + ".png"; }
            case "mall_child" -> { return "textures/entity/citizen/pupil_" + (look & 3) + ".png"; }
            case "mall_guard" -> { return "textures/entity/citizen/guard.png"; }
            case "mall_police" -> { return "textures/entity/citizen/police.png"; }
            case "mall_sweets", "mall_pizza", "mall_chicken", "mall_shawarma", "mall_coffee", "mall_cinema", "mall_grocer" -> {
                return "textures/entity/citizen/food_seller.png"; }
            case "mall_cheap_clothes", "mall_sports", "mall_boutique" -> { return "textures/entity/citizen/clothes_seller.png"; }
            case "mall_electronics", "mall_jeweller", "mall_toys" -> { return "textures/entity/citizen/shopkeeper.png"; }
            default -> { }
        }
        if (id.equals("medic") || id.equals("civilian")) id += "_" + (look & 7);
        else if (id.equals("pupil") || id.equals("preschooler") || id.equals("street_child")
            || id.equals("office_worker")) id += "_" + (look & 3);
        return "textures/entity/citizen/" + id + ".png";
    }

    /** True for the professions that dress like ordinary people (the others keep their uniform). */
    public static boolean isCasual(Profession p) {
        return switch (p.id().getPath()) {
            case "civilian", "office_worker", "blogger", "bum", "bandit", "mall_shopper", "walker" -> true;
            default -> false;
        };
    }

    /**
     * Picks a skin for a profession. wealth is the district's wealth (0 slum, 1 ordinary, 2 rich) or -1 when unknown.
     * Returns -1 for the professions that wear a uniform.
     */
    public static int pick(RandomSource r, Profession p, int wealth) {
        if (!isCasual(p)) return -1;
        int cls;
        switch (p.id().getPath()) {
            case "bandit" -> cls = BANDIT;
            case "bum" -> cls = r.nextBoolean() ? POOR : GHETTO;
            case "office_worker", "blogger" -> cls = wealth >= 2 && r.nextInt(100) < 45 ? RICH : MIDDLE;
            default -> {
                int roll = r.nextInt(100);
                cls = switch (wealth) {
                    case 0 -> roll < 40 ? GHETTO : POOR;
                    case 1 -> roll < 75 ? MIDDLE : POOR;
                    case 2 -> roll < 70 ? RICH : MIDDLE;
                    default -> roll < 50 ? MIDDLE : roll < 75 ? POOR : RICH;
                };
            }
        }
        return index(r.nextInt(LOOKS.length), cls, r.nextInt(VARIANTS));
    }
}
