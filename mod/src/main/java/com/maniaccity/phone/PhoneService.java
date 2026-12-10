package com.maniaccity.phone;

import com.maniaccity.Tuning;
import com.maniaccity.civic.Civic;
import com.maniaccity.civic.CivicData;
import com.maniaccity.civic.CivicService;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.Government;
import com.maniaccity.item.PhoneItem;
import com.maniaccity.library.Jobs;
import com.maniaccity.mechanic.TrialMechanic;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Server brain of the smartphone: builds the data the screen shows and executes app actions. */
public final class PhoneService {
    private PhoneService() {}

    private static final Random RNG = new Random();

    /** A short message for the phone's own toast (the action bar hides behind the screen); sent with the next update. */
    private static final java.util.Map<UUID, Component> TOASTS = new java.util.HashMap<>();

    static void toast(ServerPlayer p, Component c) {
        TOASTS.put(p.getUUID(), c);
    }

    private record Handset(net.minecraft.world.InteractionHand hand, PhoneItem item) {}
    private static final java.util.Map<UUID, Handset> ACTIVE = new java.util.HashMap<>();
    public static void clearState() { TOASTS.clear(); ACTIVE.clear(); }
    public static void clearPlayer(UUID id) { TOASTS.remove(id); ACTIVE.remove(id); }

    /** Charges the player; tells them on the phone's toast when they cannot pay. */
    private static boolean pay(ServerPlayer p, long amount) {
        if (!Economy.has(p, amount)) {
            toast(p, Component.translatable("msg.maniaccity.no_money", amount));
            return false;
        }
        return Economy.take(p, amount);
    }

    public record Dest(String key, BlockPos pos, String dim) {}

    public static void open(ServerPlayer p, net.minecraft.world.InteractionHand hand) {
        if (!(p.getItemInHand(hand).getItem() instanceof PhoneItem phone)) return;
        ACTIVE.put(p.getUUID(), new Handset(hand, phone));
        send(p, true, null);
    }

    public static void send(ServerPlayer p) { send(p, false, null); }

    private static PhoneItem handset(ServerPlayer p) {
        Handset h = ACTIVE.get(p.getUUID());
        return h != null && p.getItemInHand(h.hand()).is(h.item()) ? h.item() : null;
    }

    // ---- data for the screen ----

    private static void send(ServerPlayer p, boolean open, String marketId) {
        CompoundTag packet = snapshot(p, open, marketId);
        if (packet != null) Net.send(p, "phone", packet);
    }

    static CompoundTag snapshot(ServerPlayer p, boolean open, String marketId) {
        PhoneItem phone = handset(p);
        if (phone == null) return null;
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        long now = p.level().getGameTime();
        CompoundTag t = new CompoundTag();
        t.putBoolean("open", open);
        t.putBoolean("button", phone.isButtonOnly());
        t.putLong("money", pr.money);
        t.putInt("cents",pr.cents);
        t.putLong("cooldown", pr.lastShift > 0L ? (Math.max(0L, pr.lastShift + Tuning.SHIFT_COOLDOWN_TICKS - now) + 19L) / 20L : 0L);
        t.putInt("time", (int) (p.level().getDayTime() % 24000L));
        ListTag jobs = new ListTag();
        for (Jobs.Job j : Jobs.REGISTRY.all()) {
            CompoundTag e = new CompoundTag();
            e.putString("id", j.id().toString());
            e.putString("name", j.translationKey());
            e.putInt("pay", JobService.payFor(pr, j));
            e.putInt("level", JobService.level(pr, j));
            jobs.add(e);
        }
        CityJobs.addEntries(jobs);
        t.put("jobs", jobs);

        Component tc = TOASTS.remove(p.getUUID());
        if (tc != null) t.putString("toast", Component.Serializer.toJson(tc));
        if (phone.isButtonOnly()) return t;

        // phone shell: signal, clock, weather, position, installed apps, the Play Market catalogue
        int tier = phone.tier();
        t.putInt("tier", tier);
        t.putBoolean("cracked", phone.isCracked());
        t.putInt("day", (int) (p.server.overworld().getDayTime() / 24000L));
        t.putInt("lottery", Tuning.LOTTERY_PRICE);
        t.putInt("signal", Coverage.bars(p));
        t.putInt("net", Coverage.speed(p));
        t.putBoolean("rain", p.level().isRaining());
        t.putBoolean("storm", p.level().isThundering());
        t.putInt("temp", temperature(p));
        t.putInt("px", p.getBlockX());
        t.putInt("py", p.getBlockY());
        t.putInt("pz", p.getBlockZ());
        int[] near = Coverage.nearest(p);
        if (near != null) {
            t.putInt("twx", near[0]);
            t.putInt("twz", near[1]);
            t.putInt("twd", near[2]);
        }
        ListTag appList = new ListTag();
        ListTag catalog = new ListTag();
        for (Apps.App a : Apps.ALL) {
                boolean have = a.system() || pr.apps.contains(a.id());
                if (have) appList.add(net.minecraft.nbt.StringTag.valueOf(a.id()));
                if (!a.system()) {
                    CompoundTag e = new CompoundTag();
                    e.putString("id", a.id());
                    e.putInt("price", a.price());
                    e.putBoolean("have", have);
                    catalog.add(e);
                }
        }
        t.put("apps", appList);
        t.put("catalog", catalog);
        t.putInt("cap", Apps.capacity(tier));
        t.putInt("used", pr.apps.size());
        CompoundTag scores = new CompoundTag();
        pr.scores.forEach(scores::putInt);
        t.put("scores", scores);
        t.putInt("orders", pr.orders.size());
        long soon = Long.MAX_VALUE;
        for (PlayerData.Order o : pr.orders) soon = Math.min(soon, o.readyAt);
        t.putInt("arrives", pr.orders.isEmpty() ? 0 : (int) Math.max(0L, soon - now) / 20);
        Market.Store store = marketId == null ? null : Market.store(marketId);
        if (store != null) {
            CompoundTag m = new CompoundTag();
            m.putString("id", store.id());
            m.putInt("delay", store.delay());
            m.putInt("fee", store.fee());
            ListTag offers = new ListTag();
            for (Market.Offer o : Market.offers(store.id(), (int) (p.server.overworld().getDayTime() / 24000L))) {
                CompoundTag e = new CompoundTag();
                e.put("item", o.stack().save(new CompoundTag()));
                e.putInt("price", o.price());
                e.putInt("sale", o.sale());
                offers.add(e);
            }
            m.put("offers", offers);
            t.put("market", m);
        }

        ListTag contacts = new ListTag();
        for (PlayerData.Contact c : pr.contacts.values()) {
            CompoundTag e = new CompoundTag();
            e.putString("id", c.citizen.toString());
            e.putString("name", c.name);
            e.putString("prof", c.profession);
            Entity ent = Levels.findEntity(p.server, c.citizen);
            e.putInt("trust", ent instanceof CitizenEntity ce ? (int) ce.getTrust(p.getUUID()) : -1);
            if (c.unread) e.putBoolean("unread", true);
            if (!c.offerKind.isEmpty() && p.level().getGameTime() <= c.offerDue) {
                e.putString("offer", c.offerKind);
                e.putInt("offerAmt", c.offerAmount);
            }
            ListTag thread = new ListTag();
            int from = Math.max(0, c.thread.size() - 8);
            for (PlayerData.Msg m : c.thread.subList(from, c.thread.size())) {
                CompoundTag mt = new CompoundTag();
                mt.putBoolean("mine", m.mine());
                mt.putString("key", m.key());
                mt.putString("arg", m.arg());
                thread.add(mt);
            }
            e.put("thread", thread);
            contacts.add(e);
        }
        t.put("contacts", contacts);

        ListTag feed = new ListTag();
        int count = 0;
        for (int i = pd.posts.size() - 1; i >= 0 && count < 20; i--, count++) {
            PlayerData.Post post = pd.posts.get(i);
            CompoundTag e = new CompoundTag();
            e.putInt("id", post.id);
            e.putString("author", post.author.toString());
            e.putString("name", post.name);
            e.putInt("day", post.day);
            e.putInt("seed", post.seed);
            e.putInt("cap", post.caption);
            e.putInt("likes", post.likes);
            e.putBoolean("liked", pr.liked.contains(post.id));
            e.putBoolean("follow", pr.following.contains(post.author));
            feed.add(e);
        }
        t.put("feed", feed);

        ListTag taxi = new ListTag();
        for (Dest d : taxiDestinations(p)) {
            CompoundTag e = new CompoundTag();
            e.putString("key", d.key());
            e.putInt("price", taxiPrice(p, d));
            e.putInt("dx", d.pos().getX() - p.getBlockX());
            e.putInt("dz", d.pos().getZ() - p.getBlockZ());
            taxi.add(e);
        }
        t.put("taxi", taxi);

        // the post and the city
        CivicData cdata = CivicData.get(p.server);
        List<CivicData.Mail> box = cdata.mail.getOrDefault(p.getUUID(), List.of());
        ListTag mail = new ListTag();
        int unread = 0;
        for (int i = 0; i < box.size(); i++) {
            CivicData.Mail m = box.get(i);
            if (!m.read) unread++;
            if (i >= 25) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("i", i);
            e.putInt("d", m.day);
            e.putString("k", m.key);
            e.putBoolean("r", m.read);
            ListTag al = new ListTag();
            for (String a : m.args) al.add(net.minecraft.nbt.StringTag.valueOf(a));
            e.put("a", al);
            mail.add(e);
        }
        t.put("mail", mail);
        t.putInt("unread", unread);
        CityInfo here = Civic.cityAt(p, 300.0D);
        if (here != null) t.put("cv", civicSummary(p, here, cdata));
        return t;
    }

    /** What the city app shows: the city, the passport and the standing of the player, the election. */
    private static CompoundTag civicSummary(ServerPlayer p, CityInfo info, CivicData cdata) {
        CivicData.City c = Civic.city(p.server, info);
        CivicData.Person pe = cdata.people.get(p.getUUID());
        if (pe == null) pe = new CivicData.Person();
        GrowthData.Growth g = GrowthData.get(p.server).of(info);
        CompoundTag t = new CompoundTag();
        t.putString("name", Civic.cityName(info));
        t.putBoolean("res", pe.city.equals(Civic.key(info)));
        t.putBoolean("other", !pe.city.isEmpty() && !pe.city.equals(Civic.key(info)));
        t.putFloat("respect", pe.respect);
        t.putFloat("pop", Civic.popularity(c, pe));
        for (int i = 0; i < 3; i++) t.putFloat("rep" + i, pe.rep[i]);
        t.putInt("phase", c.election.phase);
        t.putInt("next", Math.max(c.nextElection, Civic.day(p.server)) + 1);
        t.putBoolean("gov", Government.canGovern(g, p));
        t.putLong("donated", pe.donated);
        t.putInt("approval", Math.round(c.approval));
        return t;
    }

    /** A rough temperature in degrees from the biome, the time of day and the weather. */
    private static int temperature(ServerPlayer p) {
        float base = p.level().getBiome(p.blockPosition()).value().getBaseTemperature();
        long dt = p.level().getDayTime() % 24000L;
        boolean day = dt < 12500L;
        return Math.round(base * 26.0F - 4.0F + (day ? 4 : -3) + (p.level().isRaining() ? -3 : 0));
    }

    // ---- taxi ----

    public static List<Dest> taxiDestinations(ServerPlayer p) {
        List<Dest> out = new ArrayList<>();
        CityData data = CityData.get(p.server);
        int idx = data.nearestCity(Levels.dimOf(p.level()), p.position(), 3000.0D);
        if (idx < 0) return out;
        CityInfo info = data.cities.get(idx);
        CityLayout l = CityLayout.of(info);
        out.add(new Dest("taxi.maniaccity.police", l.serviceSpot(com.maniaccity.dispatch.DispatchType.POLICE), info.dim()));
        out.add(new Dest("taxi.maniaccity.hospital", l.serviceSpot(com.maniaccity.dispatch.DispatchType.MEDIC), info.dim()));
        out.add(new Dest("taxi.maniaccity.fire", l.serviceSpot(com.maniaccity.dispatch.DispatchType.FIRE), info.dim()));
        out.add(new Dest("taxi.maniaccity.court", l.courtExit(), info.dim()));
        out.add(new Dest("taxi.maniaccity.park", l.abs(CityLayout.lotX(1) + 17, 0, CityLayout.lotZ(1) - 2), info.dim()));
        out.add(new Dest("taxi.maniaccity.shops", l.abs(CityLayout.lotX(1) + 17, 0, CityLayout.lotZ(2) - 2), info.dim()));
        out.add(new Dest("taxi.maniaccity.houses", l.abs(CityLayout.lotX(0) + 17, 0, CityLayout.lotZ(2) - 2), info.dim()));
        for (int[] g : l.lotsOf(CityLayout.LotKind.PLAZA)) {
            out.add(new Dest("taxi.maniaccity.plaza", l.abs(CityLayout.rawX(g[0]) + 17, 0, CityLayout.rawZ(g[1]) - 2), info.dim()));
            break;
        }
        for (int[] g : l.lotsOf(CityLayout.LotKind.DOWNTOWN)) {
            out.add(new Dest("taxi.maniaccity.downtown", l.abs(CityLayout.rawX(g[0]) + 17, 0, CityLayout.rawZ(g[1]) - 2), info.dim()));
            break;
        }
        return out;
    }

    private static int taxiPrice(ServerPlayer p, Dest d) {
        double dist = Math.sqrt(p.blockPosition().distSqr(d.pos()));
        int full = Tuning.TAXI_BASE + (int) (dist / 100.0D * Tuning.TAXI_PER_100_BLOCKS);
        return Math.max(1, full * (100 - PhoneItem.taxiDiscount(PhoneItem.bestTier(p))) / 100);
    }

    private static void taxi(ServerPlayer p, String arg) {
        CityData data = CityData.get(p.server);
        if (data.jail.containsKey(p.getUUID()) || data.trials.containsKey(p.getUUID())) {
            toast(p, Component.translatable("msg.maniaccity.taxi_jail"));
            return;
        }
        if (data.stars(p.getUUID()) >= 2) {
            toast(p, Component.translatable("msg.maniaccity.taxi_wanted"));
            return;
        }
        List<Dest> dests = taxiDestinations(p);
        int i;
        try { i = Integer.parseInt(arg); } catch (NumberFormatException e) { return; }
        if (i < 0 || i >= dests.size()) return;
        Dest d = dests.get(i);
        ServerLevel lv = Levels.find(p.server, d.dim());
        if (lv == null || !pay(p, taxiPrice(p, d))) return;
        if (p.isPassenger()) p.stopRiding();
        p.teleportTo(lv, d.pos().getX() + 0.5D, d.pos().getY(), d.pos().getZ() + 0.5D, p.getYRot(), 0.0F);
        toast(p, Component.translatable("msg.maniaccity.taxi_arrived"));
    }

    // ---- lottery ----

    private static void lottery(ServerPlayer p) {
        if (!pay(p, Tuning.LOTTERY_PRICE)) return;
        float r = RNG.nextFloat();
        int mult = r < 0.60f ? 0 : r < 0.85f ? 2 : r < 0.95f ? 5 : r < 0.99f ? 20 : 100;
        if (mult == 0) {
            toast(p, Component.translatable("msg.maniaccity.lottery_lose"));
        } else {
            long win = (long) Tuning.LOTTERY_PRICE * mult;
            Economy.add(p, win);
            p.sendSystemMessage(Component.translatable("msg.maniaccity.lottery_win", win));
        }
    }

    // ---- actions ----

    /** Actions that need a cell signal. */
    private static final java.util.Set<String> ONLINE = java.util.Set.of(
        "like", "follow", "msg", "shift", "taxi", "lottery", "call", "install", "market", "buy", "donate");

    /** The app an action belongs to (null = none needed). */
    private static String appFor(String action, String arg) {
        return switch (action) {
            case "like", "follow" -> "social";
            case "msg", "forget" -> "messenger";
            case "shift" -> "jobs";
            case "taxi" -> "taxi";
            case "lottery" -> "bank";
            case "donate", "civic_open" -> "city";
            case "mailread", "maildel" -> "mail";
            case "call" -> "sos";
            case "market" -> arg;
            case "buy" -> arg.contains("|") ? arg.substring(0, arg.indexOf('|')) : arg;
            default -> null;
        };
    }

    public static void handle(ServerPlayer p, String action, String arg) {
        PhoneItem phone = handset(p);
        if (phone == null) return;
        if (phone.isButtonOnly()) {
            if ("shift".equals(action)) JobService.start(p, arg);
            else if ("refresh".equals(action)) send(p);
            return;
        }
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        String need = appFor(action, arg);
        Apps.App needApp = need == null ? null : Apps.get(need);
        if (need != null && !"market".equals(action) && !"buy".equals(action) && needApp != null
            && !needApp.system() && !pr.apps.contains(need)) {
            send(p);
            return;
        }
        if (("market".equals(action) || "buy".equals(action)) && (needApp == null || !pr.apps.contains(need))) {
            send(p);
            return;
        }
        if (ONLINE.contains(action) && Coverage.bars(p) <= 0) {
            toast(p, Component.translatable("msg.maniaccity.no_signal"));
            send(p);
            return;
        }
        if (ONLINE.contains(action) && !"refresh".equals(action)
            && p.getRandom().nextDouble() < Coverage.dropChance(Coverage.speed(p))) {
            toast(p, Component.translatable("msg.maniaccity.slow_net"));       // weak mast: the request got lost, try again
            send(p);
            return;
        }
        String market = null;
        switch (action) {
            case "refresh" -> {}
            case "like" -> {
                int id = parseInt(arg);
                for (PlayerData.Post post : pd.posts) {
                    if (post.id == id) {
                        if (pr.liked.add(id)) post.likes++; else { pr.liked.remove(id); post.likes--; }
                    }
                }
                pd.setDirty();
            }
            case "follow" -> {
                UUID a = uuid(arg);
                if (a != null && !pr.following.remove(a)) pr.following.add(a);
                pd.setDirty();
            }
            case "msg" -> message(p, pd, pr, arg);
            case "chatread" -> {
                UUID c = uuid(arg);
                PlayerData.Contact ct = c == null ? null : pr.contacts.get(c);
                if (ct != null && ct.unread) { ct.unread = false; pd.setDirty(); }
            }
            case "forget" -> {
                UUID c = uuid(arg);
                var contact = pr.contacts.get(c);
                if (contact != null && contact.owedToPlayer > 0) {
                    toast(p, Component.translatable("msg.maniaccity.loan_open", contact.owedToPlayer));
                } else if (c != null) pr.contacts.remove(c);
                pd.setDirty();
            }
            case "shift" -> {
                JobService.start(p, arg);
                return;
            }
            case "taxi" -> taxi(p, arg);
            case "lottery" -> lottery(p);
            case "call" -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "phone call " + arg);
            case "install" -> install(p, pd, pr, arg);
            case "uninstall" -> {
                Apps.App a = Apps.get(arg);
                if (a != null && !a.system() && pr.apps.remove(arg)) pd.setDirty();
            }
            case "market" -> market = arg;
            case "buy" -> market = buy(p, pd, pr, arg);
            case "score" -> score(pd, pr, arg);
            case "mailread", "maildel" -> {
                CivicData cdata = CivicData.get(p.server);
                List<CivicData.Mail> box = cdata.mail.get(p.getUUID());
                int i = parseInt(arg);
                if (box != null && i >= 0 && i < box.size()) {
                    if (action.equals("mailread")) box.get(i).read = true; else box.remove(i);
                    cdata.setDirty();
                }
            }
            case "donate" -> {
                String fb = CivicService.donateFromPhone(p, arg);
                if (fb != null) toast(p, Component.translatable(fb));
            }
            case "civic_open" -> {
                CivicService.open(p, arg);
                return;
            }
            default -> {}
        }
        send(p, false, market);
    }

    // ---- Play Market ----

    private static void install(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, String id) {
        Apps.App a = Apps.get(id);
        if (a == null || a.system() || pr.apps.contains(id)) return;
        if (pr.apps.size() >= Apps.capacity(Math.max(0, PhoneItem.bestTier(p)))) {
            toast(p, Component.translatable("msg.maniaccity.phone_full"));
            return;
        }
        if (a.price() > 0 && !pay(p, a.price())) return;
        pr.apps.add(id);
        pd.setDirty();
        toast(p, Component.translatable("msg.maniaccity.app_installed", Component.translatable("gui.maniaccity.app." + id)));
    }

    private static void score(PlayerData pd, PlayerData.Profile pr, String arg) {
        int bar = arg.indexOf('|');
        if (bar < 0) return;
        Apps.App a = Apps.get(arg.substring(0, bar));
        int n = parseInt(arg.substring(bar + 1));
        if (a == null || !"game".equals(a.group()) || !pr.apps.contains(a.id()) || n <= 0) return;
        n = Math.min(n, 999999);
        if (n > pr.scores.getOrDefault(a.id(), 0)) {
            pr.scores.put(a.id(), n);
            pd.setDirty();
        }
    }

    /** Orders an item from an online store; it is paid now and arrives by courier. Returns the store id to keep it open. */
    private static String buy(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, String arg) {
        int bar = arg.indexOf('|');
        if (bar < 0) return null;
        String sid = arg.substring(0, bar);
        int idx = parseInt(arg.substring(bar + 1));
        Market.Store st = Market.store(sid);
        if (st == null) return null;
        List<Market.Offer> offers = Market.offers(sid, (int) (p.server.overworld().getDayTime() / 24000L));
        if (idx < 0 || idx >= offers.size()) return sid;
        if (pr.orders.size() >= 12) {
            toast(p, Component.translatable("msg.maniaccity.too_many_orders"));
            return sid;
        }
        Market.Offer o = offers.get(idx);
        if (!pay(p, o.price() + st.fee())) return sid;
        pr.orders.add(new PlayerData.Order(o.stack().save(new CompoundTag()), p.level().getGameTime() + st.delay() * 20L, sid));
        pd.setDirty();
        toast(p, Component.translatable("msg.maniaccity.ordered", o.stack().getHoverName(), st.delay()));
        return sid;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    private static UUID uuid(String s) {
        try { return UUID.fromString(s); } catch (IllegalArgumentException e) { return null; }
    }

    // ---- messenger ----

    private static void message(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, String arg) {
        int bar = arg.indexOf('|');
        if (bar < 0) return;
        UUID id = uuid(arg.substring(0, bar));
        String kind = arg.substring(bar + 1);
        PlayerData.Contact c = id == null ? null : pr.contacts.get(id);
        if (c == null) return;
        int day = (int) (p.server.overworld().getDayTime() / 24000L);
        c.unread = false;
        if (kind.equals("offer_yes") || kind.equals("offer_no")) {
            replyOffer(p, pd, pr, c, kind.equals("offer_yes"), day);
            return;
        }

        c.thread.add(new PlayerData.Msg(true, "sms.maniaccity.me." + kind, "", day));
        Entity ent = Levels.findEntity(p.server, c.citizen);
        if (!(ent instanceof CitizenEntity cit) || !cit.isAlive()) {
            c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.offline", "", day));
            pd.setDirty();
            return;
        }
        float trust = cit.getTrust(p.getUUID());
        switch (kind) {
            case "hello" -> {
                long now = p.level().getGameTime();
                long lastHello = cit.getPersistentData().contains("sms_hello_cd") ? cit.getPersistentData().getLong("sms_hello_cd") : -600L;
                if (now - lastHello >= 600L && trust < 35f) {
                    cit.getPersistentData().putLong("sms_hello_cd", now);
                    cit.addTrust(p.getUUID(), 1f);
                }
                c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.hello." + RNG.nextInt(3), "", day));
            }
            case "where" -> {
                if (trust < 30f) {
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.where_no", "", day));
                } else {
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.where",
                        cit.blockPosition().getX() + ", " + cit.blockPosition().getZ(), day));
                }
            }
            case "meet" -> {
                Favors.Reply r = Favors.follow(p, cit);
                c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply." + r.key(), r.arg(), day));
            }
            case "borrow" -> {
                Favors.Reply r = Favors.borrow(p, cit, c);
                c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply." + r.key(), r.arg(), day));
            }
            case "hire" -> {
                Favors.Reply r = Favors.hire(p, pr, cit);
                c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply." + r.key(), r.arg(), day));
            }
            case "dismiss" -> {
                Favors.Reply r = Favors.dismiss(p, pr, cit);
                c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply." + r.key(), r.arg(), day));
            }
            default -> {}
        }
        while (c.thread.size() > 32) c.thread.remove(0);
        pd.setDirty();
    }

    private static void replyOffer(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, PlayerData.Contact c, boolean yes, int day) {
        long now = p.level().getGameTime();
        String offer = now <= c.offerDue ? c.offerKind : "";
        int amt = c.offerAmount;
        if (offer.isEmpty()) return;
        c.thread.add(new PlayerData.Msg(true, yes ? "sms.maniaccity.me.offer_yes" : "sms.maniaccity.me.offer_no", "", day));
        Entity ent = Levels.findEntity(p.server, c.citizen);
        CitizenEntity cit = ent instanceof CitizenEntity ce && ce.isAlive() ? ce : null;
        if (!yes) {
            c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L;
            if (cit != null && "loan".equals(offer)) cit.addTrust(p.getUUID(), -2f);
            String rk = "blackmail".equals(offer) ? "blackmail_refused" : "loan".equals(offer) ? "loan_sad" : "hangout_no";
            c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply." + rk, "", day));
            while (c.thread.size() > 32) c.thread.remove(0);
            pd.setDirty();
            return;
        }
        acceptOffer(p, pd, pr, c, cit, offer, amt, now, day);
    }

    private static void acceptOffer(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, PlayerData.Contact c,
                                    CitizenEntity cit, String offer, int amt, long now, int day) {
        switch (offer) {
            case "hangout" -> {
                c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L;
                if (cit != null) {
                    cit.addTrust(p.getUUID(), 4f);
                    cit.startLure(p);
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.hangout_yes",
                        cit.blockPosition().getX() + ", " + cit.blockPosition().getZ(), day));
                } else {
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.offline", "", day));
                }
            }
            case "loan" -> {
                if (!Economy.take(p, amt)) {
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.loan_poor", "", day));
                } else {
                    c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L;
                    c.owedToPlayer = Math.round(amt * 1.25f);
                    c.repayAt = now + 18000L;
                    if (cit != null) cit.addTrust(p.getUUID(), 6f);
                    c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.loan_thanks", String.valueOf(c.owedToPlayer), day));
                }
            }
            case "blackmail" -> payBlackmail(p, pr, c, cit, amt, day);
        }
        while (c.thread.size() > 32) c.thread.remove(0);
        pd.setDirty();
    }

    private static void payBlackmail(ServerPlayer p, PlayerData.Profile pr, PlayerData.Contact c,
                                     CitizenEntity cit, int amt, int day) {
        CityData cd = CityData.get(p.server);
        long deadline = c.offerDue;
        java.util.function.Predicate<com.maniaccity.data.PendingReport> offered =
            r -> c.citizen.equals(r.witness()) && p.getUUID().equals(r.culprit()) && r.due() == deadline;
        if (cd.reports.stream().noneMatch(offered)) {
            c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L;
            c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.blackmail_over", "", day));
            return;
        }
        boolean paid = pr.dirty >= amt;
        if (paid) pr.dirty -= amt;
        else paid = Economy.take(p, amt);
        if (!paid) {
            c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.blackmail_poor", String.valueOf(amt), day));
            return;
        }
        c.offerKind = ""; c.offerAmount = 0; c.offerDue = 0L;
        cd.reports.removeIf(offered);
        cd.setDirty();
        if (cit != null) cit.addTrust(p.getUUID(), 3f);
        c.thread.add(new PlayerData.Msg(false, "sms.maniaccity.reply.blackmail_paid", "", day));
    }
}
