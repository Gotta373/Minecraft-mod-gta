package com.maniaccity.civic;

import com.maniaccity.Tuning;
import com.maniaccity.civic.CivicData.Candidate;
import com.maniaccity.civic.CivicData.City;
import com.maniaccity.civic.CivicData.Election;
import com.maniaccity.civic.CivicData.Person;
import com.maniaccity.civic.CivicData.Protest;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.mechanic.Government;
import com.maniaccity.mechanic.GrowthMechanic;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.PlotBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The town hall window. The server owns everything: it builds the whole screen as a list of rows (headings, bars, buttons,
 * candidates...) and the client only draws them (see client/CivicScreen). A click sends back the id of the button; the server
 * re-checks the rules, does the thing and sends the screen again.
 * Tabs: pass (citizenship), city (state of the city + donations), elect (candidates, the ballot, fraud), and for the ruler:
 * rule (budget, taxes, police, laws), posts (government and liquidity), prot (rallies), build (what is built where).
 */
public final class CivicService {
    private CivicService() {}

    private static final int WHITE = 0xFFEAF0F8, GRAY = 0xFF8FA0B8, GOOD = 0xFF6FCF7F, BAD = 0xFFE0675F, WARN = 0xFFE8B84A, BLUE = 0xFF5B8FD6;
    private static final int[] DONATE = {50, 200, 1000};
    private static final float[][] CHANNEL = {{0.3F, 1.0F, 0.6F}, {1.4F, 0.6F, 0.0F}, {0.0F, 0.5F, 1.4F}};
    private static final String[] NO_ARGS = new String[0];
    private static final List<String> SIDES = List.of("north", "east", "south", "west");
    private static final Set<String> GOOD_KEYS = Set.of("civic.fb.registered", "civic.fb.campaigned", "civic.fb.vote_ok", "civic.fb.stuffed",
        "civic.fb.allowed", "civic.fb.banned");

    private record Ctx(ServerPlayer p, ServerLevel level, CityInfo info, CityProfile prof, GrowthData gd, GrowthData.Growth g,
                       CivicData data, City c, Person pe, String key, int day) {
        boolean resident() {
            return pe.city.equals(key);
        }

        boolean governs() {
            return Government.canGovern(g, p) || p.isCreative();
        }
    }

    @Nullable
    private static Ctx ctx(ServerPlayer p) {
        CityInfo info = Civic.cityAt(p, 300.0D);
        if (info == null) return null;
        MinecraftServer server = p.server;
        City c = Civic.city(server, info);
        GrowthData gd = GrowthData.get(server);
        CivicData data = CivicData.get(server);
        return new Ctx(p, p.serverLevel(), info, CityProfile.of(info), gd, gd.of(info), data, c, data.person(p.getUUID()), Civic.key(info), Civic.day(server));
    }

    // ---------------------------------------------------------------- entry points

    /** Opens the window. tab "" picks the most useful one. */
    public static void open(ServerPlayer p, String tab) {
        Ctx x = ctx(p);
        if (x == null) {
            p.displayClientMessage(Component.translatable("civic.fb.no_city"), true);
            return;
        }
        if (tab.isEmpty()) tab = x.governs() ? "rule" : x.resident() ? "city" : "pass";
        send(x, tab, "", null);
    }

    /** A click in the window. */
    public static void act(ServerPlayer p, CompoundTag t) {
        Ctx x = ctx(p);
        if (x == null) return;
        String id = t.getString("id"), arg = t.getString("arg"), tab = t.getString("tab"), sub = t.getString("sub");
        String fb = null;
        try {
            switch (id) {
                case "nav" -> {
                    String[] a = arg.split(":", 2);
                    tab = a[0];
                    sub = a.length > 1 ? a[1] : "";
                }
                case "planner" -> fb = "civic.fb.build_removed";
                case "passport" -> fb = passport(x);
                case "renounce" -> fb = renounce(x);
                case "donate" -> fb = donate(x, arg);
                case "register" -> fb = atHall(x) ? Elections.register(p, x.info, x.prof, x.g, x.c, num(arg)) : "civic.fb.not_hall";
                case "campaign" -> fb = Elections.campaign(p, x.info, x.prof, x.c, num(arg));
                case "vote" -> fb = Elections.vote(p, x.info, x.c, num(arg));
                case "stuff" -> fb = Elections.stuff(p, x.info, x.g, x.c, num(arg));
                case "coup" -> fb = coup(x);
                case "resign" -> fb = resign(x);
                default -> fb = ruler(x, id, arg);
            }
        } catch (RuntimeException e) {
            com.maniaccity.ManiacCity.LOGGER.error("[ManiacCity] civic action {} failed", id, e);
            fb = "civic.fb.bad";
        }
        x.data.setDirty();
        x.gd.setDirty();
        send(x, tab, sub, fb);
    }

    /** A donation made from the phone (any place of the city). Returns the language key of the answer, or null when there is no city. */
    @Nullable
    public static String donateFromPhone(ServerPlayer p, String arg) {
        Ctx x = ctx(p);
        if (x == null) return "civic.fb.no_city";
        String fb = donate(x, arg);
        x.data.setDirty();
        x.gd.setDirty();
        return fb;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static boolean atHall(Ctx x) {
        BlockPos at = CivicTasks.rallyPoint(x.info, x.g);
        return x.p.distanceToSqr(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D) < 50.0D * 50.0D;
    }

    private static boolean rulerOfAny(MinecraftServer server, UUID id) {
        for (GrowthData.Growth g : GrowthData.get(server).cities.values()) if (id.equals(g.playerRuler)) return true;
        return false;
    }

    // ---------------------------------------------------------------- actions of everybody

    private static String passport(Ctx x) {
        if (!atHall(x)) return "civic.fb.not_hall";
        Person pe = x.pe;
        String denial=passportDenial(x.p,x.info);
        if (denial!=null) return denial;
        int fee = Elections.passportFee(x.prof);
        if (!Economy.take(x.p, fee)) return "civic.fb.need_fee";
        x.g.treasury += fee;
        pe.city = x.key;
        pe.since = x.day;
        pe.respect = Math.max(pe.respect, 5.0F);
        for (int i = 0; i < 3; i++) pe.rep[i] = Math.max(pe.rep[i], 5.0F);
        ItemStack book = Civic.passportBook(x.p.server, x.p, x.info, x.day);
        if (!x.p.getInventory().add(book)) x.p.drop(book, false);
        Civic.mail(x.p.server, x.p.getUUID(), "civic.mail.welcome", Civic.cityName(x.info));
        return "civic.ok.passport";
    }

    @Nullable public static String passportDenial(ServerPlayer p, CityInfo city) {
        var pe=Civic.person(p.server,p.getUUID()); String key=Civic.key(city);
        if (pe.city.equals(key)) return "civic.fb.has_passport";
        if (!pe.city.isEmpty()) return "civic.fb.other_passport";
        Integer tr=pe.traitor.get(key);
        if (tr!=null && Civic.day(p.server)-tr<Tuning.TRAITOR_BAN_DAYS) return "civic.fb.traitor_ban";
        if (CityData.get(p.server).stars(p.getUUID())>=2) return "civic.fb.wanted";
        return Economy.has(p,Elections.passportFee(CityProfile.of(city))) ? null : "civic.fb.need_fee";
    }

    private static String renounce(Ctx x) {
        Person pe = x.pe;
        if (pe.city.isEmpty()) return "civic.fb.no_passport";
        if (rulerOfAny(x.p.server, x.p.getUUID())) return "civic.fb.ruler_stays";
        CityInfo home = Civic.byKey(x.p.server, pe.city);
        if (home != null) {
            City hc = Civic.city(x.p.server, home);
            for (Candidate cd : hc.election.cands) if (x.p.getUUID().equals(cd.player)) cd.disqualified = true;
        }
        pe.city = "";
        pe.respect = 0.0F;
        for (int i = 0; i < 3; i++) pe.rep[i] = 0.0F;
        return "civic.ok.renounced";
    }

    private static String donate(Ctx x, String arg) {
        if (!x.resident()) return "civic.fb.no_passport";
        String[] a = arg.split(":");
        if (a.length != 2) return "civic.fb.bad";
        int ch = num(a[0]), amount = num(a[1]);
        boolean legal = false;
        for (int d : DONATE) legal |= d == amount;
        if (ch < 0 || ch > 2 || !legal) return "civic.fb.bad";
        if (!Economy.take(x.p, amount)) return "civic.fb.no_money";
        Person pe = x.pe;
        if (pe.capDay != x.day) {
            pe.capDay = x.day;
            pe.donGain = 0;
            pe.helpGain = 0;
        }
        float want = amount / (float) Tuning.DONATE_PER_RESPECT;
        float room = Tuning.DONATE_RESPECT_CAP_PER_DAY - pe.donGain;
        float k = room <= 0 ? 0.0F : Math.min(1.0F, room / want);
        float gain = want * k;
        pe.donGain += gain;
        pe.donated += amount;
        pe.respect = Math.min(100.0F, pe.respect + gain);
        for (int i = 0; i < 3; i++) pe.rep[i] = Math.min(100.0F, pe.rep[i] + gain * CHANNEL[ch][i]);
        x.g.treasury += amount;
        float f = Math.min(3.0F, amount / 300.0F);
        if (ch == 1) x.c.unrest = Math.max(0.0F, x.c.unrest - f);
        if (ch == 2) x.c.economy = Math.min(100.0F, x.c.economy + f);
        return k > 0.0F ? "civic.ok.donated" : "civic.ok.donated_cap";
    }

    private static String coup(Ctx x) {
        if (!atHall(x)) return "civic.fb.not_hall";
        if (!x.g.vacant || x.g.playerRuler != null || Elections.votesFreely(x.prof)) return "civic.fb.no_coup";
        if (CityData.get(x.p.server).stars(x.p.getUUID()) >= 2) return "civic.fb.wanted";
        x.g.playerRuler = x.p.getUUID();
        x.g.ruler = null;
        x.g.vacant = false;
        x.c.knownRuler = x.p.getUUID();
        CityData.get(x.p.server).addSuspicion(x.p.getUUID(), Tuning.COUP_SUSPICION);
        Government.notifyNear(x.level, x.info, Component.translatable("msg.maniaccity.coup", x.p.getName()));
        return "civic.ok.coup";
    }

    private static String resign(Ctx x) {
        if (!Government.isRuler(x.g, x.p)) return "civic.fb.not_ruler";
        Government.resign(x.p, x.level, x.gd, x.g);
        return "civic.ok.resigned";
    }

    // ---------------------------------------------------------------- actions of the ruler

    /** No limit in practice: a road can be ordered to any known city however far (the planner scales to the distance). */
    // ---------------------------------------------------------------- planner map window

    /** Opens the construction map for the ruler (or a creative player). */
    public static void openPlanner(ServerPlayer p) {
        Ctx x = ctx(p);
        if (x == null) {
            p.displayClientMessage(Component.translatable("civic.fb.no_city"), true);
            return;
        }
        if (!x.governs()) {
            p.displayClientMessage(Component.translatable("civic.fb.not_ruler"), true);
            return;
        }
        sendPlanner(x);
    }

    /** An order from the map window: place, ringroad, repave, builders, hw. */
    public static void plannerAct(ServerPlayer p, CompoundTag t) {
        Ctx x = ctx(p);
        if (x == null || !x.governs()) return;
        String a = t.getString("a"), arg = t.getString("arg"), fb;
        try {
            switch (a) {
                case "place", "place_free", "move_plot", "draw_road", "demolish" -> fb = "civic.fb.build_removed";
                case "hw_v" -> {
                    String[] parts = arg.split("\\.");
                    if (parts.length != 2) {
                        fb = "civic.fb.bad";
                    } else {
                        int vIdx = num(parts[0]), q = num(parts[1]);
                        List<com.maniaccity.data.HighwayData.VillageInfo> vils = com.maniaccity.data.HighwayData.get(x.p.server).villages;
                        if (vIdx < 0 || vIdx >= vils.size() || q < 0 || q > 3) {
                            fb = "civic.fb.bad";
                        } else {
                            com.maniaccity.data.HighwayData.VillageInfo v = vils.get(vIdx);
                            long price = com.maniaccity.mechanic.HighwayMechanic.estimateVillage(x.info, v, q);
                            if (!p.isCreative() && price > x.g.treasury) {
                                fb = "civic.fb.no_treasury";
                            } else {
                                fb = com.maniaccity.mechanic.HighwayMechanic.order(p, x.info, null, v, q) ? "civic.ok.road" : "civic.fb.bad";
                            }
                        }
                    }
                }
                case "ringroad" -> {
                    x.g.roadClass = Math.max(0, Math.min(3, num(arg)));
                    fb = "civic.ok.ringroad";
                }
                case "repave" -> {
                    int sides = Integer.bitCount(x.g.roadMask & 0xFFFF);
                    long price = (long) com.maniaccity.mechanic.HighwayMechanic.PRICE[x.g.roadClass] * 150L * sides;
                    if (sides == 0) fb = "civic.fb.no_rings";
                    else if (!p.isCreative() && price > x.g.treasury) fb = "civic.fb.no_treasury";
                    else {
                        if (!p.isCreative()) x.g.treasury -= price;
                        GrowthMechanic.repaveRings(x.level, x.info, x.g);
                        fb = "civic.ok.repaved";
                    }
                }
                case "builders" -> fb = "civic.fb.build_removed";
                case "hw" -> {
                    String[] parts = arg.split("\\.");
                    if (parts.length != 2) {
                        fb = "civic.fb.bad";
                    } else {
                        int idx = num(parts[0]), q = num(parts[1]);
                        List<CityInfo> all = CityData.get(x.p.server).cities;
                        if (idx < 0 || idx >= all.size() || q < 0 || q > 3) {
                            fb = "civic.fb.bad";
                        } else {
                            CityInfo to = all.get(idx);
                            if (to.same(x.info) || !to.dim().equals(x.info.dim()) || to.center().distanceTo(x.info.center()) > ROAD_RANGE) {
                                fb = "civic.fb.bad";
                            } else {
                                fb = orderRoad(x, to, q);
                            }
                        }
                    }
                }
                default -> fb = "civic.fb.bad";
            }
        } catch (RuntimeException e) {
            com.maniaccity.ManiacCity.LOGGER.error("[ManiacCity] planner action {} failed", a, e);
            fb = "civic.fb.bad";
        }
        x.data.setDirty();
        x.gd.setDirty();
        if (fb != null) p.displayClientMessage(Component.translatable(fb), true);
        sendPlanner(x);
    }

    private static void sendPlanner(Ctx x) {
        CompoundTag t = new CompoundTag();
        t.putInt("ox", x.info.ox());
        t.putInt("oz", x.info.oz());
        t.putLong("seed", x.info.seed());
        t.putBoolean("creative", x.p.isCreative());
        t.putLong("treasury", x.g.treasury);
        t.putInt("roadClass", x.g.roadClass);
        t.putInt("builders", x.g.builders);
        t.putInt("maxBuilders", Tuning.MAX_BUILDERS);
        t.putInt("builderCost", Tuning.BUILDER_HIRE_COST);
        int[] cost = new int[PlotBuilder.NAMES.length * 4];
        for (int type = 0; type < PlotBuilder.NAMES.length; type++) {
            for (int q = 0; q < 4; q++) cost[type * 4 + q] = GrowthMechanic.scaledCost(x.g, type, x.prof, q)[3];
        }
        t.putIntArray("cost", cost);
        List<Integer> sl = new ArrayList<>();
        for (int ring = 1; ring <= PlotBuilder.RINGS; ring++) {
            for (int side = 0; side < 4; side++) {
                int n = PlotBuilder.positions(ring, side).length;
                for (int k = 0; k < n; k++) {
                    int[] o = PlotBuilder.origin(x.info, ring, side, k);
                    sl.add(ring); sl.add(side); sl.add(k); sl.add(o[0] - x.info.ox()); sl.add(o[1] - x.info.oz());
                }
            }
        }
        t.putIntArray("slots", sl);
        ListTag plots = new ListTag();
        for (int idx = 0; idx < x.g.plots.size(); idx++) {
            GrowthData.Plot pl = x.g.plots.get(idx);
            int[] o = PlotBuilder.plotOrigin(x.info, pl);
            CompoundTag c = new CompoundTag();
            c.putInt("idx", idx);
            c.putBoolean("custom", pl.custom);
            c.putInt("ring", pl.ring); c.putInt("side", pl.side); c.putInt("k", pl.k); c.putInt("type", pl.type);
            c.putInt("q", pl.quality); c.putInt("face", pl.facing()); c.putInt("stage", pl.stage);
            c.putInt("x", o[0] - x.info.ox()); c.putInt("z", o[1] - x.info.oz());
            plots.add(c);
        }
        t.put("plots", plots);
        ListTag croads = new ListTag();
        for (int[] seg : x.g.customRoads) croads.add(new net.minecraft.nbt.IntArrayTag(seg));
        t.put("customRoads", croads);
        List<CityInfo> all = CityData.get(x.p.server).cities;
        List<Integer> near = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            CityInfo o = all.get(i);
            if (o.same(x.info) || !o.dim().equals(x.info.dim()) || o.center().distanceTo(x.info.center()) > ROAD_RANGE) continue;
            near.add(i);
        }
        near.sort((i, j) -> Double.compare(all.get(i).center().distanceToSqr(x.info.center()), all.get(j).center().distanceToSqr(x.info.center())));
        ListTag hw = new ListTag();
        for (int n = 0; n < Math.min(4, near.size()); n++) {
            int idx = near.get(n);
            CityInfo o = all.get(idx);
            CompoundTag c = new CompoundTag();
            c.putInt("idx", idx);
            c.putString("name", Civic.cityName(o));
            c.putInt("dist", (int) o.center().distanceTo(x.info.center()));
            c.putBoolean("has", com.maniaccity.mechanic.HighwayMechanic.connected(x.p.server, x.info, o));
            long[] prices = new long[4];
            for (int q = 0; q < 4; q++) prices[q] = com.maniaccity.mechanic.HighwayMechanic.estimate(x.info, o, q);
            c.putLongArray("prices", prices);
            hw.add(c);
        }
        t.put("highways", hw);
        ListTag vh = new ListTag();
        List<com.maniaccity.data.HighwayData.VillageInfo> vils = com.maniaccity.data.HighwayData.get(x.p.server).villages;
        for (int vi = 0; vi < vils.size(); vi++) {
            com.maniaccity.data.HighwayData.VillageInfo v = vils.get(vi);
            if (!v.dim.equals(x.info.dim())) continue;
            double dist = Math.hypot(v.x - x.info.center().x, v.z - x.info.center().z);
            if (dist > 4800.0D) continue;
            CompoundTag vc = new CompoundTag();
            vc.putInt("idx", vi);
            vc.putString("name", v.name);
            vc.putInt("dist", (int) dist);
            vc.putBoolean("bandit", v.isBandit());
            vc.putBoolean("has", com.maniaccity.mechanic.HighwayMechanic.connectedVillage(x.p.server, x.info, v));
            long[] prices = new long[4];
            for (int q = 0; q < 4; q++) prices[q] = com.maniaccity.mechanic.HighwayMechanic.estimateVillage(x.info, v, q);
            vc.putLongArray("prices", prices);
            vh.add(vc);
            if (vh.size() >= 6) break;
        }
        t.put("villages", vh);
        com.maniaccity.net.Net.send(x.p, "planner", t);
    }

    private static final double ROAD_RANGE = 12000.0D;

    /** Pays for and orders a road of the given class to another city. A creative player pays nothing. */
    private static String orderRoad(Ctx x, CityInfo to, int q) {
        long price = com.maniaccity.mechanic.HighwayMechanic.estimate(x.info, to, q);
        boolean free = x.p.isCreative();
        if (!free) {
            if (price > x.g.treasury) return "civic.fb.no_treasury";
        }
        return com.maniaccity.mechanic.HighwayMechanic.order(x.p, x.info, to, null, q) ? "civic.ok.road_ordered" : "civic.fb.bad";
    }

    /** The ruler pays for a cell mast on the spot where he stands: modern quality, long range, fast internet. */
    private static String buildTower(Ctx x) {
        CityInfo info = x.info;
        BlockPos at = x.p.blockPosition();
        if (at.getX() < info.ox() || at.getX() >= info.ox() + CityInfo.SIZE || at.getZ() < info.oz() || at.getZ() >= info.oz() + CityInfo.SIZE) {
            return "civic.fb.tower_outside";
        }
        PlayerData pd = PlayerData.get(x.p.server);
        if (com.maniaccity.phone.Coverage.countBuilt(pd, info) >= Tuning.MAX_CIVIC_TOWERS) return "civic.fb.tower_limit";
        if (Tuning.TOWER_COST > x.g.treasury) return "civic.fb.no_treasury";
        BlockPos base = at.relative(x.p.getDirection(), 2);
        int height = 9;
        for (int dy = 0; dy < height; dy++) {
            if (!x.level.getBlockState(base.above(dy)).isAir()) return "civic.fb.tower_blocked";
        }
        String dim = Levels.dimOf(x.level);
        for (int dy = 0; dy < height; dy++) {
            BlockPos q = base.above(dy);
            x.level.setBlock(q, com.maniaccity.registry.ModBlocks.CELL_TOWER.get().defaultBlockState(), 3);
            pd.towers.remove(com.maniaccity.phone.Coverage.key(dim, q));        // only the top block is the antenna
        }
        x.level.setBlock(base.above(height), net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
        com.maniaccity.phone.Coverage.register(pd, dim, base.above(height - 1), 2);
        x.g.treasury -= Tuning.TOWER_COST;
        return "civic.ok.tower";
    }

    @Nullable
    private static String ruler(Ctx x, String id, String arg) {
        switch (id) {
            case "fund", "taxc", "police", "law", "buyliq", "post_pro", "post_friend", "post_dismiss", "prot", "tower", "embezzle" -> {}
            default -> {
                return null;
            }
        }
        if (!x.governs()) return "civic.fb.not_ruler";
        City c = x.c;
        GrowthData.Growth g = x.g;
        switch (id) {
            case "fund" -> {
                int[] a = pair(arg);
                Rules.setFund(c, a[0], a[1]);
                return null;
            }
            case "taxc" -> {
                int[] a = pair(arg);
                Rules.setTax(g, c, a[0], a[1]);
                return null;
            }
            case "police" -> {
                Rules.setPolice(c, pair(arg)[1]);
                return null;
            }
            case "law" -> {
                Rules.toggleLaw(c, num(arg));
                return null;
            }
            case "buyliq" -> {
                return Rules.buyLiquidity(g, c) ? "civic.ok.liquidity" : "civic.fb.no_treasury";
            }
            case "post_pro" -> {
                int post = num(arg);
                if (post < 0 || post >= CivicData.POSTS) return "civic.fb.bad";
                Rules.appoint(c, post, null, Civic.randomName(new Random(c.electionSeq * 31L + post * 977L + x.day)));
                return "civic.ok.appointed";
            }
            case "post_friend" -> {
                return appointFriend(x, arg);
            }
            case "post_dismiss" -> {
                int post = num(arg);
                if (post < 0 || post >= CivicData.POSTS) return "civic.fb.bad";
                CivicData.Post old = c.posts[post];
                if (old.holder != null) {
                    Entity e = Levels.findEntity(x.p.server, old.holder);
                    if (e instanceof CitizenEntity ce) ce.addTrust(x.p.getUUID(), -10.0F);
                }
                Rules.dismiss(c, post);
                return "civic.ok.dismissed";
            }
            case "prot" -> {
                int[] a = pair(arg);
                for (Protest pr : c.protests) {
                    if (pr.id == a[0]) return Rules.respond(x.p.server, x.level, x.info, g, c, x.p, pr, a[1]);
                }
                return "civic.fb.protest_over";
            }

            case "tower" -> {
                return buildTower(x);
            }
            case "embezzle" -> {
                if (!Government.isRuler(g, x.p)) return "civic.fb.not_ruler";
                long amount = num(arg);
                if (amount <= 0) return "civic.fb.bad";
                if (amount > g.treasury) return "civic.fb.no_treasury";
                g.treasury -= amount;
                Economy.addDirty(x.p, amount);
                CityData.get(x.p.server).addSuspicion(x.p.getUUID(), amount / 100.0F);
                c.corruption = Math.min(100.0F, c.corruption + amount / 250.0F);
                return "civic.ok.embezzled";
            }
            default -> {
                return null;
            }
        }
    }

    /** "a:b" with b possibly negative. */
    private static int[] pair(String arg) {
        String[] s = arg.split(":");
        if (s.length < 2) return new int[]{-1, 0};
        return new int[]{num(s[0]), num(s[1])};
    }

    private static String appointFriend(Ctx x, String arg) {
        String[] a = arg.split(":");
        if (a.length != 2) return "civic.fb.bad";
        int post = num(a[0]);
        if (post < 0 || post >= CivicData.POSTS) return "civic.fb.bad";
        UUID friend;
        try {
            friend = UUID.fromString(a[1]);
        } catch (IllegalArgumentException e) {
            return "civic.fb.bad";
        }
        PlayerData.Contact ct = PlayerData.get(x.p.server).profile(x.p.getUUID()).contacts.get(friend);
        if (ct == null) return "civic.fb.bad";
        for (CivicData.Post po : x.c.posts) if (friend.equals(po.holder)) return "civic.fb.friend_busy";
        Entity e = Levels.findEntity(x.p.server, friend);
        if (!(e instanceof CitizenEntity ce)) return "civic.fb.friend_far";
        if (ce.getTrust(x.p.getUUID()) < Tuning.TRUST_TO_POST) return "civic.fb.friend_trust";
        Rules.appoint(x.c, post, friend, ct.name);
        ce.addTrust(x.p.getUUID(), 3.0F);
        return "civic.ok.appointed";
    }

    // ---------------------------------------------------------------- the screen

    private static final class UI {
        final ListTag rows = new ListTag();

        private static ListTag list(String[] a) {
            ListTag l = new ListTag();
            for (String s : a) l.add(StringTag.valueOf(s));
            return l;
        }

        private CompoundTag row(String type, String k, String[] a) {
            CompoundTag t = new CompoundTag();
            t.putString("t", type);
            t.putString("k", k);
            if (a.length > 0) t.put("a", list(a));
            rows.add(t);
            return t;
        }

        UI h(String k, String... a) {
            row("h", k, a);
            return this;
        }

        UI p(String k, String... a) {
            row("p", k, a);
            return this;
        }

        UI warn(String k, String... a) {
            row("w", k, a);
            return this;
        }

        UI sp() {
            row("sp", "", NO_ARGS);
            return this;
        }

        UI kv(String k, String v) {
            return kv(k, v, WHITE);
        }

        UI kv(String k, String v, int color) {
            CompoundTag t = row("kv", k, NO_ARGS);
            t.putString("v", v);
            t.putInt("c", color);
            return this;
        }

        UI bar(String k, float f, int color, String text, String... a) {
            CompoundTag t = row("bar", k, a);
            t.putFloat("f", Math.max(0.0F, Math.min(100.0F, f)));
            t.putInt("c", color);
            t.putString("v", text);
            return this;
        }

        UI btn(String k, String id, String arg, boolean on, String... a) {
            CompoundTag t = row("btn", k, a);
            t.putString("id", id);
            t.putString("arg", arg);
            t.putBoolean("on", on);
            return this;
        }

        UI btnv(String k, String v, String id, String arg, boolean on, int color) {
            CompoundTag t = row("btn", k, NO_ARGS);
            t.putString("v", v);
            t.putInt("c", color);
            t.putString("id", id);
            t.putString("arg", arg);
            t.putBoolean("on", on);
            return this;
        }

        /** A row with - and + buttons: they send id with arg = base + ":-1" or base + ":1". */
        UI pm(String k, String v, String id, String base, boolean minus, boolean plus, String... a) {
            CompoundTag t = row("pm", k, a);
            t.putString("v", v);
            t.putString("id", id);
            t.putString("arg", base);
            t.putBoolean("m", minus);
            t.putBoolean("pl", plus);
            return this;
        }

        static CompoundTag b(String k, String id, String arg, boolean on, String... a) {
            CompoundTag t = new CompoundTag();
            t.putString("k", k);
            t.putString("id", id);
            t.putString("arg", arg);
            t.putBoolean("on", on);
            if (a.length > 0) t.put("a", list(a));
            return t;
        }

        UI strip(CompoundTag... bs) {
            CompoundTag t = row("bs", "", NO_ARGS);
            ListTag l = new ListTag();
            for (CompoundTag b : bs) l.add(b);
            t.put("b", l);
            return this;
        }

        /** A candidate or a platform: name (may be empty), platform key (the text of it is key + ".d"), tag, optional button. */
        UI cand(String name, int platform, String tag, String button, String id, String arg, boolean on) {
            CompoundTag t = row("cand", "civic.platform." + platform, NO_ARGS);
            t.putString("v", name);
            t.putString("tag", tag);
            t.putString("bk", button);
            t.putString("id", id);
            t.putString("arg", arg);
            t.putBoolean("on", on);
            return this;
        }
    }

    private static String money(long n) {
        return "$" + n;
    }

    private static String f0(float v) {
        return Integer.toString(Math.round(v));
    }

    private static int level(float v) {
        return v >= 60.0F ? GOOD : v >= 35.0F ? WARN : BAD;
    }

    private static int inverse(float v) {
        return level(100.0F - v);
    }

    private static List<String> tabsFor(Ctx x) {
        List<String> l = new ArrayList<>(List.of("pass", "city", "elect"));
        if (x.governs()) l.addAll(List.of("rule", "posts", "prot"));
        return l;
    }

    private static String rulerName(Ctx x) {
        GrowthData.Growth g = x.g;
        if (g.playerRuler != null) return Civic.playerName(x.p.server, g.playerRuler);
        if (g.vacant || g.ruler == null) return "@msg.maniaccity.city_vacant";
        return x.c.rulerName.isEmpty() ? "?" : x.c.rulerName;
    }

    private static void send(Ctx x, String tab, String sub, @Nullable String fb) {
        List<String> tabs = tabsFor(x);
        if (!tabs.contains(tab)) {
            tab = tabs.get(0);
            sub = "";
        }
        UI ui = new UI();
        switch (tab) {
            case "pass" -> tabPass(x, ui);
            case "city" -> tabCity(x, ui);
            case "elect" -> tabElect(x, ui);
            case "rule" -> sub = tabRule(x, ui, sub);
            case "posts" -> sub = tabPosts(x, ui, sub);
            case "prot" -> tabProt(x, ui);
            default -> sub = tabBuild(x, ui, sub);
        }
        CompoundTag t = new CompoundTag();
        t.putString("title", Civic.cityName(x.info));
        t.putString("tab", tab);
        t.putString("sub", sub);
        ListTag tl = new ListTag();
        for (String id : tabs) tl.add(StringTag.valueOf(id));
        t.put("tabs", tl);
        t.put("rows", ui.rows);
        Economy.writeBalance(x.p,t);
        if (fb != null) {
            t.putString("fb", fb);
            t.putBoolean("fbok", fb.startsWith("civic.ok.") || GOOD_KEYS.contains(fb) || (fb.startsWith("civic.fb.protest_") && Character.isDigit(fb.charAt(fb.length() - 1))));
        }
        Net.send(x.p, "civic", t);
    }

    // ---------------------------------------------------------------- tab: passport

    private static void tabPass(Ctx x, UI ui) {
        Person pe = x.pe;
        String name = Civic.cityName(x.info);
        ui.h("civic.pass.h", name);
        if (x.resident()) {
            ui.kv("civic.pass.since", Integer.toString(pe.since + 1));
            ui.kv("civic.pass.donated", money(pe.donated));
            ui.sp();
            ui.h("civic.pass.standing");
            ui.bar("civic.pass.respect", pe.respect, BLUE, f0(pe.respect) + " / 100");
            float pop = Civic.popularity(x.c, pe);
            ui.bar("civic.pass.popularity", pop, level(pop), f0(pop) + " / 100");
            for (int i = 0; i < 3; i++) ui.bar("civic.pass.rep", pe.rep[i], level(pe.rep[i]), f0(pe.rep[i]), "@civic.class." + i);
            ui.sp();
            ui.p("civic.pass.need", Integer.toString(Math.round(Tuning.CANDIDATE_RESPECT)), Integer.toString(Math.round(Tuning.CANDIDATE_POPULARITY)), money(Elections.candidateFee(x.prof)));
            if (pe.banUntil > x.day) ui.warn("civic.pass.banned", Integer.toString(pe.banUntil - x.day));
            ui.sp();
            ui.btn("civic.pass.renounce", "renounce", "", !rulerOfAny(x.p.server, x.p.getUUID()));
            return;
        }
        if (!pe.city.isEmpty()) {
            CityInfo other = Civic.byKey(x.p.server, pe.city);
            ui.p("civic.pass.other", other == null ? "?" : Civic.cityName(other));
            ui.btn("civic.pass.renounce", "renounce", "", !rulerOfAny(x.p.server, x.p.getUUID()));
            return;
        }
        ui.p("civic.pass.none", name);
        ui.kv("civic.pass.fee", money(Elections.passportFee(x.prof)), WARN);
        Integer tr = pe.traitor.get(x.key);
        if (tr != null && x.day - tr < Tuning.TRAITOR_BAN_DAYS) ui.warn("civic.pass.traitor", Integer.toString(Tuning.TRAITOR_BAN_DAYS - (x.day - tr)));
        boolean hall = atHall(x);
        ui.btn("civic.pass.get", "passport", "", hall);
        if (!hall) ui.warn("civic.pass.hall");
    }

    // ---------------------------------------------------------------- tab: the city

    private static void tabCity(Ctx x, UI ui) {
        City c = x.c;
        GrowthData.Growth g = x.g;
        ui.h("civic.city.h", Civic.cityName(x.info));
        ui.kv("civic.city.regime", "@regime.maniaccity." + x.prof.regime.name().toLowerCase(Locale.ROOT));
        ui.kv("civic.city.ruler", rulerName(x));
        if (!g.vacant && c.rulerPlatform >= 0 && g.playerRuler == null) ui.kv("civic.city.platform", "@civic.platform." + c.rulerPlatform);
        ui.kv("civic.city.pop", Integer.toString((int) Civic.population(x.prof, g, c)));
        ui.kv("civic.city.treasury", money(g.treasury));
        if (c.election.phase == 0) ui.kv("civic.city.next_day", Integer.toString(Math.max(c.nextElection, x.day) + 1));
        else ui.kv("civic.city.next", "@civic.phase." + c.election.phase, WARN);
        ui.sp();
        ui.h("civic.city.state");
        ui.bar("civic.k.health", c.health, level(c.health), f0(c.health));
        ui.bar("civic.k.roads", c.roads, level(c.roads), f0(c.roads));
        ui.bar("civic.k.housing", c.housing, level(c.housing), f0(c.housing));
        ui.bar("civic.k.order", c.order, level(c.order), f0(c.order));
        ui.bar("civic.k.economy", c.economy, level(c.economy), f0(c.economy));
        ui.bar("civic.k.approval", c.approval, level(c.approval), f0(c.approval));
        ui.bar("civic.k.unrest", c.unrest, inverse(c.unrest), f0(c.unrest));
        ui.bar("civic.k.corruption", c.corruption, inverse(c.corruption), f0(c.corruption));
        if (c.ghetto > 3.0F) ui.bar("civic.k.ghetto", c.ghetto, inverse(c.ghetto), f0(c.ghetto));
        ui.kv("civic.city.classes", f0(c.poor * 100) + "% / " + f0(c.middle * 100) + "% / " + f0(c.rich * 100) + "%");
        if (c.deaths > 0 || c.emigrated > 0) ui.kv("civic.city.toll", c.deaths + " / " + c.emigrated, GRAY);
        ui.sp();
        ui.h("civic.don.h");
        if (!x.resident()) {
            ui.warn("civic.don.need");
            return;
        }
        long bal = Economy.balance(x.p);
        for (int ch = 0; ch < 3; ch++) {
            ui.p("civic.ch." + ch);
            CompoundTag[] bs = new CompoundTag[DONATE.length];
            for (int i = 0; i < DONATE.length; i++) bs[i] = UI.b("civic.don.btn", "donate", ch + ":" + DONATE[i], bal >= DONATE[i], money(DONATE[i]));
            ui.strip(bs);
        }
    }

    // ---------------------------------------------------------------- tab: elections

    private static void tabElect(Ctx x, UI ui) {
        City c = x.c;
        Election e = c.election;
        Person pe = x.pe;
        ui.h("civic.elect.h", Civic.cityName(x.info));
        if (e.phase == 0) {
            ui.kv("civic.city.next_day", Integer.toString(Math.max(c.nextElection, x.day) + 1));
            ui.p("civic.elect.idle");
            if (!c.lastWinner.isEmpty()) ui.kv("civic.elect.last", c.lastWinner + " (" + c.lastVotes + "/" + c.lastTotal + ")", GRAY);
            if (x.g.vacant && x.g.playerRuler == null && !Elections.votesFreely(x.prof)) {
                ui.sp();
                ui.warn("civic.elect.coup_hint");
                ui.btn("civic.elect.coup", "coup", "", atHall(x));
            }
            return;
        }
        if (e.phase == 1) {
            ui.kv("civic.elect.phase", "@civic.phase.1", WARN);
            ui.kv("civic.elect.until", Integer.toString(e.voteDay));
            ui.p("civic.elect.reg_help");
            if (!e.cands.isEmpty()) {
                ui.h("civic.elect.cands");
                for (Candidate cd : e.cands) ui.cand(cd.name, cd.platform, tagOf(cd), "", "", "", false);
            }
            ui.sp();
            ui.h("civic.elect.run");
            String block = Elections.registrationBlock(x.p, x.info, x.prof, c);
            boolean hall = atHall(x);
            if (block != null) {
                ui.warn(block);
            } else if (!hall) {
                ui.warn("civic.fb.not_hall");
            }
            ui.kv("civic.elect.fee", money(Elections.candidateFee(x.prof)), WARN);
            for (int i = 0; i < CivicData.PLATFORMS; i++) ui.cand("", i, "", "civic.btn.run", "register", Integer.toString(i), block == null && hall);
            campaignRows(x, ui, true);
            return;
        }
        ui.kv("civic.elect.phase", "@civic.phase.2", WARN);
        ui.kv("civic.elect.until", Integer.toString(e.endDay));
        boolean near = Elections.nearBooth(x.p, c);
        boolean voted = e.playerVotes.containsKey(x.p.getUUID());
        if (!x.resident()) ui.warn("civic.elect.need_pass");
        else if (voted) ui.p("civic.elect.voted");
        else if (!near) ui.warn("civic.elect.go_booth");
        else ui.p("civic.elect.ballot");
        ui.h("civic.elect.cands");
        boolean can = x.resident() && near && !voted;
        for (int i = 0; i < e.cands.size(); i++) {
            Candidate cd = e.cands.get(i);
            ui.cand(cd.name, cd.platform, tagOf(cd), cd.disqualified ? "" : "civic.btn.vote", "vote", Integer.toString(i), can && !cd.disqualified);
        }
        campaignRows(x, ui, false);
        if (Government.isRuler(x.g, x.p) && Elections.isCandidate(c, x.p.getUUID())) {
            Candidate me = null;
            for (Candidate cd : e.cands) if (x.p.getUUID().equals(cd.player)) me = cd;
            int cap = Math.max(20, e.expected / 2);
            ui.sp();
            ui.h("civic.fraud.h");
            ui.p("civic.fraud.help");
            ui.kv("civic.fraud.liq", f0(c.liquidity), c.liquidity > 5 ? GOOD : WARN);
            ui.kv("civic.fraud.done", (me == null ? 0 : me.stuffed) + " / " + cap);
            int[] amounts = {10, 30, 80};
            CompoundTag[] bs = new CompoundTag[amounts.length];
            for (int i = 0; i < amounts.length; i++) {
                bs[i] = UI.b("civic.fraud.btn", "stuff", Integer.toString(amounts[i]), c.liquidity >= Math.ceil(amounts[i] / 4.0D), Integer.toString(amounts[i]), Integer.toString((int) Math.ceil(amounts[i] / 4.0D)));
            }
            ui.strip(bs);
            ui.warn("civic.fraud.risk");
        } else if (pe.city.equals(x.key) && Elections.isCandidate(c, x.p.getUUID())) {
            ui.sp();
            ui.p("civic.elect.you_run");
        }
    }

    private static String tagOf(Candidate cd) {
        if (cd.disqualified) return "civic.cand.dq";
        return cd.incumbent ? "civic.cand.inc" : "";
    }

    private static void campaignRows(Ctx x, UI ui, boolean registration) {
        if (!x.resident()) return;
        Election e = x.c.election;
        int used = x.pe.campElection == e.id ? x.pe.campUsed : 0;
        ui.sp();
        ui.h("civic.camp.h");
        ui.p("civic.camp.help", money(Elections.campaignFee(x.prof)), Integer.toString(3 - used));
        CompoundTag[] bs = new CompoundTag[3];
        for (int i = 0; i < 3; i++) bs[i] = UI.b("civic.camp.btn", "campaign", Integer.toString(i), used < 3 && Economy.has(x.p, Elections.campaignFee(x.prof)), "@civic.class." + i);
        ui.strip(bs);
    }

    // ---------------------------------------------------------------- tab: the budget

    private static String tabRule(Ctx x, UI ui, String sub) {
        City c = x.c;
        GrowthData.Growth g = x.g;
        if (!sub.equals("tax") && !sub.equals("order")) sub = "fund";
        ui.strip(UI.b("civic.sub.fund", "nav", "rule:fund", !sub.equals("fund")), UI.b("civic.sub.tax", "nav", "rule:tax", !sub.equals("tax")),
            UI.b("civic.sub.order", "nav", "rule:order", !sub.equals("order")));
        double pop = Civic.population(x.prof, g, c);
        long forecast = Rules.forecast(x.prof, g, c);
        ui.kv("civic.city.treasury", money(g.treasury));
        ui.kv("civic.rule.forecast", (forecast >= 0 ? "+" : "") + money(forecast).replace("$-", "-$"), forecast >= 0 ? GOOD : BAD);
        if (c.paidRatio < 0.99F) ui.warn("civic.rule.underpaid", f0(c.paidRatio * 100));
        if (!Government.isRuler(g, x.p)) ui.p("civic.rule.op");
        switch (sub) {
            case "fund" -> {
                ui.h("civic.rule.fund");
                ui.p("civic.rule.fund_help");
                for (int s = 0; s < CivicData.SECTORS; s++) {
                    ui.pm("civic.sector." + s, c.fund[s] + "/10 · " + money(Rules.sectorCost(s, x.prof, c, pop)), "fund", Integer.toString(s), c.fund[s] > 0, c.fund[s] < 10);
                }
                ui.sp();
                ui.h("civic.rule.tower_title");
                ui.p("civic.rule.tower_help");
                ui.btn("civic.rule.tower", "tower", "", Government.isRuler(g, x.p) && g.treasury >= Tuning.TOWER_COST, money(Tuning.TOWER_COST));
                ui.sp();
                ui.h("civic.rule.treasury");
                ui.p("civic.rule.embezzle_help");
                ui.strip(UI.b("civic.rule.embezzle", "embezzle", "500", Government.isRuler(g, x.p) && g.treasury >= 500, "$500"),
                    UI.b("civic.rule.embezzle", "embezzle", "3000", Government.isRuler(g, x.p) && g.treasury >= 3000, "$3000"));
            }
            case "tax" -> {
                ui.h("civic.rule.tax");
                ui.p("civic.rule.tax_help");
                for (int i = 0; i < 3; i++) {
                    int max = i == 0 ? 30 : 40;
                    ui.pm("civic.rule.taxrow", c.taxClass[i] + "%", "taxc", Integer.toString(i), c.taxClass[i] > 0, c.taxClass[i] < max, "@civic.class." + i);
                }
                ui.kv("civic.rule.avg", Rules.avgTax(c) + "%");
                if (Rules.avgTax(c) > 20) ui.warn("civic.rule.tax_warn");
            }
            default -> {
                ui.h("civic.rule.police");
                ui.pm("civic.rule.police_level", "@civic.police." + c.police, "police", "p", c.police > 0, c.police < 4);
                ui.p("civic.police." + c.police + ".d");
                ui.bar("civic.k.order", c.order, level(c.order), f0(c.order));
                ui.bar("civic.k.unrest", c.unrest, inverse(c.unrest), f0(c.unrest));
                ui.bar("civic.k.fear", c.fear, c.fear > 40 ? BAD : GRAY, f0(c.fear));
                ui.sp();
                ui.h("civic.rule.laws");
                for (int i = 0; i < CivicData.LAWS; i++) {
                    boolean on = (c.laws & (1 << i)) != 0;
                    ui.btnv("civic.law." + i, on ? "@civic.on" : "@civic.off", "law", Integer.toString(i), true, on ? GOOD : GRAY);
                }
                ui.p("civic.rule.laws_help");
            }
        }
        if (Government.isRuler(g, x.p)) {
            ui.sp();
            ui.btn("civic.rule.resign", "resign", "", true);
        }
        return sub;
    }

    // ---------------------------------------------------------------- tab: the government

    private static String tabPosts(Ctx x, UI ui, String sub) {
        City c = x.c;
        GrowthData.Growth g = x.g;
        int pick = -1;
        if (sub.startsWith("f")) pick = num(sub.substring(1));
        if (pick < 0 || pick >= CivicData.POSTS) {
            sub = "";
            pick = -1;
        }
        if (pick >= 0) {
            ui.h("civic.posts.friend", "@civic.post." + pick);
            ui.p("civic.posts.friend_help", Integer.toString(Math.round(Tuning.TRUST_TO_POST)));
            PlayerData.Profile pr = PlayerData.get(x.p.server).profile(x.p.getUUID());
            int shown = 0;
            for (PlayerData.Contact ct : pr.contacts.values()) {
                Entity e = Levels.findEntity(x.p.server, ct.citizen);
                int trust = e instanceof CitizenEntity ce ? (int) ce.getTrust(x.p.getUUID()) : -1;
                boolean busy = false;
                for (CivicData.Post po : c.posts) busy |= ct.citizen.equals(po.holder);
                boolean ok = trust >= Tuning.TRUST_TO_POST && !busy;
                ui.btnv("=" + ct.name, busy ? "@civic.posts.busy" : trust < 0 ? "@civic.posts.far" : "♥ " + trust, "post_friend", pick + ":" + ct.citizen, ok, ok ? GOOD : GRAY);
                shown++;
            }
            if (shown == 0) ui.warn("civic.posts.no_friends");
            ui.sp();
            ui.btn("civic.back", "nav", "posts:", true);
            return sub;
        }
        ui.h("civic.posts.h");
        ui.p("civic.posts.help");
        ui.bar("civic.k.liquidity", c.liquidity, c.liquidity > 20 ? GOOD : GRAY, f0(c.liquidity));
        ui.bar("civic.k.corruption", c.corruption, inverse(c.corruption), f0(c.corruption));
        ui.btn("civic.posts.buy", "buyliq", "", g.treasury >= Rules.liquidityCost(g), money(Rules.liquidityCost(g)));
        ui.warn("civic.posts.buy_warn");
        ui.sp();
        int salary = 0;
        for (int i = 0; i < CivicData.POSTS; i++) {
            CivicData.Post po = c.posts[i];
            ui.kv("civic.post." + i, po.filled() ? (po.friend ? "★ " : "") + po.name : "@civic.posts.vacant", po.filled() ? (po.friend ? WARN : GOOD) : GRAY);
            ui.strip(UI.b("civic.posts.pro", "post_pro", Integer.toString(i), true), UI.b("civic.posts.fr", "nav", "posts:f" + i, true),
                UI.b("civic.posts.fire", "post_dismiss", Integer.toString(i), po.filled()));
            if (po.filled()) salary += Tuning.POST_SALARY;
        }
        ui.kv("civic.posts.salary", money(salary), GRAY);
        return sub;
    }

    // ---------------------------------------------------------------- tab: rallies

    private static void tabProt(Ctx x, UI ui) {
        City c = x.c;
        ui.h("civic.prot.h");
        ui.bar("civic.k.unrest", c.unrest, inverse(c.unrest), f0(c.unrest));
        ui.bar("civic.k.approval", c.approval, level(c.approval), f0(c.approval));
        Protest pr = c.activeProtest();
        if (pr == null) {
            ui.p("civic.prot.none");
        } else {
            ui.kv("civic.prot.cause", "@civic.cause." + pr.cause, WARN);
            ui.kv("civic.prot.size", Integer.toString(pr.size));
            ui.kv("civic.prot.stage", pr.stage == 0 ? "@civic.prot.stage0" : "@civic.prot.stage1", pr.stage == 0 ? WARN : BAD);
            if (pr.stage == 0) {
                ui.p("civic.prot.apply_help");
                if (pr.handled) {
                    ui.kv("civic.prot.decision", pr.permitted ? "@civic.act.0" : "@civic.act.1", GRAY);
                }
                ui.strip(UI.b("civic.act.0", "prot", pr.id + ":" + Rules.ALLOW, true), UI.b("civic.act.1", "prot", pr.id + ":" + Rules.BAN, true));
            } else {
                ui.p("civic.prot.on_help");
                ui.strip(UI.b("civic.act.2", "prot", pr.id + ":" + Rules.IGNORE, true), UI.b("civic.act.3", "prot", pr.id + ":" + Rules.DISPERSE, true));
                ui.strip(UI.b("civic.act.4", "prot", pr.id + ":" + Rules.CRACKDOWN, true), UI.b("civic.act.5", "prot", pr.id + ":" + Rules.CONCEDE, true));
                ui.warn("civic.prot.crack_warn");
            }
        }
        ui.sp();
        ui.kv("civic.prot.dead", Integer.toString(c.protestDead), c.protestDead > 0 ? BAD : GRAY);
        ui.kv("civic.prot.overthrown", Integer.toString(c.overthrown), c.overthrown > 0 ? BAD : GRAY);
    }

    // ---------------------------------------------------------------- tab: building

    private static String tabBuild(Ctx x, UI ui, String sub) {
        GrowthData.Growth g = x.g;
        ui.h("civic.build.h");
        ui.kv("civic.city.treasury", x.p.isCreative() ? "@civic.free" : money(g.treasury));

        ui.sp();
        ui.h("civic.build.planner");
        ui.p("civic.build.planner_help");
        ui.btn("civic.build.open_map", "planner", "", x.governs());
        return "";
    }
}
