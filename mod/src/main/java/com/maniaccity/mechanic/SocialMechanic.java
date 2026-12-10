package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.dispatch.DispatchCall;
import com.maniaccity.dispatch.DispatchType;
import com.maniaccity.dispatch.Dispatcher;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.util.Levels;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Bloggers post a new photo every in-game morning; followers get a notification. A dead celebrity makes the news. */
public class SocialMechanic extends BaseMechanic {
    public static final int CAPTIONS = 8;

    public SocialMechanic() {
        super("social");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 100 != 0) return;
        ServerLevel ow = server.overworld();
        long dt = ow.getDayTime();
        int day = (int) (dt / 24000L);
        long tod = dt % 24000L;
        PlayerData pd = PlayerData.get(server);
        if (now % 200 == 0) tickContacts(server, pd, now, day, tod);
        if (day == pd.lastPostDay || tod < 2000L || tod > 12000L) return;
        pd.lastPostDay = day;
        pd.setDirty();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof CitizenEntity c && c.isAlive() && c.getProfession() == Professions.BLOGGER) {
                    PlayerData.Post post = pd.addPost(c.getUUID(), c.getBaseName(), day, c.getRandom().nextInt(), c.getRandom().nextInt(CAPTIONS));
                    notifyFollowers(server, pd, post);
                }
            }
        }
    }

    private static void tickContacts(MinecraftServer server, PlayerData pd, long now, int day, long tod) {
        CityData cd = CityData.get(server);
        boolean dirty = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerData.Profile pr = pd.profile(p.getUUID());
            if (pr.contacts.isEmpty()) continue;
            DispatchCall danger = activeThreat(cd, p);
            boolean sent = false;
            for (PlayerData.Contact c : pr.contacts.values()) {
                if (!c.offerKind.isEmpty() && now > c.offerDue) {
                    c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L; dirty = true;
                }
                if (c.owedToPlayer > 0 && now >= c.repayAt) {
                    Entity ent = Levels.findEntity(server, c.citizen);
                    if (!(ent instanceof CitizenEntity dead && !dead.isAlive())) {
                        int paid = c.owedToPlayer;
                        pr.money += paid; pr.taxable += paid - Math.round(paid / 1.25f);
                        pushIncoming(p, c, "sms.maniaccity.in.loan_repaid", String.valueOf(paid), day);
                        p.sendSystemMessage(Component.translatable("msg.maniaccity.loan_repaid", c.name, paid));
                    }
                    c.owedToPlayer = 0; c.repayAt = 0L; dirty = true;
                    continue;
                }
                if (!sent && tickProactive(server, p, pr, c, danger, now, day, tod)) {
                    dirty = true; sent = true;
                }
            }
        }
        if (dirty) pd.setDirty();
    }

    private static boolean tickProactive(MinecraftServer server, ServerPlayer p, PlayerData.Profile pr,
                                         PlayerData.Contact c, DispatchCall danger, long now, int day, long tod) {
        Entity ent = Levels.findEntity(server, c.citizen);
        if (!(ent instanceof CitizenEntity cit) || !cit.isAlive()) return false;
        float trust = cit.getTrust(p.getUUID());
        if (danger != null && trust >= 55f && (pr.lastWarnAt == 0 || now >= pr.lastWarnAt + 4800L) && c.offerKind.isEmpty()) {
            pr.lastWarnAt = now;
            c.nextPingAt = now + 6000L;
            pushIncoming(p, c, "sms.maniaccity.in.warn_police", (int) danger.pos.x + ", " + (int) danger.pos.z, day);
            return true;
        }
        if (tod < 1500L || tod > 13500L || !c.offerKind.isEmpty() || now < c.nextPingAt || now < c.busyUntil) return false;
        if (trust >= 25f && c.owedToPlayer == 0 && cit.getRandom().nextFloat() < 0.035f) {
            int amt = 40 + cit.getRandom().nextInt(6) * 10;
            c.offerKind = "loan"; c.offerAmount = amt; c.offerDue = now + 9000L; c.nextPingAt = now + 24000L;
            pushIncoming(p, c, "sms.maniaccity.in.loan", String.valueOf(amt), day);
            return true;
        }
        if (trust >= 35f && !cit.getProfession().isLaw() && cit.getRandom().nextFloat() < 0.045f) {
            c.offerKind = "hangout"; c.offerAmount = 0; c.offerDue = now + 7000L; c.nextPingAt = now + 20000L;
            pushIncoming(p, c, "sms.maniaccity.in.hangout." + cit.getRandom().nextInt(3), "", day);
            return true;
        }
        return false;
    }

    private static DispatchCall activeThreat(CityData cd, ServerPlayer p) {
        String dim = Levels.dimOf(p.level());
        for (DispatchCall call : cd.calls) {
            if (call.resolved || call.type != DispatchType.POLICE || !dim.equals(call.dim)) continue;
            if (p.getUUID().equals(call.suspect) || call.pos.distanceToSqr(p.position()) < 96.0D * 96.0D) return call;
        }
        return null;
    }

    private static void pushIncoming(ServerPlayer p, PlayerData.Contact c, String key, String arg, int day) {
        c.unread = true;
        c.thread.add(new PlayerData.Msg(false, key, arg, day));
        while (c.thread.size() > 32) c.thread.remove(0);
        p.displayClientMessage(Component.translatable("msg.maniaccity.new_sms", c.name), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    public static long tryWitnessBlackmail(ServerLevel level, ServerPlayer sp, CitizenEntity witness, float suspicion, long due) {
        if (suspicion < 8f || witness.getTrust(sp.getUUID()) >= 65f) return due;
        PlayerData pd = PlayerData.get(level.getServer());
        PlayerData.Profile pr = pd.profile(sp.getUUID());
        if (!pr.contacts.containsKey(witness.getUUID()) && witness.getRandom().nextFloat() > 0.42f) return due;
        PlayerData.Contact c = pr.contacts.computeIfAbsent(witness.getUUID(),
            id -> new PlayerData.Contact(id, witness.getBaseName(), witness.getProfession().translationKey()));
        if ("blackmail".equals(c.offerKind) && c.offerDue > level.getGameTime()) return c.offerDue;
        int hush = Mth.clamp(Math.round((80f + suspicion * 5f) / 10f) * 10, 90, 350);
        long ext = Math.max(due, level.getGameTime() + 1800L);
        int day = (int) (level.getServer().overworld().getDayTime() / 24000L);
        c.offerKind = "blackmail"; c.offerAmount = hush; c.offerDue = ext; c.nextPingAt = ext + 6000L;
        pushIncoming(sp, c, "sms.maniaccity.in.blackmail", String.valueOf(hush), day);
        pd.setDirty();
        return ext;
    }

    static void warnRaid(ServerPlayer owner, net.minecraft.core.BlockPos site) {
        var pd = PlayerData.get(owner.server);
        for (var c : pd.profile(owner.getUUID()).contacts.values()) {
            if (!(owner.serverLevel().getEntity(c.citizen) instanceof CitizenEntity cit) || !cit.isAlive()
                || cit.getTrust(owner.getUUID()) < 55f) continue;
            pushIncoming(owner, c, "sms.maniaccity.in.warn_raid", site.getX() + ", " + site.getZ(),
                (int)(owner.server.overworld().getDayTime() / 24000L));
            pd.setDirty();
            break;
        }
    }

    private static void notifyFollowers(MinecraftServer server, PlayerData pd, PlayerData.Post post) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (pd.profile(p.getUUID()).following.contains(post.author)) {
                p.displayClientMessage(Component.translatable("msg.maniaccity.new_post", post.name), true);
            }
        }
    }

    public static void celebrityDied(ServerLevel level, CitizenEntity victim) {
        MinecraftServer server = level.getServer();
        PlayerData pd = PlayerData.get(server);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        pd.addPost(victim.getUUID(), victim.getBaseName(), day, victim.getRandom().nextInt(), -1);
        Component news = Component.translatable("msg.maniaccity.breaking", victim.getBaseName());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(news);
        Dispatcher.call(level, DispatchType.POLICE, victim.position(), (UUID) null);
    }
}
