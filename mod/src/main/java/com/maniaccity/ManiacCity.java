package com.maniaccity;

import com.maniaccity.api.Mechanic;
import com.maniaccity.library.Businesses;
import com.maniaccity.library.DisposalMethods;
import com.maniaccity.library.EvidenceTypes;
import com.maniaccity.library.Mechanics;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModBlockEntities;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.registry.ModItems;
import com.maniaccity.registry.ModStructures;
import com.maniaccity.registry.ModTabs;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

@Mod(ManiacCity.MODID)
public class ManiacCity {
    public static final String MODID = "maniaccity";
    public static final Logger LOGGER = LogUtils.getLogger();
    private final java.util.Map<net.minecraft.resources.ResourceLocation, Long> lastErrorTick = new java.util.HashMap<>();

    public ManiacCity() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        com.maniaccity.registry.ModEffects.EFFECTS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModTabs.TABS.register(bus);
        ModStructures.STRUCTURE_TYPES.register(bus);
        ModStructures.PIECES.register(bus);
        com.maniaccity.furniture.ModFurniture.register(bus);

        // Every step is isolated: one broken part is logged loudly but does not stop Minecraft from starting.
        step("network", com.maniaccity.net.Net::init);
        // Library bootstrap: loading these classes runs their static registrations.
        step("evidence", EvidenceTypes::bootstrap);
        step("professions", Professions::bootstrap);
        step("jobs", com.maniaccity.library.Jobs::bootstrap);
        step("businesses", Businesses::bootstrap);
        step("disposal", DisposalMethods::bootstrap);
        step("mechanics", Mechanics::bootstrap);
        LOGGER.info("[ManiacCity] constructor finished (version {})",
            net.minecraftforge.fml.ModLoadingContext.get().getActiveContainer().getModInfo().getVersion());

        MinecraftForge.EVENT_BUS.register(this);
    }

    private static void step(String name, Runnable r) {
        try {
            r.run();
            LOGGER.info("[ManiacCity] {} ok", name);
        } catch (Throwable t) {
            LOGGER.error("[ManiacCity] {} FAILED, the mod runs without it", name, t);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        long now = server.overworld().getGameTime();
        for (Mechanic m : Mechanics.REGISTRY.all()) {
            try {
                m.onServerTick(server, now);
            } catch (Throwable t) {
                Long prev = lastErrorTick.get(m.id());
                if (prev == null || now - prev >= 1200L || now < prev) {
                    lastErrorTick.put(m.id(), now);
                    LOGGER.error("[ManiacCity] mechanic {} tick failed", m.id(), t);
                }
            }
        }
    }
}
