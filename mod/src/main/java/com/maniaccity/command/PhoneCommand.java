package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.item.PhoneItem;
import com.maniaccity.mechanic.TrialMechanic;
import com.maniaccity.phone.Coverage;
import com.maniaccity.registry.ModBlocks;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** /phone call <police|fire|ambulance|lawyer>. Needs a phone with a signal or a payphone within 3 blocks. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class PhoneCommand {
    private PhoneCommand() {}

    private static final List<String> SERVICES = List.of("police", "fire", "ambulance", "lawyer");

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("phone")
            .then(Commands.literal("call")
                .then(Commands.argument("service", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(SERVICES, b))
                    .executes(c -> call(c.getSource(), StringArgumentType.getString(c, "service"))))));
    }

    /** 0 = nothing to call with, 1 = a mobile phone, 2 = a payphone (a landline: works without a cell signal). */
    private static int line(ServerPlayer p) {
        BlockPos o = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-3, -2, -3), o.offset(3, 2, 3))) {
            if (p.level().getBlockState(pos).is(ModBlocks.PAYPHONE.get())) return 2;
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).getItem() instanceof PhoneItem) return 1;
        }
        return 0;
    }

    private static int call(CommandSourceStack src, String service) {
        if (!(src.getEntity() instanceof ServerPlayer p)) return 0;
        int line = line(p);
        if (line == 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.no_phone"), true);
            return 0;
        }
        if (line == 1 && Coverage.bars(p) <= 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.no_signal"), true);
            return 0;
        }
        if (service.equals("lawyer")) {
            TrialMechanic.hireLawyer(p);
            return 1;
        }
        DispatchType type = DispatchType.byCommand(service);
        if (type == null) return 0;
        Dispatcher.Result r = Dispatcher.call(p.serverLevel(), type, p.position(), p.getUUID());
        p.displayClientMessage(Component.translatable(r.created() ? "msg.maniaccity.dispatch_accepted"
            : "msg.maniaccity.dispatch_already"), true);
        return 1;
    }
}
