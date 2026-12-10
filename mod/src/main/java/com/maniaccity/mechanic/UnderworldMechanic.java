package com.maniaccity.mechanic;

import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Economy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Dirty money sources: a murdered citizen's wallet (a celebrity's is much fatter). */
public class UnderworldMechanic extends BaseMechanic {
    public UnderworldMechanic() {
        super("underworld");
    }

    @SubscribeEvent
    public void onKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof CitizenEntity dead && dead.getBoss() != null && dead.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            com.maniaccity.data.PlayerData pd = com.maniaccity.data.PlayerData.get(sl.getServer());
            pd.profile(dead.getBoss()).crew.remove(dead.getUUID());
            pd.setDirty();
        }
        if (!(event.getEntity() instanceof CitizenEntity c) || !(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        long loot = Tuning.KILL_LOOT_MIN + p.getRandom().nextInt(Tuning.KILL_LOOT_RANGE);
        if (c.getProfession() != null && c.getProfession().isFamous()) loot *= 5;
        Economy.addDirty(p, loot);
    }
}
