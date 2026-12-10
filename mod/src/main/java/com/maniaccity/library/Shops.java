package com.maniaccity.library;

import com.maniaccity.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * === SHOP LIBRARY ===
 * A seller is any profession listed here. Right click on them opens the shop screen.
 * Add a seller: create the profession in Professions, then one line in bootstrap() with its offers.
 * Prices are in dollars. Titles are lang keys "shop.maniaccity.<profession path>".
 */
public final class Shops {
    private Shops() {}

    public record Offer(Supplier<ItemStack> stack, int price) {}

    private static final Map<ResourceLocation, List<Offer>> SHOPS = new HashMap<>();

    public static List<Offer> offersFor(ResourceLocation profession) {
        bootstrap();
        return SHOPS.get(profession);
    }

    private static final List<List<Offer>> CASES = new java.util.ArrayList<>();

    /** What the shop windows of a kind (0 phones, 1 clothes, 2 tools, 3 jewellery) show. */
    public static List<Offer> caseOffers(int kind) {
        bootstrap();
        return CASES.get(Math.max(0, Math.min(3, kind)));
    }

    public static boolean isSeller(ResourceLocation profession) {
        bootstrap();
        return SHOPS.containsKey(profession);
    }

    private static Offer of(Item item, int count, int price) {
        return new Offer(() -> new ItemStack(item, count), price);
    }

    /** A garment (or any dyeable item) in a given colour. */
    private static Offer dyed(Item item, int rgb, int price) {
        return new Offer(() -> {
            ItemStack s = new ItemStack(item);
            ((DyeableLeatherItem) item).setColor(s, rgb);
            return s;
        }, price);
    }

    /** A designer garment: the same item, a brand on its name, a boutique price. */
    private static Offer lux(Item item, int rgb, int price, String brand) {
        return new Offer(() -> {
            ItemStack s = new ItemStack(item);
            ((DyeableLeatherItem) item).setColor(s, rgb);
            s.setHoverName(net.minecraft.network.chat.Component.translatable("item.maniaccity.luxury",
                    s.getItem().getDescription(), net.minecraft.network.chat.Component.translatable("brand.maniaccity." + brand))
                .withStyle(st -> st.withItalic(false).withColor(net.minecraft.ChatFormatting.GOLD)));
            return s;
        }, price);
    }

    private static void add(com.maniaccity.api.Profession p, Offer... offers) {
        SHOPS.put(p.id(), List.of(offers));
    }

    private static boolean booted;

    public static void bootstrap() {
        if (booted) return;
        booted = true;
        add(Professions.BARTENDER,
            of(Items.HONEY_BOTTLE, 1, 12), of(Items.MILK_BUCKET, 1, 10), of(Items.SWEET_BERRIES, 4, 6),
            of(Items.GOLDEN_CARROT, 1, 25), of(Items.GOLDEN_APPLE, 1, 70),
            of(ModItems.LAGER_CAN.get(), 1, 7), of(ModItems.LAGER_BOTTLE_500.get(), 1, 9), of(ModItems.LAGER_BOTTLE_1000.get(), 1, 14),
            of(ModItems.DARK_BEER_CAN.get(), 1, 8), of(ModItems.DARK_BEER_BOTTLE_500.get(), 1, 10), of(ModItems.DARK_BEER_BOTTLE_1000.get(), 1, 15),
            of(ModItems.RED_WINE.get(), 1, 23), of(ModItems.WHISKY.get(), 1, 45), of(ModItems.VODKA_TSARSKAYA.get(), 1, 32),
            of(ModItems.VODKA_FIVE_LAKES.get(), 1, 25));
        add(Professions.FOOD_SELLER,
            of(Items.BREAD, 1, 3), of(Items.COOKED_BEEF, 1, 7), of(Items.COOKED_PORKCHOP, 1, 7),
            of(Items.PUMPKIN_PIE, 1, 6), of(Items.COOKIE, 8, 5), of(Items.CAKE, 1, 18),
            of(Items.HONEY_BOTTLE, 1, 8), of(Items.GOLDEN_APPLE, 1, 60));
        add(Professions.CLOTHES_SELLER,
            dyed(ModItems.TSHIRT.get(), 0xF4F4F4, 18), dyed(ModItems.TSHIRT.get(), 0x111111, 18), dyed(ModItems.TSHIRT.get(), 0xC62828, 18),
            dyed(ModItems.TSHIRT.get(), 0x1565C0, 18), dyed(ModItems.TSHIRT.get(), 0x2E7D32, 18),
            dyed(ModItems.SHIRT.get(), 0xFFFFFF, 30), dyed(ModItems.SHIRT.get(), 0x8EC5FF, 30), dyed(ModItems.SHIRT.get(), 0x111111, 30),
            dyed(ModItems.HOODIE.get(), 0x1B1B1B, 45), dyed(ModItems.HOODIE.get(), 0xC62828, 45), dyed(ModItems.HOODIE.get(), 0x6B6B76, 45),
            dyed(ModItems.HOODIE.get(), 0x1565C0, 45), dyed(ModItems.HOODIE.get(), 0xFF2DAA, 55),
            dyed(ModItems.SUIT_JACKET.get(), 0x15151A, 140), dyed(ModItems.SUIT_JACKET.get(), 0x1F2A44, 140), dyed(ModItems.SUIT_JACKET.get(), 0x6E6E6E, 140),
            dyed(ModItems.LEATHER_JACKET.get(), 0x1E1510, 120), dyed(ModItems.LEATHER_JACKET.get(), 0x5A3A22, 120),
            dyed(ModItems.TRACKSUIT.get(), 0x1565C0, 70), dyed(ModItems.TRACKSUIT.get(), 0x111111, 70), dyed(ModItems.TRACKSUIT.get(), 0xC62828, 70),
            dyed(ModItems.JEANS.get(), 0x2B4C8C, 50), dyed(ModItems.JEANS.get(), 0x111111, 50), dyed(ModItems.JEANS.get(), 0x6B6B76, 50),
            dyed(ModItems.TROUSERS.get(), 0x23293A, 60), dyed(ModItems.TROUSERS.get(), 0xC8B48A, 60),
            dyed(ModItems.SHORTS.get(), 0x3A6EA5, 30), dyed(ModItems.SHORTS.get(), 0xC8B48A, 30),
            dyed(ModItems.SNEAKERS.get(), 0xEEEEEE, 60), dyed(ModItems.SNEAKERS.get(), 0x111111, 60), dyed(ModItems.SNEAKERS.get(), 0xC62828, 60),
            dyed(ModItems.BOOTS.get(), 0x3E2A1A, 85), dyed(ModItems.BOOTS.get(), 0x111111, 85),
            dyed(ModItems.CAP.get(), 0xC62828, 20), dyed(ModItems.CAP.get(), 0x111111, 20), dyed(ModItems.CAP.get(), 0x1565C0, 20),
            dyed(ModItems.BEANIE.get(), 0x111111, 18), dyed(ModItems.BEANIE.get(), 0x6B6B76, 18),
            of(ModItems.BALACLAVA.get(), 1, 35));
        CASES.add(List.of(of(ModItems.PHONE.get(), 1, 60), of(ModItems.PHONE_SMART.get(), 1, 220),
            of(ModItems.PHONE_PRO.get(), 1, 600), of(ModItems.PHONE_GOLD.get(), 1, 1500)));
        CASES.add(List.of(dyed(ModItems.SUIT_JACKET.get(), 0x15151A, 140), dyed(ModItems.LEATHER_JACKET.get(), 0x1E1510, 120),
            dyed(ModItems.HOODIE.get(), 0x6B6B76, 45), dyed(ModItems.TSHIRT.get(), 0xF4F4F4, 18), dyed(ModItems.SHIRT.get(), 0x8EC5FF, 30),
            dyed(ModItems.TRACKSUIT.get(), 0x1565C0, 70), dyed(ModItems.JEANS.get(), 0x2B4C8C, 50), dyed(ModItems.TROUSERS.get(), 0x23293A, 60),
            dyed(ModItems.SHORTS.get(), 0x3A6EA5, 30), dyed(ModItems.SNEAKERS.get(), 0xEEEEEE, 60), dyed(ModItems.BOOTS.get(), 0x3E2A1A, 85),
            dyed(ModItems.CAP.get(), 0xC62828, 20), dyed(ModItems.BEANIE.get(), 0x111111, 18), of(ModItems.BALACLAVA.get(), 1, 35)));
        CASES.add(List.of(of(ModItems.ROPE.get(), 2, 20), of(ModItems.PEPPER_SPRAY.get(), 1, 45), of(ModItems.LOCKPICK.get(), 2, 40),
            of(ModItems.SCRUB_BRUSH.get(), 1, 15)));
        CASES.add(List.of(of(Items.GOLD_INGOT, 3, 90), of(Items.EMERALD, 2, 100), of(Items.DIAMOND, 1, 180), of(Items.AMETHYST_SHARD, 4, 30)));
        // the dealer's whole range, cheap classes first; a poorer city only sells the first part (see ShopService.visibleOffers)
        java.util.List<Offer> cars = new java.util.ArrayList<>();
        for (com.maniaccity.car.CarDef d : com.maniaccity.car.Cars.sellable()) cars.add(of(ModItems.carItem(d), 1, d.price));
        SHOPS.put(Professions.CAR_DEALER.id(), List.copyOf(cars));
        add(Professions.GUN_DEALER,
            of(ModItems.MAKAROV_PISTOL.get(), 1, 2800),
            of(ModItems.SAWED_OFF.get(), 1, 3400),
            of(ModItems.SUBMACHINE_GUN.get(), 1, 4800),
            of(ModItems.FLAMETHROWER.get(), 1, 6500),
            of(ModItems.FLAME_CAN_SMALL.get(), 1, 110),
            of(ModItems.FLAME_CAN_MEDIUM.get(), 1, 190),
            of(ModItems.FLAME_CAN_LARGE.get(), 1, 280),
            of(ModItems.KEVLAR_VEST.get(), 1, 1600),
            of(ModItems.GRENADE.get(), 1, 450),
            of(ModItems.GRENADE.get(), 3, 1200),
            of(ModItems.PISTOL_AMMO.get(), 8, 120),
            of(ModItems.PISTOL_AMMO.get(), 24, 320),
            of(ModItems.PISTOL_AMMO.get(), 64, 780),
            of(ModItems.PEPPER_SPRAY.get(), 1, 80));
        add(Professions.SHOPKEEPER,
            of(ModItems.PHONE.get(), 1, 60), of(ModItems.PHONE_SMART.get(), 1, 220), of(ModItems.PHONE_PRO.get(), 1, 600),
            of(ModItems.PHONE_GOLD.get(), 1, 1500), of(ModItems.ROPE.get(), 2, 20), of(ModItems.PEPPER_SPRAY.get(), 1, 45),
            of(ModItems.LOCKPICK.get(), 2, 40), of(ModItems.GANG_FLAG.get(), 1, 100), of(ModItems.SCRUB_BRUSH.get(), 1, 15), of(ModItems.BUTCHER_BAG.get(), 1, 25),
            of(ModItems.CLEAVER.get(), 1, 45), of(ModItems.SCALPEL.get(), 1, 40), of(Items.BUCKET, 1, 10), of(Items.IRON_SHOVEL, 1, 20));
        // ---- shopping mall "Galaktika" ----
        add(Professions.MALL_GROCER,
            of(Items.BREAD, 2, 4), of(Items.APPLE, 4, 4), of(Items.CARROT, 4, 3), of(Items.BAKED_POTATO, 3, 4),
            of(Items.COOKED_CHICKEN, 1, 6), of(Items.COOKED_BEEF, 1, 7), of(Items.COOKED_SALMON, 1, 7), of(Items.MELON_SLICE, 6, 4),
            of(Items.MILK_BUCKET, 1, 8), of(Items.HONEY_BOTTLE, 1, 7), of(Items.EGG, 6, 3), of(Items.SUGAR, 4, 2),
            of(ModItems.COLA.get(), 1, 3), of(ModItems.LEMONADE.get(), 1, 3), of(ModItems.CHOCOLATE.get(), 1, 3),
            of(Items.TORCH, 16, 4), of(Items.CANDLE, 2, 5), of(Items.SOUL_LANTERN, 1, 9),
            of(ModItems.LAGER_CAN.get(), 1, 5), of(ModItems.LAGER_BOTTLE_500.get(), 1, 6), of(ModItems.LAGER_BOTTLE_1000.get(), 1, 10),
            of(ModItems.DARK_BEER_CAN.get(), 1, 6), of(ModItems.DARK_BEER_BOTTLE_500.get(), 1, 7), of(ModItems.DARK_BEER_BOTTLE_1000.get(), 1, 11),
            of(ModItems.RED_WINE.get(), 1, 17), of(ModItems.WHISKY.get(), 1, 36), of(ModItems.VODKA_TSARSKAYA.get(), 1, 25),
            of(ModItems.VODKA_FIVE_LAKES.get(), 1, 19));
        add(Professions.MALL_ELECTRONICS,
            of(ModItems.PHONE.get(), 1, 120), of(ModItems.PHONE_SMART.get(), 1, 450), of(ModItems.PHONE_PRO.get(), 1, 1200),
            of(ModItems.PHONE_GOLD.get(), 1, 6000), of(Items.SPYGLASS, 1, 90), of(Items.COMPASS, 1, 40), of(Items.CLOCK, 1, 60),
            of(Items.REDSTONE_LAMP, 2, 15), of(Items.JUKEBOX, 1, 160));
        add(Professions.MALL_JEWELLER,
            of(Items.GOLD_NUGGET, 9, 90), of(Items.GOLD_INGOT, 1, 95), of(Items.EMERALD, 1, 180), of(Items.AMETHYST_SHARD, 4, 120),
            of(Items.DIAMOND, 1, 900), of(ModItems.PHONE_GOLD.get(), 1, 6500), of(Items.GOLDEN_HELMET, 1, 650));
        add(Professions.MALL_TOYS,
            of(Items.FIREWORK_ROCKET, 8, 20), of(Items.SNOWBALL, 16, 8), of(Items.SLIME_BALL, 4, 15), of(Items.NAME_TAG, 1, 40),
            of(Items.MUSIC_DISC_CAT, 1, 60), of(Items.MUSIC_DISC_BLOCKS, 1, 60), of(Items.MUSIC_DISC_CHIRP, 1, 60),
            of(Items.PAINTING, 1, 25), of(Items.BELL, 1, 80), of(Items.TOTEM_OF_UNDYING, 1, 2500));
        add(Professions.MALL_SWEETS,
            of(ModItems.DONUT.get(), 1, 4), of(ModItems.ICE_CREAM.get(), 1, 5), of(ModItems.CHOCOLATE.get(), 1, 3),
            of(Items.COOKIE, 8, 5), of(Items.CAKE, 1, 18), of(Items.PUMPKIN_PIE, 1, 6), of(ModItems.MILKSHAKE.get(), 1, 6));
        add(Professions.MALL_PIZZA,
            of(ModItems.PIZZA_SLICE.get(), 1, 4), of(ModItems.PIZZA.get(), 1, 14), of(ModItems.COLA.get(), 1, 3),
            of(ModItems.LEMONADE.get(), 1, 3));
        add(Professions.MALL_CHICKEN,
            of(ModItems.BURGER.get(), 1, 6), of(ModItems.CHEESEBURGER.get(), 1, 7), of(ModItems.CHICKEN_BUCKET.get(), 1, 15),
            of(ModItems.FRIES.get(), 1, 3), of(ModItems.COLA.get(), 1, 3), of(ModItems.MILKSHAKE.get(), 1, 5),
            of(ModItems.ICE_CREAM.get(), 1, 4));
        add(Professions.MALL_SHAWARMA,
            of(ModItems.SHAWARMA.get(), 1, 7), of(ModItems.FRIES.get(), 1, 3), of(ModItems.COLA.get(), 1, 3),
            of(ModItems.LEMONADE.get(), 1, 3));
        add(Professions.MALL_COFFEE,
            of(ModItems.COFFEE.get(), 1, 4), of(ModItems.COLA.get(), 1, 3), of(ModItems.LEMONADE.get(), 1, 3),
            of(ModItems.MILKSHAKE.get(), 1, 5), of(ModItems.DONUT.get(), 1, 4), of(Items.COOKIE, 4, 4));
        add(Professions.MALL_CINEMA,
            of(ModItems.POPCORN.get(), 1, 4), of(ModItems.COLA.get(), 1, 3), of(ModItems.CHOCOLATE.get(), 1, 3),
            of(ModItems.ICE_CREAM.get(), 1, 4));
        add(Professions.MALL_CHEAP_CLOTHES,
            dyed(ModItems.TSHIRT.get(), 0xF4F4F4, 7), dyed(ModItems.TSHIRT.get(), 0xF2C230, 7), dyed(ModItems.TSHIRT.get(), 0x2E7D32, 7),
            dyed(ModItems.HOODIE.get(), 0x6B6B76, 18), dyed(ModItems.HOODIE.get(), 0x1565C0, 18), dyed(ModItems.SHIRT.get(), 0x8EC5FF, 12),
            dyed(ModItems.JEANS.get(), 0x2B4C8C, 20), dyed(ModItems.SHORTS.get(), 0xC8B48A, 10), dyed(ModItems.TROUSERS.get(), 0x3A3A3A, 22),
            dyed(ModItems.SNEAKERS.get(), 0xDDDDDD, 22), dyed(ModItems.CAP.get(), 0xF08A1E, 6), dyed(ModItems.BEANIE.get(), 0x444444, 6));
        add(Professions.MALL_SPORTS,
            dyed(ModItems.TRACKSUIT.get(), 0x111111, 75), dyed(ModItems.TRACKSUIT.get(), 0x1565C0, 75), dyed(ModItems.TRACKSUIT.get(), 0x2FBF5A, 75),
            dyed(ModItems.TRACKSUIT.get(), 0xC62828, 75), dyed(ModItems.SNEAKERS.get(), 0xFFFFFF, 65), dyed(ModItems.SNEAKERS.get(), 0x111111, 65),
            dyed(ModItems.SNEAKERS.get(), 0xFF2DAA, 70), dyed(ModItems.SHORTS.get(), 0x111111, 28), dyed(ModItems.CAP.get(), 0x111111, 20),
            dyed(ModItems.CAP.get(), 0x2FBF5A, 20), of(Items.BOW, 1, 60), of(Items.ARROW, 16, 15), of(Items.FISHING_ROD, 1, 35));
        add(Professions.MALL_BOUTIQUE,
            lux(ModItems.SUIT_JACKET.get(), 0x15151A, 900, "aristokrat"), lux(ModItems.SUIT_JACKET.get(), 0xF4F0E6, 950, "milano"),
            lux(ModItems.SUIT_JACKET.get(), 0x6A1B2A, 1100, "versaci"), lux(ModItems.LEATHER_JACKET.get(), 0x111111, 1400, "versaci"),
            lux(ModItems.SHIRT.get(), 0xFFFFFF, 320, "aristokrat"), lux(ModItems.SHIRT.get(), 0xC9A227, 450, "milano"),
            lux(ModItems.TROUSERS.get(), 0x15151A, 420, "aristokrat"), lux(ModItems.HOODIE.get(), 0xC9A227, 800, "versaci"),
            lux(ModItems.SNEAKERS.get(), 0xFFFFFF, 700, "milano"), lux(ModItems.BOOTS.get(), 0x3A2414, 650, "aristokrat"),
            lux(ModItems.CAP.get(), 0xC9A227, 300, "versaci"));
    }
}
