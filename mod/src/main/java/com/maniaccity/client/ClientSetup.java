package com.maniaccity.client;

import com.maniaccity.ManiacCity;
import com.maniaccity.registry.ModEntities;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ManiacCity.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CITIZEN.get(), CitizenRenderer::new);
        event.registerEntityRenderer(ModEntities.MARKET_TRADER.get(),MarketTraderRenderer::new);
        event.registerEntityRenderer(ModEntities.CORPSE.get(), CorpseRenderer::new);
        event.registerEntityRenderer(ModEntities.POLICE_DOG.get(), WolfRenderer::new);
        event.registerEntityRenderer(ModEntities.CAR.get(), CarRenderer::new);
        event.registerEntityRenderer(ModEntities.BUS.get(), BusRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.WALL_ART.get(), WallArtRenderer::new);
    }

    @SubscribeEvent
    public static void noteModels(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e){
        e.enqueueWork(()->com.maniaccity.registry.ModItems.NOTES.forEach(entry->
            net.minecraft.client.renderer.item.ItemProperties.register(entry.get(),new net.minecraft.resources.ResourceLocation("maniaccity","print"),
                (stack,level,entity,seed)->com.maniaccity.item.BanknoteItem.suspect(stack)?1:0)));
    }
    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ClothingModels.OUTER, ClothingModels::outer);
        event.registerLayerDefinition(ClothingModels.INNER, ClothingModels::inner);
        event.registerLayerDefinition(ClothingModels.CAP, ClothingModels::cap);
        event.registerLayerDefinition(ClothingModels.BEANIE, ClothingModels::beanie);
        event.registerLayerDefinition(ClothingModels.BERET, ClothingModels::beret);
        event.registerLayerDefinition(ClothingModels.HOODIE, ClothingModels::hoodie);
        event.registerLayerDefinition(ClothingModels.JACKET, ClothingModels::jacket);
        event.registerLayerDefinition(ClothingModels.BOOTS, ClothingModels::boots);
    }

    /** Garments are tinted with their dye colour (layer 0 of the item model); layer 1 is the untinted overlay. */
    @SubscribeEvent
    public static void onItemColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        for (net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> o : com.maniaccity.registry.ModItems.GARMENTS) {
            event.register((stack, tint) -> tint == 0 && stack.getItem() instanceof net.minecraft.world.item.DyeableLeatherItem d
                ? d.getColor(stack) : 0xFFFFFFFF, o.get());
        }
    }
}
