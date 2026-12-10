package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.item.BusinessLicenseItem;
import com.maniaccity.item.ButcherBagItem;
import com.maniaccity.car.CarDef;
import com.maniaccity.car.Cars;
import com.maniaccity.item.CarItem;
import com.maniaccity.item.SeismicScannerItem;
import com.maniaccity.item.EvidenceItem;
import com.maniaccity.item.LockpickItem;
import com.maniaccity.item.PhoneItem;
import com.maniaccity.item.RopeItem;
import com.maniaccity.item.ClothingItem;
import net.minecraft.world.item.ArmorItem;
import com.maniaccity.item.PepperSprayItem;
import com.maniaccity.item.ScrubBrushItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ManiacCity.MODID);

    private static Item.Properties props() { return new Item.Properties(); }
    public static final RegistryObject<Item> COACH_TICKET = ITEMS.register("coach_ticket",()->new Item(props().stacksTo(1)));

    // Tools
    public static final RegistryObject<Item> SCALPEL = ITEMS.register("scalpel", () -> new Item(props().stacksTo(1).durability(120)));
    public static final RegistryObject<Item> CLEAVER = ITEMS.register("cleaver", () -> new Item(props().stacksTo(1).durability(250)));
    public static final RegistryObject<Item> SCRUB_BRUSH = ITEMS.register("scrub_brush", () -> new ScrubBrushItem(props().durability(200)));

    // Bags
    public static final RegistryObject<Item> BUTCHER_BAG = ITEMS.register("butcher_bag", () -> new ButcherBagItem(props(), 0.5F, 8));
    public static final RegistryObject<Item> SEALED_BAG = ITEMS.register("sealed_bag", () -> new ButcherBagItem(props(), 0.2F, 6));

    // Body parts (load = weight points for the bag) and organs
    public static final RegistryObject<Item> PART_HEAD = ITEMS.register("body_part_head", () -> new EvidenceItem(props(), false, 2));
    public static final RegistryObject<Item> PART_TORSO = ITEMS.register("body_part_torso", () -> new EvidenceItem(props(), false, 4));
    public static final RegistryObject<Item> PART_ARM = ITEMS.register("body_part_arm", () -> new EvidenceItem(props(), false, 1));
    public static final RegistryObject<Item> PART_LEG = ITEMS.register("body_part_leg", () -> new EvidenceItem(props(), false, 2));
    public static final RegistryObject<Item> ORGAN_HEART = ITEMS.register("organ_heart", () -> new EvidenceItem(props(), true, 1));
    public static final RegistryObject<Item> ORGAN_LIVER = ITEMS.register("organ_liver", () -> new EvidenceItem(props(), true, 1));
    public static final RegistryObject<Item> ORGAN_KIDNEY = ITEMS.register("organ_kidney", () -> new EvidenceItem(props(), true, 1));

    // Business
    private static RegistryObject<Item> note(String id,int cents) { return ITEMS.register(id, () -> new com.maniaccity.item.BanknoteItem(props(),cents)); }
    public static final RegistryObject<Item> BANKNOTE = note("banknote",500); // legacy $5
    public static final RegistryObject<Item> NOTE_10C=note("note_10c",10), NOTE_50C=note("note_50c",50),
        NOTE_1=note("note_1",100), NOTE_10=note("note_10",1000), NOTE_20=note("note_20",2000);
    public static final java.util.List<RegistryObject<Item>> NOTES=java.util.List.of(NOTE_20,NOTE_10,BANKNOTE,NOTE_1,NOTE_50C,NOTE_10C);
    public static final RegistryObject<Item> ATM=ITEMS.register("atm",()->new BlockItem(ModBlocks.ATM.get(),props()));
    public static final RegistryObject<Item> FUEL_CAN=ITEMS.register("fuel_can",()->new com.maniaccity.item.FuelCanItem(props().stacksTo(1)));
    public static final RegistryObject<Item> POLICE_BATON = ITEMS.register("police_baton", () -> new com.maniaccity.item.PoliceBatonItem(props().stacksTo(1)));
    public static final RegistryObject<Item> FLAMETHROWER = ITEMS.register("flamethrower", () -> new com.maniaccity.item.FlameProjectorItem(props()));
    public static final RegistryObject<Item> FLAME_CAN_SMALL = flameCan("flame_can_small", 4);
    public static final RegistryObject<Item> FLAME_CAN_MEDIUM = flameCan("flame_can_medium", 8);
    public static final RegistryObject<Item> FLAME_CAN_LARGE = flameCan("flame_can_large", 12);

    // Alcohol: package volume, serving size and ABV by volume.
    public static final RegistryObject<Item> LAGER_CAN = alcohol("lager_can", 500, 125, 4.5, true);
    public static final RegistryObject<Item> LAGER_BOTTLE_500 = alcohol("lager_bottle_500", 500, 125, 4.5, false);
    public static final RegistryObject<Item> LAGER_BOTTLE_1000 = alcohol("lager_bottle_1000", 1000, 125, 4.5, false);
    public static final RegistryObject<Item> DARK_BEER_CAN = alcohol("dark_beer_can", 500, 125, 6, true);
    public static final RegistryObject<Item> DARK_BEER_BOTTLE_500 = alcohol("dark_beer_bottle_500", 500, 125, 6, false);
    public static final RegistryObject<Item> DARK_BEER_BOTTLE_1000 = alcohol("dark_beer_bottle_1000", 1000, 125, 6, false);
    public static final RegistryObject<Item> RED_WINE = alcohol("red_wine", 1000, 100, 12, false);
    public static final RegistryObject<Item> WHISKY = alcohol("whisky", 700, 25, 40, false);
    public static final RegistryObject<Item> VODKA_TSARSKAYA = alcohol("vodka_tsarskaya", 500, 25, 40, false);
    public static final RegistryObject<Item> VODKA_FIVE_LAKES = alcohol("vodka_five_lakes", 500, 25, 40, false);
    public static final RegistryObject<Item> EMPTY_DRINK_CAN = ITEMS.register("empty_drink_can", () -> new Item(props()));
    public static final java.util.List<RegistryObject<Item>> ALCOHOL_DRINKS = java.util.List.of(
        LAGER_CAN, LAGER_BOTTLE_500, LAGER_BOTTLE_1000, DARK_BEER_CAN, DARK_BEER_BOTTLE_500, DARK_BEER_BOTTLE_1000,
        RED_WINE, WHISKY, VODKA_TSARSKAYA, VODKA_FIVE_LAKES);
    private static RegistryObject<Item> alcohol(String id, int ml, int sip, double abv, boolean can) {
        return ITEMS.register(id, () -> new com.maniaccity.item.AlcoholItem(props(), ml, sip, abv, can));
    }

    // ---- shopping mall food and the shopping cart ----
    public static final RegistryObject<Item> PIZZA_SLICE = ITEMS.register("pizza_slice", () -> new com.maniaccity.item.MallFoodItem(props(), 5, 0.6F, false, true, 0));
    public static final RegistryObject<Item> PIZZA = ITEMS.register("pizza", () -> new com.maniaccity.item.MallFoodItem(props(), 12, 0.8F, false, false, 0));
    public static final RegistryObject<Item> BURGER = ITEMS.register("burger", () -> new com.maniaccity.item.MallFoodItem(props(), 8, 0.8F, false, false, 0));
    public static final RegistryObject<Item> CHEESEBURGER = ITEMS.register("cheeseburger", () -> new com.maniaccity.item.MallFoodItem(props(), 9, 0.8F, false, false, 0));
    public static final RegistryObject<Item> CHICKEN_BUCKET = ITEMS.register("chicken_bucket", () -> new com.maniaccity.item.MallFoodItem(props(), 12, 0.9F, false, false, 0));
    public static final RegistryObject<Item> FRIES = ITEMS.register("fries", () -> new com.maniaccity.item.MallFoodItem(props(), 4, 0.4F, false, true, 0));
    public static final RegistryObject<Item> SHAWARMA = ITEMS.register("shawarma", () -> new com.maniaccity.item.MallFoodItem(props(), 10, 0.9F, false, false, 0));
    public static final RegistryObject<Item> COLA = ITEMS.register("cola", () -> new com.maniaccity.item.MallFoodItem(props(), 2, 0.2F, true, true, 30));
    public static final RegistryObject<Item> LEMONADE = ITEMS.register("lemonade", () -> new com.maniaccity.item.MallFoodItem(props(), 2, 0.3F, true, true, 0));
    public static final RegistryObject<Item> COFFEE = ITEMS.register("coffee", () -> new com.maniaccity.item.MallFoodItem(props(), 1, 0.2F, true, true, 60));
    public static final RegistryObject<Item> MILKSHAKE = ITEMS.register("milkshake", () -> new com.maniaccity.item.MallFoodItem(props(), 4, 0.5F, true, false, 0));
    public static final RegistryObject<Item> ICE_CREAM = ITEMS.register("ice_cream", () -> new com.maniaccity.item.MallFoodItem(props(), 3, 0.3F, false, true, 0));
    public static final RegistryObject<Item> DONUT = ITEMS.register("donut", () -> new com.maniaccity.item.MallFoodItem(props(), 4, 0.4F, false, true, 0));
    public static final RegistryObject<Item> POPCORN = ITEMS.register("popcorn", () -> new com.maniaccity.item.MallFoodItem(props(), 3, 0.3F, false, true, 0));
    public static final RegistryObject<Item> CHOCOLATE = ITEMS.register("chocolate", () -> new com.maniaccity.item.MallFoodItem(props(), 3, 0.4F, false, true, 0));
    public static final RegistryObject<Item> SHOPPING_CART = ITEMS.register("shopping_cart", () -> new Item(props().stacksTo(1)));
    public static final java.util.List<RegistryObject<Item>> MALL_FOODS = java.util.List.of(PIZZA_SLICE, PIZZA, BURGER, CHEESEBURGER, CHICKEN_BUCKET, FRIES, SHAWARMA, COLA, LEMONADE, COFFEE, MILKSHAKE, ICE_CREAM, DONUT, POPCORN, CHOCOLATE);
    private static RegistryObject<Item> flameCan(String id, int capacity) {
        return ITEMS.register(id, () -> new com.maniaccity.item.FlameCanItem(props().stacksTo(1), capacity));
    }
    public static final RegistryObject<Item> BUSINESS_LICENSE = ITEMS.register("business_license", () -> new BusinessLicenseItem(props()));
    public static final RegistryObject<Item> BUSINESS_TERMINAL = ITEMS.register("business_terminal",
        () -> new BlockItem(ModBlocks.BUSINESS_TERMINAL.get(), props()));

    // Cars, phone, lockpick
    /** One item per car model of the catalogue ({@link Cars}); the item id is the model's itemId. */
    private static final java.util.Map<String, RegistryObject<Item>> CARS = registerCars();
    public static final RegistryObject<Item> PHONE_CRACKED = ITEMS.register("phone_cracked", () -> new PhoneItem(props().stacksTo(1), 0, true, false));
    public static final RegistryObject<Item> PHONE_BUTTON = ITEMS.register("phone_button", () -> new PhoneItem(props().stacksTo(1), 0, false, true));
    public static final RegistryObject<Item> PHONE = ITEMS.register("phone", () -> new PhoneItem(props().stacksTo(1)));
    public static final RegistryObject<Item> PHONE_SMART = ITEMS.register("phone_smart", () -> new PhoneItem(props().stacksTo(1), 1));
    public static final RegistryObject<Item> PHONE_PRO = ITEMS.register("phone_pro", () -> new PhoneItem(props().stacksTo(1), 2));
    public static final RegistryObject<Item> PHONE_GOLD = ITEMS.register("phone_gold", () -> new PhoneItem(props().stacksTo(1), 3));
    public static final RegistryObject<Item> ROPE = ITEMS.register("rope", () -> new RopeItem(props()));
    public static final RegistryObject<Item> PEPPER_SPRAY = ITEMS.register("pepper_spray", () -> new PepperSprayItem(props()));
    public static final RegistryObject<Item> MAKAROV_PISTOL = ITEMS.register("makarov_pistol",
        () -> new com.maniaccity.item.GunItem(8, 8, 1, 0.032D, 42.0D, 24.0F, 9.0F, 1.45F, props()));
    public static final RegistryObject<Item> SAWED_OFF = ITEMS.register("sawed_off",
        () -> new com.maniaccity.item.GunItem(16, 2, 5, 0.14D, 20.0D, 11.0F, 5.5F, 0.85F, props()));
    public static final RegistryObject<Item> SUBMACHINE_GUN = ITEMS.register("submachine_gun",
        () -> new com.maniaccity.item.GunItem(3, 24, 1, 0.055D, 44.0D, 18.0F, 7.0F, 1.65F, props()));
    public static final RegistryObject<Item> KEVLAR_VEST = ITEMS.register("kevlar_vest",
        () -> new ClothingItem("kevlar_vest", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, false, 0x262B34, props()));
    public static final RegistryObject<Item> PISTOL_AMMO = ITEMS.register("pistol_ammo",
        () -> new Item(props().stacksTo(64)));
    public static final RegistryObject<Item> GRENADE = ITEMS.register("grenade",
        () -> new com.maniaccity.item.GrenadeItem(props()));
    public static final RegistryObject<Item> VOTING_BOOTH = ITEMS.register("voting_booth", () -> new BlockItem(ModBlocks.VOTING_BOOTH.get(), props()));
    public static final RegistryObject<Item> CELL_TOWER = ITEMS.register("cell_tower", () -> new BlockItem(ModBlocks.CELL_TOWER.get(), props()));
    public static final RegistryObject<Item> DISPLAY_CASE = ITEMS.register("display_case", () -> new BlockItem(ModBlocks.DISPLAY_CASE.get(), props()));
    public static final RegistryObject<Item> HOODIE = ITEMS.register("hoodie", () -> new ClothingItem("hoodie", ArmorItem.Type.CHESTPLATE, false, 0x4A4A55, props()));
    public static final RegistryObject<Item> LEATHER_JACKET = ITEMS.register("leather_jacket", () -> new ClothingItem("leather_jacket", ArmorItem.Type.CHESTPLATE, false, 0x2A1E16, props()));
    public static final RegistryObject<Item> TRACKSUIT = ITEMS.register("tracksuit", () -> new ClothingItem("tracksuit", ArmorItem.Type.CHESTPLATE, false, 0x1565C0, props()));
    public static final RegistryObject<Item> JEANS = ITEMS.register("jeans", () -> new ClothingItem("jeans", ArmorItem.Type.LEGGINGS, false, 0x2B4C8C, props()));
    public static final RegistryObject<Item> SNEAKERS = ITEMS.register("sneakers", () -> new ClothingItem("sneakers", ArmorItem.Type.BOOTS, false, 0xEEEEEE, props()));
    public static final RegistryObject<Item> CAP = ITEMS.register("cap", () -> new ClothingItem("cap", ArmorItem.Type.HELMET, false, 0xC62828, props()));
    public static final RegistryObject<Item> BALACLAVA = ITEMS.register("balaclava", () -> new ClothingItem("balaclava", ArmorItem.Type.HELMET, true, 0x181818, props()));
    public static final RegistryObject<Item> MAYOR_DESK = ITEMS.register("mayor_desk", () -> new BlockItem(ModBlocks.MAYOR_DESK.get(), props()));
    public static final RegistryObject<Item> CANTEEN_COUNTER = ITEMS.register("canteen_counter", () -> new BlockItem(ModBlocks.CANTEEN_COUNTER.get(), props()));
    public static final RegistryObject<Item> GANG_FLAG = ITEMS.register("gang_flag", () -> new BlockItem(ModBlocks.GANG_FLAG.get(), props()));
    public static final RegistryObject<Item> ARMY_JACKET = ITEMS.register("army_jacket", () -> new ClothingItem("army_jacket", ArmorItem.Type.CHESTPLATE, false, 0x4B5320, props()));
    public static final RegistryObject<Item> ARMY_PANTS = ITEMS.register("army_pants", () -> new ClothingItem("army_pants", ArmorItem.Type.LEGGINGS, false, 0x3E4A2A, props()));
    public static final RegistryObject<Item> ARMY_BOOTS = ITEMS.register("army_boots", () -> new ClothingItem("army_boots", ArmorItem.Type.BOOTS, false, 0x2A2A20, props()));
    public static final RegistryObject<Item> BERET = ITEMS.register("beret", () -> new ClothingItem("beret", ArmorItem.Type.HELMET, false, 0x6B2A2A, props()));
    public static final RegistryObject<Item> TSHIRT = ITEMS.register("tshirt", () -> new ClothingItem("tshirt", ArmorItem.Type.CHESTPLATE, false, 0xF4F4F4, props()));
    public static final RegistryObject<Item> SHIRT = ITEMS.register("shirt", () -> new ClothingItem("shirt", ArmorItem.Type.CHESTPLATE, false, 0xFFFFFF, props()));
    public static final RegistryObject<Item> SUIT_JACKET = ITEMS.register("suit_jacket", () -> new ClothingItem("suit_jacket", ArmorItem.Type.CHESTPLATE, false, 0x1F2430, props()));
    public static final RegistryObject<Item> SHORTS = ITEMS.register("shorts", () -> new ClothingItem("shorts", ArmorItem.Type.LEGGINGS, false, 0x3A6EA5, props()));
    public static final RegistryObject<Item> TROUSERS = ITEMS.register("trousers", () -> new ClothingItem("trousers", ArmorItem.Type.LEGGINGS, false, 0x23293A, props()));
    public static final RegistryObject<Item> BOOTS = ITEMS.register("boots", () -> new ClothingItem("boots", ArmorItem.Type.BOOTS, false, 0x3E2A1A, props()));
    public static final RegistryObject<Item> BEANIE = ITEMS.register("beanie", () -> new ClothingItem("beanie", ArmorItem.Type.HELMET, false, 0x8E1B1B, props()));
    public static final RegistryObject<Item> LOCKPICK = ITEMS.register("lockpick", () -> new LockpickItem(props()));
    /** Every dyeable garment (their item colours are registered on the client). */
    public static final java.util.List<RegistryObject<Item>> GARMENTS = java.util.List.of(HOODIE, LEATHER_JACKET, TRACKSUIT, JEANS, SNEAKERS, CAP, BALACLAVA, ARMY_JACKET, ARMY_PANTS, ARMY_BOOTS, BERET, TSHIRT, SHIRT, SUIT_JACKET, SHORTS, TROUSERS, BOOTS, BEANIE);
    public static final RegistryObject<Item> PROPERTY_SIGN = ITEMS.register("property_sign",
        () -> new BlockItem(ModBlocks.PROPERTY_SIGN.get(), props()));
    public static final RegistryObject<Item> FUEL_PUMP = ITEMS.register("fuel_pump",
        () -> new BlockItem(ModBlocks.FUEL_PUMP.get(), props()));
    public static final RegistryObject<Item> OIL_DERRICK = ITEMS.register("oil_derrick", () -> new BlockItem(ModBlocks.OIL_DERRICK.get(), props()));
    public static final RegistryObject<Item> CASINO_TABLE = ITEMS.register("casino_table", () -> new BlockItem(ModBlocks.CASINO_TABLE.get(), props()));
    public static final RegistryObject<Item> CASINO_DEED = ITEMS.register("casino_deed", () -> new BlockItem(ModBlocks.CASINO_DEED.get(), props()));
    public static final RegistryObject<Item> OIL_BARREL = ITEMS.register("oil_barrel", () -> new Item(props().stacksTo(1)));
    public static final RegistryObject<Item> SEISMIC_SCANNER = ITEMS.register("seismic_scanner", () -> new SeismicScannerItem(props().stacksTo(1)));
    public static final RegistryObject<Item> GARAGE_BAY = ITEMS.register("garage_bay", () -> new BlockItem(ModBlocks.GARAGE_BAY.get(), props()));
    public static final RegistryObject<Item> PAYPHONE = ITEMS.register("payphone",
        () -> new BlockItem(ModBlocks.PAYPHONE.get(), props()));

    // Spawn eggs
    public static final RegistryObject<Item> CITIZEN_EGG = ITEMS.register("citizen_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.CITIZEN, 0xC9A27E, 0x3B5BA5, props()));
    public static final RegistryObject<Item> POLICE_DOG_EGG = ITEMS.register("police_dog_spawn_egg",
        () -> new ForgeSpawnEggItem(ModEntities.POLICE_DOG, 0x8A8A8A, 0x1C3F94, props()));

    private static java.util.Map<String, RegistryObject<Item>> registerCars() {
        java.util.Map<String, RegistryObject<Item>> m = new java.util.LinkedHashMap<>();
        for (CarDef d : Cars.all()) m.put(d.id, ITEMS.register(d.itemId, () -> new CarItem(props(), d)));
        return m;
    }

    public static Item carItem(CarDef d) { return CARS.get(d.id).get(); }

    public static final RegistryObject<Item>[] ORGANS = organs();

    @SuppressWarnings("unchecked")
    private static RegistryObject<Item>[] organs() {
        return new RegistryObject[]{ORGAN_HEART, ORGAN_LIVER, ORGAN_KIDNEY};
    }
}
