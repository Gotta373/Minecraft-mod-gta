package com.maniaccity.phone;

import com.maniaccity.furniture.ModFurniture;
import com.maniaccity.library.Professions;
import com.maniaccity.library.Shops;
import com.maniaccity.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * === ONLINE MARKETS ===
 * The shopping apps of the phone. An order is paid at once and arrives by courier after a delay
 * (see DeliveryMechanic). Stores: food delivery, online fashion, the daily-deals bazaar, home and furniture.
 */
public final class Market {
    private Market() {}

    /** delay in seconds until the courier arrives, fee in dollars on top of the price. */
    public record Store(String id, int delay, int fee) {}

    public record Offer(ItemStack stack, int price, int sale) {}

    public static final List<Store> STORES = List.of(
        new Store("eats", 20, 3), new Store("fashion", 60, 5), new Store("bazaar", 90, 5), new Store("home", 60, 8));

    public static Store store(String id) {
        for (Store s : STORES) if (s.id().equals(id)) return s;
        return null;
    }

    /** The offers of a store for a given in-game day (the bazaar changes every day). */
    public static List<Offer> offers(String storeId, int day) {
        Shops.bootstrap();
        List<Offer> out = new ArrayList<>();
        switch (storeId) {
            case "eats" -> {
                add(out, Shops.offersFor(Professions.FOOD_SELLER.id()), 0);
                add(out, Shops.offersFor(Professions.BARTENDER.id()), 0);
                out.removeIf(offer -> offer.stack().getItem() instanceof com.maniaccity.item.AlcoholItem);
            }
            case "fashion" -> add(out, Shops.offersFor(Professions.CLOTHES_SELLER.id()), 0);
            case "bazaar" -> {
                List<Shops.Offer> pool = new ArrayList<>();
                pool.addAll(Shops.offersFor(Professions.SHOPKEEPER.id()));
                pool.addAll(Shops.caseOffers(2));
                pool.addAll(Shops.caseOffers(3));
                pool.add(new Shops.Offer(() -> new ItemStack(ModItems.CELL_TOWER.get()), 300));
                Random r = new Random(day * 7919L + 13L);
                List<Shops.Offer> picked = new ArrayList<>(pool);
                java.util.Collections.shuffle(picked, r);
                for (Shops.Offer o : picked.subList(0, Math.min(10, picked.size()))) {
                    int sale = 10 + r.nextInt(31);
                    out.add(new Offer(o.stack().get(), Math.max(1, o.price() * (100 - sale) / 100), sale));
                }
                // the cell tower is always on the shelf, at full price
                if (out.stream().noneMatch(o -> o.stack().getItem() == ModItems.CELL_TOWER.get())) {
                    out.add(new Offer(new ItemStack(ModItems.CELL_TOWER.get()), 300, 0));
                }
            }
            case "home" -> {
                for (RegistryObject<Item> it : ModFurniture.ALL_ITEMS) {
                    out.add(new Offer(new ItemStack(it.get()), furniturePrice(it.getId().getPath()), 0));
                }
            }
            default -> {}
        }
        return out;
    }

    private static void add(List<Offer> out, List<Shops.Offer> from, int sale) {
        if (from == null) return;
        for (Shops.Offer o : from) out.add(new Offer(o.stack().get(), o.price(), sale));
    }

    private static int furniturePrice(String id) {
        String[][] table = {
            {"tv_wall", "190"}, {"tv_stand", "45"}, {"tv", "130"}, {"computer", "180"}, {"air_conditioner", "120"},
            {"sofa", "120"}, {"armchair", "70"}, {"bed", "150"}, {"bathtub", "140"}, {"fridge", "160"}, {"stove", "90"},
            {"kitchen_counter", "40"}, {"kitchen_sink", "55"}, {"upper_cabinet", "35"}, {"microwave", "45"},
            {"washing_machine", "110"}, {"wardrobe", "90"}, {"bookshelf", "55"}, {"desk", "60"}, {"floor_lamp", "35"},
            {"ceiling_lamp", "25"}, {"table_lamp", "20"}, {"curtain", "18"}, {"toilet", "65"}, {"bathroom_sink", "50"},
            {"wall_mirror", "30"}, {"plant", "15"}, {"dining_table", "70"}, {"dining_chair", "25"}, {"coffee_table", "35"},
            {"nightstand", "30"}, {"office_chair", "45"}, {"bar_stool", "25"}, {"radiator", "40"}};
        for (String[] e : table) if (id.startsWith(e[0])) return Integer.parseInt(e[1]);
        return 40;
    }
}
