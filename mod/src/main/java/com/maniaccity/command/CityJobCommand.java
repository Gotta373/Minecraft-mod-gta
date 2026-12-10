package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.phone.CityJobs;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class CityJobCommand {
    private CityJobCommand() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("cityjob").executes(c -> {
            c.getSource().getPlayerOrException().sendSystemMessage(Component.translatable("cityjob.maniaccity.help"));
            return 1;
        });
        root.then(Commands.literal("start")
            .then(Commands.literal("courier").executes(c -> CityJobs.start(c.getSource().getPlayerOrException(), "maniaccity:city_courier")))
            .then(Commands.literal("nightwatch").executes(c -> CityJobs.start(c.getSource().getPlayerOrException(), "maniaccity:city_nightwatch")))
            .then(Commands.literal("tanker").executes(c -> CityJobs.start(c.getSource().getPlayerOrException(), "maniaccity:fuel_hauler"))));
        root.then(Commands.literal("status").executes(c -> CityJobs.status(c.getSource().getPlayerOrException())));
        root.then(Commands.literal("check").executes(c -> CityJobs.check(c.getSource().getPlayerOrException())));
        root.then(Commands.literal("cancel").executes(c -> CityJobs.cancel(c.getSource().getPlayerOrException())));
        var report = Commands.literal("report");
        for (String action : new String[]{"clear", "mark", "power", "clearway"}) {
            report.then(Commands.literal(action).executes(c -> CityJobs.report(c.getSource().getPlayerOrException(), action)));
        }
        root.then(report);
        event.getDispatcher().register(root);
    }
}
