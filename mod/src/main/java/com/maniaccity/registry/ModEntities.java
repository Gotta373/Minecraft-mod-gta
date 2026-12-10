package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.CorpseEntity;
import com.maniaccity.entity.PoliceDogEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    private ModEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ManiacCity.MODID);
    public static final RegistryObject<EntityType<com.maniaccity.market.MarketTrader>> MARKET_TRADER=ENTITIES.register("market_trader",()->
        EntityType.Builder.<com.maniaccity.market.MarketTrader>of(com.maniaccity.market.MarketTrader::new,MobCategory.MISC)
            .sized(.6f,1.85f).clientTrackingRange(8).build("market_trader"));

    public static final RegistryObject<EntityType<CitizenEntity>> CITIZEN = ENTITIES.register("citizen", () ->
        EntityType.Builder.<CitizenEntity>of(CitizenEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.95F).clientTrackingRange(10).build("citizen"));

    public static final RegistryObject<EntityType<PoliceDogEntity>> POLICE_DOG = ENTITIES.register("police_dog", () ->
        EntityType.Builder.<PoliceDogEntity>of(PoliceDogEntity::new, MobCategory.MISC)
            .sized(0.6F, 0.85F).clientTrackingRange(10).build("police_dog"));

    public static final RegistryObject<EntityType<CorpseEntity>> CORPSE = ENTITIES.register("corpse", () ->
        EntityType.Builder.<CorpseEntity>of(CorpseEntity::new, MobCategory.MISC)
            .sized(1.7F, 0.35F).clientTrackingRange(8).updateInterval(20).build("corpse"));

    public static final RegistryObject<EntityType<CarEntity>> CAR = ENTITIES.register("car", () ->
        EntityType.Builder.<CarEntity>of(CarEntity::new, MobCategory.MISC)
            .sized(2.2F, 1.5F).clientTrackingRange(10).updateInterval(2).build("car"));
    public static final RegistryObject<EntityType<com.maniaccity.transit.BusEntity>> BUS = ENTITIES.register("bus", () ->
        EntityType.Builder.<com.maniaccity.transit.BusEntity>of(com.maniaccity.transit.BusEntity::new,MobCategory.MISC)
            .sized(2.5f,2.85f).clientTrackingRange(12).updateInterval(2).build("bus"));

    public static final RegistryObject<EntityType<com.maniaccity.entity.GrenadeEntity>> GRENADE = ENTITIES.register("grenade", () ->
        EntityType.Builder.<com.maniaccity.entity.GrenadeEntity>of(com.maniaccity.entity.GrenadeEntity::new, MobCategory.MISC)
            .sized(0.28F, 0.28F).clientTrackingRange(6).updateInterval(2).build("grenade"));

    public static final RegistryObject<EntityType<com.maniaccity.entity.WallArtEntity>> WALL_ART = ENTITIES.register("wall_art", () ->
        EntityType.Builder.<com.maniaccity.entity.WallArtEntity>of(com.maniaccity.entity.WallArtEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F).clientTrackingRange(14).updateInterval(40).build("wall_art"));

    /** Invisible seat used by sofas, chairs, toilets (furniture pack). */
    public static final RegistryObject<EntityType<com.maniaccity.furniture.SeatEntity>> SEAT = ENTITIES.register("seat", () ->
        EntityType.Builder.<com.maniaccity.furniture.SeatEntity>of(com.maniaccity.furniture.SeatEntity::new, MobCategory.MISC)
            .sized(0.01F, 0.01F).clientTrackingRange(8).updateInterval(20).noSave().build("seat"));

    @Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Attributes {
        private Attributes() {}

        @SubscribeEvent
        public static void onAttributes(EntityAttributeCreationEvent event) {
            event.put(CITIZEN.get(), CitizenEntity.createAttributes().build());
            event.put(MARKET_TRADER.get(),com.maniaccity.market.MarketTrader.attributes().build());
            event.put(POLICE_DOG.get(), PoliceDogEntity.createAttributes().build());
            event.put(CAR.get(), CarEntity.createAttributes().build());
        }
    }
}
