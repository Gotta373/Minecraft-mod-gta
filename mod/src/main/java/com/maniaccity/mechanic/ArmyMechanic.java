package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Economy;
import com.maniaccity.util.ItemHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;

/** Every morning: pay to conscripts, discharge those whose term is over, drop those who got into trouble. */
public class ArmyMechanic extends BaseMechanic {
    public ArmyMechanic() {
        super("army");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 200 != 53) return;
        PlayerData pd = PlayerData.get(server);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        if (day == pd.lastArmyDay) return;
        pd.lastArmyDay = day;
        CityData cd = CityData.get(server);
        for (Map.Entry<UUID, PlayerData.Profile> e : pd.profiles.entrySet()) {
            PlayerData.Profile pr = e.getValue();
            if (pr.armyUntil < 0) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (cd.stars(e.getKey()) >= 2) {
                pr.armyUntil = -1;
                if (p != null) p.sendSystemMessage(Component.translatable("msg.maniaccity.army_dishonour"));
                continue;
            }
            if (p == null) continue;
            if (day >= pr.armyUntil) {
                pr.armyUntil = -1;
                pr.veteran = true;
                Economy.addIncome(p, Tuning.ARMY_BONUS);
                ItemHelper.give(p, ModItems.ARMY_PANTS.get(), 1);
                ItemHelper.give(p, ModItems.ARMY_BOOTS.get(), 1);
                p.sendSystemMessage(Component.translatable("msg.maniaccity.army_discharged", Tuning.ARMY_BONUS));
            } else {
                Economy.addIncome(p, Tuning.ARMY_PAY);
                p.sendSystemMessage(Component.translatable("msg.maniaccity.army_pay", Tuning.ARMY_PAY, pr.armyUntil - day));
            }
        }
        pd.setDirty();
    }
}
