package com.maniaccity.library;

import com.maniaccity.api.BusinessType;
import com.maniaccity.api.SimpleRegistry;

/**
 * === BUSINESS LIBRARY ===
 * One line per business. Players start one by placing a Business Terminal: sneak + right click cycles
 * the business type, a plain right click pays the setup cost in dollars and opens it. A Business License
 * item (one per type, listed in the creative tab automatically) opens that business for free instead.
 * Add a lang key "business.maniaccity.<id>".
 *
 *   cost(n)           setup price in dollars
 *   income(n, ticks)  dollars per completed customer visit, delay before that customer shops again
 *   mask(f)           0..1 reduction of evidence smell within 24 blocks (cover for the smell)
 *   trust(f)          legal businesses: trust gained daily with citizens within 48 blocks
 *   illegal()         no trust bonus
 *   buysOrgans()      terminal buys organs from the owner
 */
public final class Businesses {
    private Businesses() {}

    public static final SimpleRegistry<BusinessType> REGISTRY = new SimpleRegistry<>("business");

    public static final BusinessType BUTCHER_SHOP = REGISTRY.register(
        BusinessType.builder("butcher_shop").cost(24).income(2, 2400).mask(0.45f).trust(1.0f).build());

    public static final BusinessType PIG_FARM = REGISTRY.register(
        BusinessType.builder("pig_farm").cost(16).income(1, 1800).mask(0.30f).trust(0.5f).build());

    public static final BusinessType FUNERAL_HOME = REGISTRY.register(
        BusinessType.builder("funeral_home").cost(40).income(3, 4800).mask(0.50f).trust(1.5f).build());

    public static final BusinessType RESTAURANT = REGISTRY.register(
        BusinessType.builder("restaurant").cost(20).income(2, 2400).mask(0.25f).trust(1.5f).build());

    public static final BusinessType SCRAPYARD = REGISTRY.register(
        BusinessType.builder("scrapyard").cost(48).income(1, 3600).mask(0.60f).trust(0.5f).build());

    public static final BusinessType BLACK_MARKET = REGISTRY.register(
        BusinessType.builder("black_market").illegal().cost(32).income(0, 6000).buysOrgans().build());

    public static void bootstrap() {}
}
