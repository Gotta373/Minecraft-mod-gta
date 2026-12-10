package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.util.OilMarket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * City News: while a journalist is alive, one story hits the phone feed every morning. A manhunt in the papers
 * keeps the heat on wanted players, a quiet day talks about petrol prices.
 */
public class PressMechanic extends BaseMechanic {
    public static final UUID NEWS_ID = new UUID(0x4E4557534349L, 1L);
    public static final int STORIES = 8;

    public PressMechanic() {
        super("press");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 100 != 50) return;
        ServerLevel ow = server.overworld();
        long dt = ow.getDayTime();
        int day = (int) (dt / 24000L);
        long tod = dt % 24000L;
        PlayerData pd = PlayerData.get(server);
        if (day == pd.lastNewsDay || tod < 3000L || tod > 12000L) return;
        if (!journalistAlive(server)) return;
        pd.lastNewsDay = day;
        pd.setDirty();
        CityData cd = CityData.get(server);
        int story;
        boolean manhunt = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (cd.stars(p.getUUID()) >= 2) {
                manhunt = true;
                cd.addSuspicion(p.getUUID(), 0.3F); // the papers keep the case alive
                p.sendSystemMessage(Component.translatable("msg.maniaccity.press_heat"));
            }
        }
        if (manhunt) story = ow.random.nextInt(2);
        else if (cd.hasOpenCase()) story = 2 + ow.random.nextInt(2);
        else if (OilMarket.pricePerLiter(pd) >= 3) story = 4;
        else if (OilMarket.pricePerLiter(pd) <= 1) story = 5;
        else story = 6 + ow.random.nextInt(2);
        PlayerData.Post post = pd.addPost(NEWS_ID, "City News", day, ow.random.nextInt(), 100 + story);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (pd.profile(p.getUUID()).following.contains(NEWS_ID)) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.new_post", post.name), true);
            }
        }
    }

    private static boolean journalistAlive(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof CitizenEntity c && c.isAlive() && c.getProfession() == Professions.JOURNALIST) return true;
            }
        }
        return false;
    }
}
