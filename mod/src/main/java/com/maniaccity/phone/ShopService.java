package com.maniaccity.phone;

import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.item.CarItem;
import com.maniaccity.library.Professions;
import com.maniaccity.library.Shops;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import com.maniaccity.util.ItemHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Opening a seller's screen and handling purchases. */
public final class ShopService {
    private ShopService() {}

    public static boolean canTrade(CitizenEntity c) {
        return c.isAlive() && (isGrandpa(c) || Shops.isSeller(c.getProfession().id()));
    }

    private static boolean isGrandpa(CitizenEntity c) {
        return c.getProfession() == Professions.MECHANIC && c.getPersistentData().getBoolean("VillageMechanic");
    }

    /** What this vendor offers right now. A car dealer in a poor city has no expensive cars (the list is a prefix, so indices stay valid). */
    private static List<Shops.Offer> visibleOffers(CitizenEntity vendor) {
        if (isGrandpa(vendor)) {
            var car = com.maniaccity.car.Cars.byId(com.maniaccity.car.Cars.SCRAP);
            return List.of(new Shops.Offer(() -> new ItemStack(com.maniaccity.registry.ModItems.carItem(car)), car.price));
        }
        List<Shops.Offer> offers = Shops.offersFor(vendor.getProfession().id());
        if (offers == null || !vendor.getProfession().id().equals(com.maniaccity.library.Professions.CAR_DEALER.id())) return offers;
        int tier = 1;
        if (vendor.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            com.maniaccity.data.CityData data = com.maniaccity.data.CityData.get(sl.getServer());
            int idx = data.nearestCity(com.maniaccity.util.Levels.dimOf(sl), vendor.position(), 300.0D);
            if (idx >= 0) tier = com.maniaccity.world.CityProfile.of(data.cities.get(idx)).tier;
        }
        return dealerOffers(tier);
    }

    private static List<Shops.Offer> dealerOffers(int tier) {
        List<Shops.Offer> offers = Shops.offersFor(Professions.CAR_DEALER.id());
        return offers.subList(0, Math.min(offers.size(), com.maniaccity.car.Cars.dealerCount(tier)));
    }

    public static void openShowroom(ServerPlayer p, CarEntity car) {
        if (car.showroomTier() < 0) return;
        Shops.bootstrap();
        sendCatalog(p, car.getId(), Professions.CAR_DEALER.translationKey(), "", dealerOffers(car.showroomTier()), true, car.getModel().id);
    }

    public static void open(ServerPlayer p, CitizenEntity vendor) {
        Shops.bootstrap();
        List<Shops.Offer> offers = visibleOffers(vendor);
        if (offers == null) return;
        sendCatalog(p, vendor.getId(), vendor.getProfession().translationKey(), vendor.getBaseName(), offers,
            vendor.getProfession() == Professions.CAR_DEALER, "");
    }

    private static void sendCatalog(ServerPlayer p, int vendor, String title, String name, List<Shops.Offer> offers, boolean dealer, String focus) {
        CompoundTag t = new CompoundTag();
        t.putInt("vendor", vendor);
        t.putString("title", title);
        t.putString("name", name);
        t.putString("focus", focus);
        Economy.writeBalance(p,t);
        ListTag list = new ListTag();
        for (Shops.Offer o : offers) {
            CompoundTag e = new CompoundTag();
            e.put("item", o.stack().get().save(new CompoundTag()));
            e.putInt("price", o.price());
            list.add(e);
        }
        t.put("offers", list);
        Net.send(p, dealer ? "dealer" : "shop", t);
    }

    public static void buy(ServerPlayer p, int vendorId, int index) {
        Shops.bootstrap();
        Entity e = p.level().getEntity(vendorId);
        if (e == null || !e.isAlive() || e.distanceToSqr(p) > 100.0D) return;
        List<Shops.Offer> offers;
        if (e instanceof CitizenEntity c && canTrade(c)) offers = visibleOffers(c);
        else if (e instanceof CarEntity car && car.showroomTier() >= 0) offers = dealerOffers(car.showroomTier());
        else return;
        if (offers == null || index < 0 || index >= offers.size()) return;
        Shops.Offer o = offers.get(index);
        ItemStack stack = o.stack().get();
        Component name = stack.getHoverName();
        boolean dealer = stack.getItem() instanceof CarItem;
        if (dealer && p.getInventory().getFreeSlot() < 0) {
            receipt(p, "dealer.maniaccity.full", name, o.price());
            return;
        }
        if (!Economy.take(p, o.price())) {
            if (dealer) receipt(p, "msg.maniaccity.no_money", name, o.price());
            return;
        }
        ItemHelper.give(p, stack);
        p.displayClientMessage(Component.translatable("msg.maniaccity.bought", name, o.price()), true);
        if (dealer) receipt(p, "msg.maniaccity.bought", name, o.price());
    }

    private static void receipt(ServerPlayer p, String key, Component name, int price) {
        CompoundTag t = new CompoundTag();
        t.putString("key", key);
        t.putString("model", Component.Serializer.toJson(name));
        t.putInt("price", price);
        Economy.writeBalance(p,t);
        Net.send(p, "dealer_receipt", t);
    }

    // ---- shop windows: the whole range of one kind, bought straight from the glass ----

    private static boolean isGunShopCase(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        if (level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE)) return true;
        return !level.getEntitiesOfClass(CitizenEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(10.0D),
            c -> c.isAlive() && c.getProfession() == com.maniaccity.library.Professions.GUN_DEALER).isEmpty();
    }

    public static void openCase(ServerPlayer p, net.minecraft.core.BlockPos pos, int kind) {
        Shops.bootstrap();
        boolean gunShop = isGunShopCase(p.level(), pos);
        List<Shops.Offer> offers = gunShop ? Shops.offersFor(com.maniaccity.library.Professions.GUN_DEALER.id()) : Shops.caseOffers(kind);
        if (offers == null) return;
        CompoundTag t = new CompoundTag();
        t.putInt("vendor", -1);
        t.putLong("pos", pos.asLong());
        t.putString("title", gunShop ? "shop.maniaccity.gun_dealer" : "shop.maniaccity.case." + Math.max(0, Math.min(3, kind)));
        t.putString("name", "");
        ListTag list = new ListTag();
        for (Shops.Offer o : offers) {
            CompoundTag e = new CompoundTag();
            e.put("item", o.stack().get().save(new CompoundTag()));
            e.putInt("price", o.price());
            list.add(e);
        }
        t.put("offers", list);
        Net.send(p, "shop", t);
    }

    public static void buyCase(ServerPlayer p, net.minecraft.core.BlockPos pos, int index) {
        if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 100.0D) return;
        net.minecraft.world.level.block.state.BlockState st = p.level().getBlockState(pos);
        if (!(st.getBlock() instanceof com.maniaccity.block.DisplayCaseBlock) || st.getValue(com.maniaccity.block.DisplayCaseBlock.LOOTED)) return;
        Shops.bootstrap();
        boolean gunShop = isGunShopCase(p.level(), pos);
        List<Shops.Offer> offers = gunShop ? Shops.offersFor(com.maniaccity.library.Professions.GUN_DEALER.id())
            : Shops.caseOffers(st.getValue(com.maniaccity.block.DisplayCaseBlock.KIND));
        if (offers == null) return;
        if (index < 0 || index >= offers.size()) return;
        Shops.Offer o = offers.get(index);
        if (!Economy.take(p, o.price())) return;
        ItemHelper.give(p, o.stack().get());
        p.displayClientMessage(Component.translatable("msg.maniaccity.bought", o.stack().get().getHoverName(), o.price()), true);
    }
}
