package com.maniaccity.civic;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.BaseMechanic;
import com.maniaccity.civic.CivicData.City;
import com.maniaccity.civic.CivicData.Person;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The clock of the civic life. Every few seconds it walks over the cities: a new day runs the budget and the classes of the
 * city (Rules), the calendar of the elections (Elections), the street booths and the rally square are kept in place, and
 * the decay of bad rule is turned into blocks and people around the players (Decay). A ruler who walks into another city is
 * declared a traitor of the homeland. Killing citizens costs the killer the respect of the city.
 */
public class CivicMechanic extends BaseMechanic {
    private final Map<UUID, Integer> leaving = new HashMap<>();
    private int peopleDay = -1;

    public CivicMechanic() {
        super("civic");
    }

    @SubscribeEvent
    public void onStart(ServerStartingEvent event) {
        CivicTasks.clear();
        leaving.clear();
        peopleDay = -1;
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 100 == 41) cities(server);
        if (now % 100 == 53) {
            try {
                Decay.tick(server);
            } catch (RuntimeException e) {
                ManiacCity.LOGGER.error("[ManiacCity] decay failed", e);
            }
        }
        if (now % 40 == 7) traitors(server);
    }

    // ---------------------------------------------------------------- the cities

    private void cities(MinecraftServer server) {
        CityData cd = CityData.get(server);
        if (cd.cities.isEmpty()) return;
        GrowthData gd = GrowthData.get(server);
        int day = Civic.day(server);
        for (CityInfo info : new ArrayList<>(cd.cities)) {
            ServerLevel level = Levels.find(server, info.dim());
            if (level == null) continue;
            GrowthData.Growth g = gd.of(info);
            if (g.lastDay < 0 || g.townHall() == null) continue;                 // the city has not started to live yet
            try {
                CityProfile prof = CityProfile.of(info);
                City c = Civic.city(server, info);
                if (c.lastDay < 0) c.lastDay = day;
                if (c.lastDay != day) {
                    c.lastDay = day;
                    Rules.daily(server, level, info, prof, g, c, day);
                }
                Elections.step(server, level, info, prof, g, c, day);
                Elections.maintain(level, c);
                CivicTasks.update(info, g, c);
            } catch (RuntimeException e) {
                ManiacCity.LOGGER.error("[ManiacCity] civic life failed in city {}", info, e);
            }
        }
        if (day != peopleDay) {
            peopleDay = day;
            people(server, cd);
        }
    }

    /** Once a day: respect and sympathy fade when nothing is done for them, the wanted lose the respect of the city. */
    private void people(MinecraftServer server, CityData cd) {
        CivicData data = CivicData.get(server);
        for (Map.Entry<UUID, Person> en : data.people.entrySet()) {
            Person pe = en.getValue();
            pe.respect *= 0.985F;
            for (int i = 0; i < 3; i++) pe.rep[i] *= 0.98F;
            if (!pe.city.isEmpty() && cd.stars(en.getKey()) >= 2) pe.respect = Math.max(0.0F, pe.respect - 1.5F);
        }
        data.setDirty();
    }

    // ---------------------------------------------------------------- the traitor of the homeland

    private void traitors(MinecraftServer server) {
        GrowthData gd = GrowthData.get(server);
        CityData cd = CityData.get(server);
        for (Map.Entry<String, GrowthData.Growth> en : new ArrayList<>(gd.cities.entrySet())) {
            GrowthData.Growth g = en.getValue();
            UUID id = g.playerRuler;
            if (id == null) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                leaving.remove(id);
                continue;
            }
            String dim = Levels.dimOf(p.serverLevel());
            CityInfo here = null;
            for (CityInfo i : cd.cities) {
                if (i.dim().equals(dim) && !Civic.key(i).equals(en.getKey()) && Civic.inside(i, p.getX(), p.getZ(), 0)) here = i;
            }
            if (here == null) {
                leaving.remove(id);
                continue;
            }
            CityInfo home = Civic.byKey(server, en.getKey());
            if (home == null) continue;
            int n = leaving.merge(id, 1, Integer::sum);
            if (n == 1) p.sendSystemMessage(Component.translatable("civic.msg.leaving", Civic.cityName(home)));
            else if (n >= 6) {
                leaving.remove(id);
                declareTraitor(server, p, home, g, en.getKey());
            }
        }
    }

    private static void declareTraitor(MinecraftServer server, ServerPlayer p, CityInfo home, GrowthData.Growth g, String key) {
        int day = Civic.day(server);
        UUID id = p.getUUID();
        CivicData data = CivicData.get(server);
        Person pe = data.person(id);
        pe.traitor.put(key, day);
        pe.city = "";
        pe.respect = 0.0F;
        for (int i = 0; i < 3; i++) pe.rep[i] = 0.0F;
        pe.banUntil = day + Tuning.TERM_DAYS * 2;
        City c = Civic.city(server, home);
        g.playerRuler = null;
        g.vacant = true;
        g.vacantDay = day;
        c.knownRuler = null;
        c.liquidity = 0.0F;
        c.approval = Math.max(0.0F, c.approval - 10.0F);
        for (CivicData.Post post : c.posts) {
            post.holder = null;
            post.name = "";
            post.friend = false;
        }
        CityData.get(server).addSuspicion(id, Tuning.TRAITOR_SUSPICION);
        String name = Civic.cityName(home);
        Civic.mail(server, id, "civic.mail.traitor", name);
        Civic.mailResidents(server, key, "civic.mail.traitor_news", p.getGameProfile().getName(), name);
        p.sendSystemMessage(Component.translatable("civic.msg.traitor", name));
        data.setDirty();
        GrowthData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- killing citizens

    @SubscribeEvent
    public void onCitizenKilled(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CitizenEntity victim) || victim.level().isClientSide) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        if (victim.getPersistentData().getBoolean("civic_natural")) return;
        MinecraftServer server = killer.getServer();
        if (server == null) return;
        CivicData data = CivicData.get(server);
        Person pe = data.people.get(killer.getUUID());
        if (pe == null || pe.city.isEmpty()) return;
        CityInfo home = Civic.byKey(server, pe.city);
        if (home == null || !Civic.inside(home, victim.getX(), victim.getZ(), 12)) return;
        int cls = Civic.classOf(victim);
        if (cls < 0) return;                                                  // nobody mourns a bandit
        pe.respect = Math.max(0.0F, pe.respect - 10.0F);
        for (int i = 0; i < 3; i++) pe.rep[i] = Math.max(0.0F, pe.rep[i] - (i == cls ? 15.0F : 3.0F));
        killer.displayClientMessage(Component.translatable("civic.msg.killed"), true);
        data.setDirty();
    }
}
