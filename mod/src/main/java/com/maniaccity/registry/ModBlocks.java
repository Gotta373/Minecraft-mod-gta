package com.maniaccity.registry;

import com.maniaccity.ManiacCity;
import com.maniaccity.block.BloodBlock;
import com.maniaccity.block.BusinessTerminalBlock;
import com.maniaccity.block.DoubleAtmBlock;
import com.maniaccity.block.PayphoneBlock;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ManiacCity.MODID);

    public static final RegistryObject<Block> BLOOD = BLOCKS.register("blood", BloodBlock::new);
    public static final RegistryObject<Block> ATM = BLOCKS.register("atm", DoubleAtmBlock::new);
    public static final RegistryObject<Block> TICKET_DESK = BLOCKS.register("ticket_desk",()->new com.maniaccity.transit.TicketDesk(true));
    public static final RegistryObject<Block> BUS_STOP = BLOCKS.register("bus_stop",()->new com.maniaccity.transit.TicketDesk(false));
    public static final RegistryObject<Block> BUSINESS_TERMINAL = BLOCKS.register("business_terminal", BusinessTerminalBlock::new);
    public static final RegistryObject<Block> PROPERTY_SIGN = BLOCKS.register("property_sign",
        com.maniaccity.block.PropertySignBlock::new);
    public static final RegistryObject<Block> FUEL_PUMP = BLOCKS.register("fuel_pump",
        com.maniaccity.block.FuelPumpBlock::new);
    public static final RegistryObject<Block> OIL_DERRICK = BLOCKS.register("oil_derrick", com.maniaccity.block.OilDerrickBlock::new);
    public static final RegistryObject<Block> CASINO_TABLE = BLOCKS.register("casino_table", com.maniaccity.block.CasinoTableBlock::new);
    public static final RegistryObject<Block> CASINO_DEED = BLOCKS.register("casino_deed", com.maniaccity.block.CasinoDeedBlock::new);
    public static final RegistryObject<Block> GARAGE_BAY = BLOCKS.register("garage_bay", com.maniaccity.block.GarageBayBlock::new);
    public static final RegistryObject<Block> DISPLAY_CASE = BLOCKS.register("display_case", com.maniaccity.block.DisplayCaseBlock::new);
    public static final RegistryObject<Block> GANG_FLAG = BLOCKS.register("gang_flag", com.maniaccity.block.GangFlagBlock::new);
    public static final RegistryObject<Block> MAYOR_DESK = BLOCKS.register("mayor_desk", com.maniaccity.block.MayorDeskBlock::new);
    public static final RegistryObject<Block> CANTEEN_COUNTER = BLOCKS.register("canteen_counter", com.maniaccity.block.CanteenCounterBlock::new);
    public static final RegistryObject<Block> CELL_TOWER = BLOCKS.register("cell_tower", com.maniaccity.block.CellTowerBlock::new);
    public static final RegistryObject<Block> VOTING_BOOTH = BLOCKS.register("voting_booth", com.maniaccity.block.VotingBoothBlock::new);
    public static final RegistryObject<Block> PAYPHONE = BLOCKS.register("payphone", PayphoneBlock::new);
}
