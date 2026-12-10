package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.PlayerData;
import com.maniaccity.item.GuideBook;
import com.maniaccity.net.Net;
import com.maniaccity.util.ItemHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Opens the first-join Origin Selection screen for new players and hands out the guide book once. */
public class GuideMechanic extends BaseMechanic {
    public GuideMechanic() {
        super("guide");
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        if (!pr.originChosen) {
            Net.send(p, "origin", new CompoundTag());
        }
        if (pr.guideGiven) return;
        pr.guideGiven = true;
        pd.setDirty();
        ItemHelper.give(p, GuideBook.create());
        p.sendSystemMessage(Component.translatable("msg.maniaccity.guide_given"));
    }
}
