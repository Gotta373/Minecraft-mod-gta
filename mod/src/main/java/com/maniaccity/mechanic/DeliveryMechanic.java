package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.util.ItemHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;

/** Couriers: online orders of the phone's shopping apps arrive in the inventory when their time is up (not in jail). */
public class DeliveryMechanic extends BaseMechanic {
    public DeliveryMechanic() {
        super("delivery");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 20 != 0) return;
        PlayerData pd = PlayerData.get(server);
        CityData city = CityData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerData.Profile pr = pd.profile(p.getUUID());
            if (pr.orders.isEmpty() || city.jail.containsKey(p.getUUID())) continue;
            boolean changed = false;
            Iterator<PlayerData.Order> it = pr.orders.iterator();
            while (it.hasNext()) {
                PlayerData.Order o = it.next();
                if (p.level().getGameTime() < o.readyAt) continue;
                it.remove();
                changed = true;
                ItemStack s = ItemStack.of(o.stack);
                if (s.isEmpty()) continue;
                Component name = s.getHoverName();
                int n = s.getCount();
                ItemHelper.give(p, s);
                p.sendSystemMessage(Component.translatable("msg.maniaccity.delivered", n, name));
            }
            if (changed) pd.setDirty();
        }
    }
}
