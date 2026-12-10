package com.maniaccity.dispatch;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** The "screen" of a phone: a row of clickable chat buttons that run /phone call. */
public final class PhoneMenu {
    private PhoneMenu() {}

    private static MutableComponent button(String key, String service, ChatFormatting color) {
        return Component.literal("[").append(Component.translatable(key)).append("]")
            .withStyle(s -> s.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/phone call " + service)));
    }

    public static void send(ServerPlayer p) {
        MutableComponent m = Component.translatable("phone.maniaccity.title").withStyle(ChatFormatting.GRAY).append("\n");
        m.append(button("phone.maniaccity.police", "police", ChatFormatting.AQUA)).append(" ");
        m.append(button("phone.maniaccity.fire", "fire", ChatFormatting.RED)).append(" ");
        m.append(button("phone.maniaccity.ambulance", "ambulance", ChatFormatting.WHITE)).append(" ");
        m.append(button("phone.maniaccity.lawyer", "lawyer", ChatFormatting.GOLD));
        p.sendSystemMessage(m);
    }
}
