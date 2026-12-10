package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;

/** Every morning each occupied district pays protection money into the dirty purse; sometimes the police notice. */
public class OccupationMechanic extends BaseMechanic {
    public OccupationMechanic() {
        super("occupation");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 200 != 31) return;
        PlayerData pd = PlayerData.get(server);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        if (day == pd.lastOccupyDay) return;
        pd.lastOccupyDay = day;
        if (pd.flags.isEmpty()) return;
        for (Map.Entry<String, UUID> e : pd.flags.entrySet()) {
            UUID owner = e.getValue();
            PlayerData.Profile pr = pd.profile(owner);
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (pr.crew.size() < Tuning.OCCUPY_CREW_MIN) {
                if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.occupy_weak"));
                continue;
            }
            pr.dirty += Tuning.OCCUPY_DAILY_INCOME;
            if (p != null) {
                p.sendSystemMessage(Component.translatable("msg.maniaccity.occupy_income", Tuning.OCCUPY_DAILY_INCOME));
            }
            if (server.overworld().random.nextFloat() < 0.2f) {
                CityData.get(server).addSuspicion(owner, 8.0f);
                if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.occupy_raid"));
            }
        }
        pd.setDirty();
    }
}
