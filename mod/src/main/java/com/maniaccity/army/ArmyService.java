package com.maniaccity.army;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.ItemHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Enlistment at the recruiter, discharge and desertion. Daily pay lives in ArmyMechanic. */
public final class ArmyService {
    private ArmyService() {}

    public static int today(ServerPlayer p) {
        return (int) (p.server.overworld().getDayTime() / 24000L);
    }

    public static void interact(ServerPlayer p, CitizenEntity recruiter) {
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        CityData cd = CityData.get(p.server);
        int day = today(p);
        if (pr.armyUntil >= 0) {
            if (p.isShiftKeyDown()) {
                pr.armyUntil = -1;
                cd.addSuspicion(p.getUUID(), Tuning.DESERT_SUSPICION);
                pd.setDirty();
                p.sendSystemMessage(Component.translatable("msg.maniaccity.army_desert"));
            } else {
                p.displayClientMessage(Component.translatable("msg.maniaccity.army_status", Math.max(0, pr.armyUntil - day), Tuning.ARMY_PAY), true);
            }
            return;
        }
        if (pr.veteran) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.army_veteran"), true);
            return;
        }
        if (cd.stars(p.getUUID()) >= 1 || cd.jail.containsKey(p.getUUID()) || cd.trials.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.army_refused"), true);
            return;
        }
        pr.armyUntil = day + Tuning.ARMY_DAYS;
        pd.setDirty();
        ItemHelper.give(p, ModItems.ARMY_JACKET.get(), 1);
        ItemHelper.give(p, ModItems.BERET.get(), 1);
        p.sendSystemMessage(Component.translatable("msg.maniaccity.army_enlisted", Tuning.ARMY_DAYS, Tuning.ARMY_PAY));
    }
}
