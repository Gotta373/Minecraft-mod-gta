package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.item.GuideBook;
import com.maniaccity.util.ItemHelper;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /guide: another copy of the guide book, for everyone. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class GuideCommand {
    private GuideCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("guide").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            ItemHelper.give(p, GuideBook.create());
            return 1;
        }));
    }
}
