package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.data.Trial;
import com.maniaccity.mechanic.TrialMechanic;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Consumer;

/** /trial lawyer public|private|none, /trial plea guilty|notguilty, /trial bribe, /trial start, /trial status. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class TrialCommand {
    private TrialCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("trial")
            .then(Commands.literal("lawyer")
                .then(Commands.literal("public").executes(c -> run(c.getSource(), p -> TrialMechanic.setLawyer(p, Trial.LAWYER_PUBLIC))))
                .then(Commands.literal("private").executes(c -> run(c.getSource(), p -> TrialMechanic.setLawyer(p, Trial.LAWYER_PRIVATE))))
                .then(Commands.literal("none").executes(c -> run(c.getSource(), p -> TrialMechanic.setLawyer(p, Trial.LAWYER_NONE)))))
            .then(Commands.literal("plea")
                .then(Commands.literal("guilty").executes(c -> run(c.getSource(), p -> TrialMechanic.setPlea(p, Trial.PLEA_GUILTY))))
                .then(Commands.literal("notguilty").executes(c -> run(c.getSource(), p -> TrialMechanic.setPlea(p, Trial.PLEA_NOT_GUILTY)))))
            .then(Commands.literal("bribe").executes(c -> run(c.getSource(), TrialMechanic::bribe)))
            .then(Commands.literal("start").executes(c -> run(c.getSource(), TrialMechanic::requestStart)))
            .then(Commands.literal("status").executes(c -> run(c.getSource(), TrialMechanic::status))));
    }

    private static int run(CommandSourceStack src, Consumer<ServerPlayer> action) {
        if (!(src.getEntity() instanceof ServerPlayer p)) return 0;
        action.accept(p);
        return 1;
    }
}
