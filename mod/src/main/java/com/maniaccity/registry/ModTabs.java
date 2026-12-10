package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.api.BusinessType;
import com.maniaccity.item.BusinessLicenseItem;
import com.maniaccity.library.Businesses;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModTabs {
    private ModTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ManiacCity.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.maniaccity"))
            .icon(() -> new ItemStack(ModItems.CLEAVER.get()))
            .displayItems((params, out) -> {
                out.accept(ModItems.CITIZEN_EGG.get());
                out.accept(ModItems.POLICE_DOG_EGG.get());
                out.accept(ModItems.SCALPEL.get());
                out.accept(ModItems.CLEAVER.get());
                out.accept(ModItems.SCRUB_BRUSH.get());
                out.accept(ModItems.BUTCHER_BAG.get());
                out.accept(ModItems.SEALED_BAG.get());
                out.accept(ModItems.BUSINESS_TERMINAL.get());
                ModItems.NOTES.forEach(n->out.accept(n.get()));
                out.accept(ModItems.FUEL_CAN.get());
                out.accept(ModItems.ATM.get());
                out.accept(ModItems.PHONE_CRACKED.get());
                out.accept(ModItems.PHONE_BUTTON.get());
                out.accept(ModItems.PHONE.get());
                out.accept(ModItems.PAYPHONE.get());
                out.accept(ModItems.PROPERTY_SIGN.get());
                out.accept(ModItems.FUEL_PUMP.get());
                out.accept(ModItems.OIL_DERRICK.get());
                out.accept(ModItems.OIL_BARREL.get());
                out.accept(ModItems.SEISMIC_SCANNER.get());
                out.accept(ModItems.CASINO_TABLE.get());
                out.accept(ModItems.CASINO_DEED.get());
                out.accept(ModItems.GARAGE_BAY.get());
                out.accept(ModItems.LOCKPICK.get());
                out.accept(ModItems.ROPE.get());
                out.accept(ModItems.ARMY_JACKET.get());
                out.accept(ModItems.ARMY_PANTS.get());
                out.accept(ModItems.ARMY_BOOTS.get());
                out.accept(ModItems.BERET.get());
                out.accept(ModItems.GANG_FLAG.get());
                out.accept(ModItems.MAYOR_DESK.get());
                out.accept(ModItems.CANTEEN_COUNTER.get());
                out.accept(ModItems.PEPPER_SPRAY.get());
                out.accept(ModItems.MAKAROV_PISTOL.get());
                out.accept(ModItems.SAWED_OFF.get());
                out.accept(ModItems.SUBMACHINE_GUN.get());
                out.accept(ModItems.FLAMETHROWER.get());
                out.accept(ModItems.POLICE_BATON.get());
                for (var f : ModItems.MALL_FOODS) out.accept(f.get());
                ModItems.ALCOHOL_DRINKS.forEach(drink -> out.accept(drink.get()));
                out.accept(ModItems.EMPTY_DRINK_CAN.get());
                out.accept(ModItems.SHOPPING_CART.get());
                out.accept(ModItems.FLAME_CAN_SMALL.get());
                out.accept(ModItems.FLAME_CAN_MEDIUM.get());
                out.accept(ModItems.FLAME_CAN_LARGE.get());
                out.accept(ModItems.PISTOL_AMMO.get());
                out.accept(ModItems.KEVLAR_VEST.get());
                out.accept(ModItems.GRENADE.get());
                out.accept(ModItems.PHONE_SMART.get());
                out.accept(ModItems.PHONE_PRO.get());
                out.accept(ModItems.PHONE_GOLD.get());
                out.accept(ModItems.DISPLAY_CASE.get());
                out.accept(ModItems.CELL_TOWER.get());
                out.accept(ModItems.VOTING_BOOTH.get());
                out.accept(ModItems.HOODIE.get());
                out.accept(ModItems.LEATHER_JACKET.get());
                out.accept(ModItems.TRACKSUIT.get());
                out.accept(ModItems.JEANS.get());
                out.accept(ModItems.SNEAKERS.get());
                out.accept(ModItems.CAP.get());
                out.accept(ModItems.BALACLAVA.get());
                out.accept(ModItems.TSHIRT.get());
                out.accept(ModItems.SHIRT.get());
                out.accept(ModItems.SUIT_JACKET.get());
                out.accept(ModItems.SHORTS.get());
                out.accept(ModItems.TROUSERS.get());
                out.accept(ModItems.BOOTS.get());
                out.accept(ModItems.BEANIE.get());
                out.accept(com.maniaccity.item.GuideBook.create());
                for (com.maniaccity.car.CarDef d : com.maniaccity.car.Cars.all()) out.accept(ModItems.carItem(d));
                for (BusinessType t : Businesses.REGISTRY.all()) out.accept(BusinessLicenseItem.of(t));
            })
            .build());
}
