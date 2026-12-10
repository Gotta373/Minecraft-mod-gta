package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.world.CityPiece;
import com.maniaccity.world.CityStructure;
import com.maniaccity.world.VillagePiece;
import com.maniaccity.world.VillageStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModStructures {
    private ModStructures() {}

    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ManiacCity.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ManiacCity.MODID);

    public static final RegistryObject<StructureType<CityStructure>> CITY_TYPE = STRUCTURE_TYPES.register("city", () -> () -> CityStructure.CODEC);
    public static final RegistryObject<StructurePieceType> CITY_PIECE = PIECES.register("city",
        () -> (StructurePieceType.ContextlessType) CityPiece::new);

    public static final RegistryObject<StructureType<VillageStructure>> VILLAGE_TYPE = STRUCTURE_TYPES.register("village", () -> () -> VillageStructure.CODEC);
    public static final RegistryObject<StructurePieceType> VILLAGE_PIECE = PIECES.register("village",
        () -> (StructurePieceType.ContextlessType) VillagePiece::new);
}
