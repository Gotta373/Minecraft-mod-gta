package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.block.BusinessTerminalBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ManiacCity.MODID);

    public static final RegistryObject<BlockEntityType<BusinessTerminalBlockEntity>> BUSINESS_TERMINAL =
        BLOCK_ENTITIES.register("business_terminal", () ->
            BlockEntityType.Builder.of(BusinessTerminalBlockEntity::new, ModBlocks.BUSINESS_TERMINAL.get()).build(null));
}
