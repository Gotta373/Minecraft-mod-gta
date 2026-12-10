package com.maniaccity.furniture;

import com.maniaccity.ManiacCity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Регистрация всей мебели. Файл сгенерирован tools/gen_java.ps1 из furniture_list.json. */
public final class ModFurniture {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ManiacCity.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ManiacCity.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ManiacCity.MODID);
    public static final List<RegistryObject<Item>> ALL_ITEMS = new ArrayList<>();

    private ModFurniture() {}

    private static BlockBehaviour.Properties props(SoundType sound, int light, boolean onlyWhenLit) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(sound).noOcclusion();
        if (light > 0) p = p.lightLevel(s -> !onlyWhenLit || (s.hasProperty(TvBlock.LIT) && s.getValue(TvBlock.LIT)) ? light : 0);
        return p;
    }

    private static RegistryObject<Block> reg(String name, Supplier<Block> block) {
        RegistryObject<Block> b = BLOCKS.register(name, block);
        ALL_ITEMS.add(ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        return b;
    }

    public static final RegistryObject<Block> SOFA_GRAY = reg("sofa_gray", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_BEIGE = reg("sofa_beige", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_NAVY = reg("sofa_navy", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_RED = reg("sofa_red", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_GREEN = reg("sofa_green", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_BLACK_LEATHER = reg("sofa_black_leather", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> SOFA_BROWN_LEATHER = reg("sofa_brown_leather", () -> new SofaBlock(props(SoundType.WOOL, 0, false), new double[]{0, 0, 0, 16, 10, 16}, new double[]{0, 0, 12, 16, 15, 16}, 8));
    public static final RegistryObject<Block> ARMCHAIR_GRAY = reg("armchair_gray", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_BEIGE = reg("armchair_beige", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_NAVY = reg("armchair_navy", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_RED = reg("armchair_red", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_GREEN = reg("armchair_green", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_BLACK_LEATHER = reg("armchair_black_leather", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> ARMCHAIR_BROWN_LEATHER = reg("armchair_brown_leather", () -> new FurnitureBlock(props(SoundType.WOOL, 0, false), new double[]{1, 0, 1, 15, 16, 16}, null, 8));
    public static final RegistryObject<Block> COFFEE_TABLE_OAK = reg("coffee_table_oak", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{1, 0, 3, 15, 7, 13}, null, 0));
    public static final RegistryObject<Block> COFFEE_TABLE_WALNUT = reg("coffee_table_walnut", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{1, 0, 3, 15, 7, 13}, null, 0));
    public static final RegistryObject<Block> COFFEE_TABLE_WHITE = reg("coffee_table_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{1, 0, 3, 15, 7, 13}, null, 0));
    public static final RegistryObject<Block> TV_STAND_OAK = reg("tv_stand_oak", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 1, 16, 8, 16}, null, 0));
    public static final RegistryObject<Block> TV_STAND_WALNUT = reg("tv_stand_walnut", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 1, 16, 8, 16}, null, 0));
    public static final RegistryObject<Block> TV_STAND_WHITE = reg("tv_stand_white", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 1, 16, 8, 16}, null, 0));
    public static final RegistryObject<Block> TV = reg("tv", () -> new TvBlock(props(SoundType.METAL, 6, true), new double[]{0, 0, 6, 16, 16, 11}));
    public static final RegistryObject<Block> TV_WALL = reg("tv_wall", () -> new TvBlock(props(SoundType.METAL, 6, true), new double[]{0, 2, 14, 16, 16, 16}));
    public static final RegistryObject<Block> FLOOR_LAMP_CHROME = reg("floor_lamp_chrome", () -> new TallFurnitureBlock(props(SoundType.METAL, 15, false), new double[]{4, 0, 4, 12, 16, 12}, new double[]{4, 0, 4, 12, 14, 12}, 0));
    public static final RegistryObject<Block> FLOOR_LAMP_BLACK = reg("floor_lamp_black", () -> new TallFurnitureBlock(props(SoundType.METAL, 15, false), new double[]{4, 0, 4, 12, 16, 12}, new double[]{4, 0, 4, 12, 14, 12}, 0));
    public static final RegistryObject<Block> CEILING_LAMP = reg("ceiling_lamp", () -> new FurnitureBlock(props(SoundType.METAL, 15, false), new double[]{4, 6, 4, 12, 16, 12}, null, 0));
    public static final RegistryObject<Block> TABLE_LAMP = reg("table_lamp", () -> new FurnitureBlock(props(SoundType.METAL, 12, false), new double[]{4, 0, 4, 12, 12, 12}, null, 0));
    public static final RegistryObject<Block> BOOKSHELF_OAK = reg("bookshelf_oak", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 4, 16, 16, 16}, new double[]{0, 0, 4, 16, 14, 16}, 0));
    public static final RegistryObject<Block> BOOKSHELF_WALNUT = reg("bookshelf_walnut", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 4, 16, 16, 16}, new double[]{0, 0, 4, 16, 14, 16}, 0));
    public static final RegistryObject<Block> BOOKSHELF_WHITE = reg("bookshelf_white", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 4, 16, 16, 16}, new double[]{0, 0, 4, 16, 14, 16}, 0));
    public static final RegistryObject<Block> PLANT = reg("plant", () -> new FurnitureBlock(props(SoundType.GRASS, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_COUNTER_WHITE = reg("kitchen_counter_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_COUNTER_WOOD = reg("kitchen_counter_wood", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_COUNTER_GRAPHITE = reg("kitchen_counter_graphite", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_SINK_WHITE = reg("kitchen_sink_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_SINK_WOOD = reg("kitchen_sink_wood", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> KITCHEN_SINK_GRAPHITE = reg("kitchen_sink_graphite", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 16, 16}, null, 0));
    public static final RegistryObject<Block> UPPER_CABINET_WHITE = reg("upper_cabinet_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 2, 7, 16, 14, 16}, null, 0));
    public static final RegistryObject<Block> UPPER_CABINET_WOOD = reg("upper_cabinet_wood", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 2, 7, 16, 14, 16}, null, 0));
    public static final RegistryObject<Block> UPPER_CABINET_GRAPHITE = reg("upper_cabinet_graphite", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 2, 7, 16, 14, 16}, null, 0));
    public static final RegistryObject<Block> STOVE_WHITE = reg("stove_white", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> STOVE_STEEL = reg("stove_steel", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> STOVE_BLACK = reg("stove_black", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> FRIDGE_WHITE = reg("fridge_white", () -> new TallFurnitureBlock(props(SoundType.METAL, 0, false), new double[]{1, 0, 0, 15, 16, 16}, new double[]{1, 0, 0, 15, 15, 16}, 0));
    public static final RegistryObject<Block> FRIDGE_STEEL = reg("fridge_steel", () -> new TallFurnitureBlock(props(SoundType.METAL, 0, false), new double[]{1, 0, 0, 15, 16, 16}, new double[]{1, 0, 0, 15, 15, 16}, 0));
    public static final RegistryObject<Block> FRIDGE_BLACK = reg("fridge_black", () -> new TallFurnitureBlock(props(SoundType.METAL, 0, false), new double[]{1, 0, 0, 15, 16, 16}, new double[]{1, 0, 0, 15, 15, 16}, 0));
    public static final RegistryObject<Block> MICROWAVE_WHITE = reg("microwave_white", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 7, 13}, null, 0));
    public static final RegistryObject<Block> MICROWAVE_STEEL = reg("microwave_steel", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 7, 13}, null, 0));
    public static final RegistryObject<Block> MICROWAVE_BLACK = reg("microwave_black", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 7, 13}, null, 0));
    public static final RegistryObject<Block> WASHING_MACHINE = reg("washing_machine", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{1, 0, 0, 15, 15, 15}, null, 0));
    public static final RegistryObject<Block> WARDROBE_OAK = reg("wardrobe_oak", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 2, 16, 16, 16}, new double[]{0, 0, 2, 16, 15, 16}, 0));
    public static final RegistryObject<Block> WARDROBE_WALNUT = reg("wardrobe_walnut", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 2, 16, 16, 16}, new double[]{0, 0, 2, 16, 15, 16}, 0));
    public static final RegistryObject<Block> WARDROBE_WHITE = reg("wardrobe_white", () -> new TallFurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 2, 16, 16, 16}, new double[]{0, 0, 2, 16, 15, 16}, 0));
    public static final RegistryObject<Block> NIGHTSTAND_OAK = reg("nightstand_oak", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 11, 15}, null, 0));
    public static final RegistryObject<Block> NIGHTSTAND_WALNUT = reg("nightstand_walnut", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 11, 15}, null, 0));
    public static final RegistryObject<Block> NIGHTSTAND_WHITE = reg("nightstand_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 11, 15}, null, 0));
    public static final RegistryObject<Block> DESK_OAK = reg("desk_oak", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 1, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> DESK_WALNUT = reg("desk_walnut", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 1, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> DESK_WHITE = reg("desk_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 1, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> COMPUTER = reg("computer", () -> new TvBlock(props(SoundType.METAL, 4, true), new double[]{2, 0, 2, 14, 10, 12}));
    public static final RegistryObject<Block> OFFICE_CHAIR_GRAY = reg("office_chair_gray", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 6));
    public static final RegistryObject<Block> OFFICE_CHAIR_NAVY = reg("office_chair_navy", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 6));
    public static final RegistryObject<Block> OFFICE_CHAIR_RED = reg("office_chair_red", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 6));
    public static final RegistryObject<Block> OFFICE_CHAIR_BLACK_LEATHER = reg("office_chair_black_leather", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 6));
    public static final RegistryObject<Block> DINING_TABLE_OAK = reg("dining_table_oak", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> DINING_TABLE_WALNUT = reg("dining_table_walnut", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> DINING_TABLE_WHITE = reg("dining_table_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{0, 0, 0, 16, 15, 16}, null, 0));
    public static final RegistryObject<Block> DINING_CHAIR_OAK = reg("dining_chair_oak", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 8));
    public static final RegistryObject<Block> DINING_CHAIR_WALNUT = reg("dining_chair_walnut", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 8));
    public static final RegistryObject<Block> DINING_CHAIR_WHITE = reg("dining_chair_white", () -> new FurnitureBlock(props(SoundType.WOOD, 0, false), new double[]{2, 0, 2, 14, 16, 14}, null, 8));
    public static final RegistryObject<Block> TOILET = reg("toilet", () -> new FurnitureBlock(props(SoundType.STONE, 0, false), new double[]{3, 0, 1, 13, 16, 16}, null, 8));
    public static final RegistryObject<Block> BATHTUB = reg("bathtub", () -> new LongFurnitureBlock(props(SoundType.STONE, 0, false), new double[]{0, 0, 0, 16, 14, 16}, new double[]{0, 0, 0, 16, 14, 16}, 0));
    public static final RegistryObject<Block> BATHROOM_SINK = reg("bathroom_sink", () -> new FurnitureBlock(props(SoundType.STONE, 0, false), new double[]{2, 0, 4, 14, 16, 15}, null, 0));
    public static final RegistryObject<Block> WALL_MIRROR = reg("wall_mirror", () -> new FurnitureBlock(props(SoundType.STONE, 0, false), new double[]{2, 1, 15, 14, 15, 16}, null, 0));
    public static final RegistryObject<Block> RADIATOR = reg("radiator", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{1, 2, 12, 16, 12, 15}, null, 0));
    public static final RegistryObject<Block> AIR_CONDITIONER = reg("air_conditioner", () -> new FurnitureBlock(props(SoundType.METAL, 0, false), new double[]{0, 6, 10, 16, 12, 16}, null, 0));
    public static final RegistryObject<Block> CURTAIN_WHITE = reg("curtain_white", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));
    public static final RegistryObject<Block> CURTAIN_BEIGE = reg("curtain_beige", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));
    public static final RegistryObject<Block> CURTAIN_GRAY = reg("curtain_gray", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));
    public static final RegistryObject<Block> CURTAIN_NAVY = reg("curtain_navy", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));
    public static final RegistryObject<Block> CURTAIN_RED = reg("curtain_red", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));
    public static final RegistryObject<Block> CURTAIN_GREEN = reg("curtain_green", () -> new CurtainBlock(props(SoundType.WOOL, 0, false).noCollission(), new double[]{0, 0, 13, 16, 16, 15.6}));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("furniture", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.maniaccity.furniture"))
            .icon(() -> new ItemStack(SOFA_GRAY.get()))
            .displayItems((params, out) -> ALL_ITEMS.forEach(i -> out.accept(i.get())))
            .build());

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
