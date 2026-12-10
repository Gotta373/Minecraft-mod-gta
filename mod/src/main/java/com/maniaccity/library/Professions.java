package com.maniaccity.library;

import com.maniaccity.api.Profession;
import com.maniaccity.api.SimpleRegistry;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.entity.goal.ArrestGoal;
import com.maniaccity.entity.goal.ExtinguishFireGoal;
import com.maniaccity.entity.goal.HealInjuredGoal;
import com.maniaccity.entity.goal.InvestigateGoal;
import com.maniaccity.entity.goal.CommuteGoal;
import com.maniaccity.entity.goal.RespondToCallGoal;
import com.maniaccity.entity.goal.ScheduleGoal;
import com.maniaccity.entity.goal.SleepGoal;
import com.maniaccity.entity.goal.StayNearHomeGoal;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * === PROFESSION LIBRARY ===
 * To add a profession: copy a block below, change the id/gear/goals, and add a skin PNG
 * at assets/maniaccity/textures/entity/citizen/<id>.png (tools/gen_textures.py can draw one)
 * plus a lang key "profession.maniaccity.<id>". Villager jobs listed in fromVillager(...)
 * convert into this profession when villages are converted.
 */
public final class Professions {
    private Professions() {}

    public static final SimpleRegistry<Profession> REGISTRY = new SimpleRegistry<>("profession");

    private static ItemStack dyed(Item item, int rgb) {
        ItemStack s = new ItemStack(item);
        ((DyeableLeatherItem) item).setColor(s, rgb);
        return s;
    }

    /** Template for ordinary townsfolk: flee when hurt, wander near home. */
    private static Profession.Builder townsfolk(String path) {
        return Profession.builder(path)
            .goal(1, c -> new PanicGoal(c, 1.5D))
            .goal(3, SleepGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, () -> c.getWork() != null ? c.getWork() : c.getHome(), 0.8D, 24));
    }

    /** Template for people with a daily routine (commute, work, park, home). */
    private static Profession.Builder commuter(String path) {
        return Profession.builder(path).scheduled()
            .goal(1, c -> new PanicGoal(c, 1.5D))
            .goal(3, c -> new SleepGoal(c))
            .goal(3, com.maniaccity.entity.goal.BusinessVisitGoal::new)
            .goal(4, c -> new CommuteGoal(c))
            .goal(4, com.maniaccity.transit.LocalCommute::new)
            .goal(5, c -> new ScheduleGoal(c));
    }

    public static final Profession CIVILIAN = REGISTRY.register(
        commuter("civilian").fromVillager("none", "nitwit").build());

    private static Profession child(String id) {
        return REGISTRY.register(Profession.builder(id).scheduled()
            .goal(1, c -> new PanicGoal(c, 1.35D))
            .goal(3, SleepGoal::new).goal(5, ScheduleGoal::new).build());
    }
    public static final Profession PUPIL = child("pupil"), PRESCHOOLER = child("preschooler"), STREET_CHILD = child("street_child");
    public static final Profession EDUCATOR = REGISTRY.register(townsfolk("educator")
        .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.BOOK)).build());

    public static final Profession OFFICE_WORKER = REGISTRY.register(
        commuter("office_worker")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xF2F2F2))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x23293A))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.PAPER)).build());

    public static final Profession FARMER = REGISTRY.register(
        commuter("farmer")
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.IRON_HOE))
            .fromVillager("farmer").build());

    public static final Profession BUTCHER = REGISTRY.register(
        commuter("butcher")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xF2F2F2))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.COOKED_BEEF))
            .fromVillager("butcher").build());

    public static final Profession MECHANIC = REGISTRY.register(
        townsfolk("mechanic")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x1565C0))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x1565C0))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.IRON_PICKAXE)).build());

    public static final Profession BARTENDER = REGISTRY.register(
        townsfolk("bartender")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x7B1FA2))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.GLASS_BOTTLE)).build());

    public static final Profession JOURNALIST = REGISTRY.register(
        townsfolk("journalist")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xD7CCC8))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.WRITABLE_BOOK)).build());

    public static final Profession CROUPIER = REGISTRY.register(
        townsfolk("croupier")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x151515))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x151515))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.GOLD_NUGGET)).build());

    public static final Profession SHOPKEEPER = REGISTRY.register(
        townsfolk("shopkeeper")
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.EMERALD))
            .fromVillager("librarian", "fletcher", "leatherworker", "mason", "shepherd", "fisherman").build());

    public static final Profession POLICE = REGISTRY.register(
        Profession.builder("police")
            .health(38).attack(7).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(com.maniaccity.registry.ModItems.CAP.get(), 0x162447))
            .gear(EquipmentSlot.CHEST, () -> dyed(com.maniaccity.registry.ModItems.SHIRT.get(), 0x1C3566))
            .gear(EquipmentSlot.LEGS, () -> dyed(com.maniaccity.registry.ModItems.TROUSERS.get(), 0x121C33))
            .gear(EquipmentSlot.FEET, () -> dyed(com.maniaccity.registry.ModItems.BOOTS.get(), 0x141414))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.MAKAROV_PISTOL.get()))
            .goal(1, ArrestGoal::new)
            .responds(DispatchType.POLICE).goal(2, RespondToCallGoal::new)
            .goal(3, InvestigateGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.95D, 72))
            .fromVillager("armorer", "weaponsmith").build());

    public static final Profession DETECTIVE = REGISTRY.register(
        Profession.builder("detective")
            .health(24).skill(1.6f).law().responds(DispatchType.POLICE)
            .goal(2, RespondToCallGoal::new)
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x3B2A1A))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x5A4630))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.SPYGLASS))
            .goal(1, c -> new PanicGoal(c, 1.4D))
            .goal(2, InvestigateGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 48))
            .fromVillager("cartographer").build());

    public static final Profession FIREFIGHTER = REGISTRY.register(
        Profession.builder("firefighter")
            .health(30)
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0xC8281E))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xC8281E))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x222222))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.WATER_BUCKET))
            .responds(DispatchType.FIRE).goal(1, ExtinguishFireGoal::new)
            .goal(2, RespondToCallGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 32))
            .fromVillager("toolsmith").build());

    public static final Profession MEDIC = REGISTRY.register(
        Profession.builder("medic")
            .health(24)
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xF4F4F4))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x4FA3C7))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.GLISTERING_MELON_SLICE))
            .goal(1, HealInjuredGoal::new)
            .responds(DispatchType.MEDIC).goal(2, RespondToCallGoal::new)
            .goal(3, c -> new PanicGoal(c, 1.4D))
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 32))
            .fromVillager("cleric").build());

    public static final Profession SWAT = REGISTRY.register(
        Profession.builder("swat")
            .health(48).attack(8).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(com.maniaccity.registry.ModItems.BALACLAVA.get(), 0x10141A))
            .gear(EquipmentSlot.CHEST, () -> dyed(com.maniaccity.registry.ModItems.KEVLAR_VEST.get(), 0x141A24))
            .gear(EquipmentSlot.LEGS, () -> dyed(com.maniaccity.registry.ModItems.ARMY_PANTS.get(), 0x141A24))
            .gear(EquipmentSlot.FEET, () -> dyed(com.maniaccity.registry.ModItems.ARMY_BOOTS.get(), 0x0E0E10))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.SUBMACHINE_GUN.get()))
            .goal(1, ArrestGoal::new)
            .responds(DispatchType.POLICE).goal(2, RespondToCallGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 1.0D, 80)).build());

    public static final Profession GUARD = REGISTRY.register(
        Profession.builder("guard")
            .health(34).attack(5).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x3A3F45))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x3A3F45))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x24282C))
            .gear(EquipmentSlot.FEET, () -> dyed(Items.LEATHER_BOOTS, 0x111111))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.STICK))
            .goal(1, ArrestGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 12)).build());

    // ---- shopping mall "Galaktika": visitors, staff and guards (see world/Mall, mall/MallService) ----
    private static Profession mallVisitor(String id) {
        return REGISTRY.register(Profession.builder(id)
            .goal(1, c -> new PanicGoal(c, 1.3D))
            .goal(4, com.maniaccity.entity.goal.MallVisitGoal::new).build());
    }
    public static final Profession MALL_SHOPPER = mallVisitor("mall_shopper");
    public static final Profession MALL_WOMAN = mallVisitor("mall_woman");
    public static final Profession MALL_CHILD = mallVisitor("mall_child");

    // ---- street pedestrians: walk along the sidewalks alone, in pairs, as families (world/PedestrianService) ----
    private static Profession walker(String id) {
        return REGISTRY.register(Profession.builder(id)
            .goal(1, c -> new PanicGoal(c, 1.4D))
            .goal(4, com.maniaccity.entity.goal.PedestrianGoal::new).build());
    }
    public static final Profession WALKER = walker("walker");
    public static final Profession WALKER_WOMAN = walker("walker_woman");
    public static final Profession WALKER_CHILD = walker("walker_child");

    private static Profession mallSeller(String id, int apron, Item hand) {
        Profession.Builder b = Profession.builder(id)
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, apron))
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, apron))
            .goal(1, c -> new PanicGoal(c, 1.3D))
            .goal(4, com.maniaccity.entity.goal.MallStaffGoal::new);
        if (hand != null) b.gear(EquipmentSlot.MAINHAND, () -> new ItemStack(hand));
        return REGISTRY.register(b.build());
    }
    public static final Profession MALL_GROCER = mallSeller("mall_grocer", 0x2E9E44, null);
    public static final Profession MALL_ELECTRONICS = mallSeller("mall_electronics", 0x1E5AA8, null);
    public static final Profession MALL_JEWELLER = mallSeller("mall_jeweller", 0x1A1A1A, Items.GOLD_NUGGET);
    public static final Profession MALL_TOYS = mallSeller("mall_toys", 0xE84AA8, null);
    public static final Profession MALL_SWEETS = mallSeller("mall_sweets", 0xF5A3C7, null);
    public static final Profession MALL_PIZZA = mallSeller("mall_pizza", 0xD93A1E, null);
    public static final Profession MALL_CHICKEN = mallSeller("mall_chicken", 0xC81E1E, null);
    public static final Profession MALL_SHAWARMA = mallSeller("mall_shawarma", 0xF2C230, null);
    public static final Profession MALL_COFFEE = mallSeller("mall_coffee", 0x5A3A22, null);
    public static final Profession MALL_CHEAP_CLOTHES = mallSeller("mall_cheap_clothes", 0xF08A1E, null);
    public static final Profession MALL_SPORTS = mallSeller("mall_sports", 0x2FBF5A, null);
    public static final Profession MALL_BOUTIQUE = mallSeller("mall_boutique", 0x111111, null);
    public static final Profession MALL_CINEMA = mallSeller("mall_cinema", 0x7A3AD9, null);

    public static final Profession MALL_GUARD = REGISTRY.register(
        Profession.builder("mall_guard")
            .health(34).attack(5).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x15151A))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x15151A))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x24282C))
            .gear(EquipmentSlot.FEET, () -> dyed(Items.LEATHER_BOOTS, 0x111111))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.STICK))
            .goal(1, ArrestGoal::new)
            .goal(4, com.maniaccity.entity.goal.MallStaffGoal::new).build());

    /** A police officer posted in the mall: police uniform, baton in hand, walks the rounds and arrests wanted players. */
    public static final Profession MALL_POLICE = REGISTRY.register(
        Profession.builder("mall_police")
            .health(38).attack(7).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(com.maniaccity.registry.ModItems.CAP.get(), 0x162447))
            .gear(EquipmentSlot.CHEST, () -> dyed(com.maniaccity.registry.ModItems.SHIRT.get(), 0x1C3566))
            .gear(EquipmentSlot.LEGS, () -> dyed(com.maniaccity.registry.ModItems.TROUSERS.get(), 0x121C33))
            .gear(EquipmentSlot.FEET, () -> dyed(com.maniaccity.registry.ModItems.BOOTS.get(), 0x141414))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.POLICE_BATON.get()))
            .goal(1, ArrestGoal::new)
            .goal(4, com.maniaccity.entity.goal.MallStaffGoal::new).build());

    public static final Profession JUDGE = REGISTRY.register(
        townsfolk("judge")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x15151A))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.BOOK)).build());

    public static final Profession LAWYER = REGISTRY.register(
        townsfolk("lawyer")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x2B2F3A))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.WRITABLE_BOOK)).build());

    public static final Profession PROSECUTOR = REGISTRY.register(
        townsfolk("prosecutor")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x5A1F2A))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.PAPER)).build());

    // --- phase 3: celebrities and sellers ---
    public static final Profession BLOGGER = REGISTRY.register(
        townsfolk("blogger").famous()
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x111111))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xFF2DAA))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x00E5FF))
            .gear(EquipmentSlot.FEET, () -> dyed(Items.LEATHER_BOOTS, 0xFFD700))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.PHONE.get())).build());

    public static final Profession FOOD_SELLER = REGISTRY.register(
        townsfolk("food_seller")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xF4F4F4))
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0xF4F4F4))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.BREAD)).build());

    public static final Profession CLOTHES_SELLER = REGISTRY.register(
        townsfolk("clothes_seller")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xB06AE0))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.SHEARS)).build());

    public static final Profession CAR_DEALER = REGISTRY.register(
        townsfolk("car_dealer")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x202A44))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x202A44))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.CLOCK)).build());

    public static final Profession GUN_DEALER = REGISTRY.register(
        townsfolk("gun_dealer")
            .gear(EquipmentSlot.CHEST, () -> dyed(com.maniaccity.registry.ModItems.ARMY_JACKET.get(), 0x3A3F2B))
            .gear(EquipmentSlot.LEGS, () -> dyed(com.maniaccity.registry.ModItems.ARMY_PANTS.get(), 0x2C3022))
            .gear(EquipmentSlot.FEET, () -> dyed(com.maniaccity.registry.ModItems.ARMY_BOOTS.get(), 0x181818))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.MAKAROV_PISTOL.get())).build());

    // --- phase 11: the poor, the criminals and the rulers ---
    public static final Profession BUM = REGISTRY.register(
        townsfolk("bum")
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x5A4A3A))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x3A3A33))
            .goal(5, c -> new com.maniaccity.entity.goal.BegGoal(c))
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.7D, 22)).build());

    public static final Profession BANDIT = REGISTRY.register(
        Profession.builder("bandit")
            .health(28).attack(5)
            .gear(EquipmentSlot.HEAD, () -> dyed(com.maniaccity.registry.ModItems.BALACLAVA.get(), 0x18181C))
            .gear(EquipmentSlot.CHEST, () -> dyed(com.maniaccity.registry.ModItems.LEATHER_JACKET.get(), 0x1E1B1A))
            .gear(EquipmentSlot.LEGS, () -> dyed(com.maniaccity.registry.ModItems.JEANS.get(), 0x1A2230))
            .gear(EquipmentSlot.FEET, () -> dyed(com.maniaccity.registry.ModItems.BOOTS.get(), 0x141414))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(com.maniaccity.registry.ModItems.MAKAROV_PISTOL.get()))
            .goal(1, c -> new PanicGoal(c, 1.4D))
            .goal(2, c -> new com.maniaccity.entity.goal.RobGoal(c))
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 26)).build());

    public static final Profession WORKER = REGISTRY.register(
        commuter("worker")
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0xBDBDBD))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x37474F))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x263238))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.IRON_SHOVEL)).build());

    public static final Profession MAYOR = REGISTRY.register(
        townsfolk("mayor").famous()
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x1F2A44))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x1F2A44))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.PAPER)).build());

    public static final Profession PRESIDENT = REGISTRY.register(
        townsfolk("president").famous()
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x15151A))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x15151A))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.BOOK)).build());

    public static final Profession KING = REGISTRY.register(
        townsfolk("king").famous()
            .gear(EquipmentSlot.HEAD, () -> new ItemStack(Items.GOLDEN_HELMET))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x6A1B9A))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0xF4F4F4))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.GOLDEN_SWORD)).build());

    public static final Profession LEADER = REGISTRY.register(
        townsfolk("leader").famous()
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x2B2F33))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x3A3F45))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x24282C))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.STICK)).build());

    public static Profession ruler(com.maniaccity.world.CityProfile.Regime r) {
        return switch (r) { case DEMOCRACY -> MAYOR; case REPUBLIC -> PRESIDENT; case MONARCHY -> KING; case DICTATORSHIP -> LEADER; case ANARCHY -> BANDIT; };
    }

    // --- phase 10: army and builders ---
    public static final Profession SOLDIER = REGISTRY.register(
        Profession.builder("soldier")
            .health(40).attack(6).law()
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x3E4A2A))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x4B5320))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x3E4A2A))
            .gear(EquipmentSlot.FEET, () -> dyed(Items.LEATHER_BOOTS, 0x1A1A14))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.IRON_SWORD))
            .goal(1, ArrestGoal::new)
            .goal(6, c -> new StayNearHomeGoal(c, c::getHome, 0.9D, 14)).build());

    public static final Profession RECRUITER = REGISTRY.register(
        townsfolk("recruiter")
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x6B7A3A))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x4B5320))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.WRITABLE_BOOK)).build());

    public static final Profession BUILDER = REGISTRY.register(
        commuter("builder")
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0xF1C40F))
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0xE67E22))
            .gear(EquipmentSlot.LEGS, () -> dyed(Items.LEATHER_LEGGINGS, 0x3A3A48))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.IRON_AXE)).build());

    // --- New professions for more lively world ---
    public static final Profession ELDERLY = REGISTRY.register(
        townsfolk("elderly")
            .health(14).attack(1.0) // Elderly people have less health and weaker attacks
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.STICK)) // Walking stick
            .goal(1, c -> new PanicGoal(c, 0.8D)) // Slower panic speed
            .goal(6, c -> new com.maniaccity.entity.goal.StayNearHomeGoal(c, c::getHome, 0.6D, 8)) // Stay closer to home
            .build());

    public static final Profession DRUG_ADDICT = REGISTRY.register(
        townsfolk("drug_addict")
            .health(16).attack(2.5)
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x2C3E50)) // Dark, dirty clothes
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.GLASS_BOTTLE))
            .goal(1, c -> new PanicGoal(c, 1.8D)) // Erratic, fast movements when panicked
            .goal(5, c -> new WaterAvoidingRandomStrollGoal(c, 0.6D, 0.001F)) // More random wandering
            .build());

    public static final Profession STONER = REGISTRY.register(
        townsfolk("stoner")
            .health(20).attack(1.5)
            .gear(EquipmentSlot.HEAD, () -> dyed(Items.LEATHER_HELMET, 0x27AE60)) // Green tint
            .gear(EquipmentSlot.CHEST, () -> dyed(Items.LEATHER_CHESTPLATE, 0x2ECC71))
            .gear(EquipmentSlot.MAINHAND, () -> new ItemStack(Items.BREAD))
            .goal(1, c -> new PanicGoal(c, 1.2D))
            .goal(5, c -> new LookAtPlayerGoal(c, Player.class, 12.0F)) // Stares at players
            .goal(6, c -> new RandomLookAroundGoal(c)) // Looks around slowly
            .build());

    /** Maps a vanilla villager profession path (e.g. "armorer") to a citizen profession. */
    public static Profession fromVillager(String path) {
        for (Profession p : REGISTRY.all()) {
            if (p.villagerSources().contains(path)) return p;
        }
        return CIVILIAN;
    }

    public static void bootstrap() {}
}
