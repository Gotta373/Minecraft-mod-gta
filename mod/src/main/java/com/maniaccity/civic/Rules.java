package com.maniaccity.civic;

import com.maniaccity.Tuning;
import com.maniaccity.civic.CivicData.City;
import com.maniaccity.civic.CivicData.Person;
import com.maniaccity.civic.CivicData.Post;
import com.maniaccity.civic.CivicData.Protest;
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
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * === THE RULE OF A CITY ===
 * The daily simulation of a city: what the ruler's budget, taxes, laws and police do to health, roads, housing, order and economy,
 * how the classes of people drift (a middle class that is squeezed turns poor, the rich get richer under low taxes and corruption
 * and leave when the poor become too many), how unrest grows into rallies and, in the end, into a revolt. The ruler is a player
 * or an NPC; an NPC runs the city by the programme of the platform it was elected on. The world itself changes in Decay.
 */
public final class Rules {
    private Rules() {}

    /** What each class thinks of each platform (poor, middle, rich): order, social, market, growth, populist. */
    public static final float[][] APPEAL = {
        {0.30F, 0.55F, 0.70F}, {0.80F, 0.55F, 0.15F}, {0.20F, 0.50F, 0.85F}, {0.45F, 0.60F, 0.55F}, {0.75F, 0.50F, 0.20F}};

    private static final int[][] PLATFORM_FUND = {
        {5, 5, 5, 7, 3, 5}, {7, 5, 5, 4, 7, 4}, {4, 5, 5, 5, 3, 7}, {5, 6, 6, 4, 4, 7}, {6, 4, 4, 4, 8, 3}};
    private static final int[][] PLATFORM_TAX = {{7, 11, 16}, {4, 10, 28}, {8, 9, 8}, {6, 10, 16}, {2, 7, 20}};
    private static final int[] PLATFORM_POLICE = {3, 1, 2, 2, 2};
    private static final int[] PLATFORM_LAWS = {0, CivicData.L_FREE_MED | CivicData.L_MIN_WAGE, CivicData.L_PRIVATE, 0, CivicData.L_MIN_WAGE};

    public static final int ALLOW = 0, BAN = 1, IGNORE = 2, DISPERSE = 3, CRACKDOWN = 4, CONCEDE = 5;
    public static final int CAUSES = 5;                                  // wages, medicine, corruption, police, taxes

    private static float cl(float v, float lo, float hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    private static float cl100(float v) {
        return cl(v, 0.0F, 100.0F);
    }

    /** A new ruler governs by the programme of the platform he was elected on. */
    public static void applyPlatform(City c, int platform, @Nullable CityProfile prof) {
        int p = Math.floorMod(platform, CivicData.PLATFORMS);
        for (int i = 0; i < CivicData.SECTORS; i++) c.fund[i] = PLATFORM_FUND[p][i];
        for (int i = 0; i < 3; i++) c.taxClass[i] = PLATFORM_TAX[p][i];
        c.police = PLATFORM_POLICE[p];
        c.laws = PLATFORM_LAWS[p];
        if (prof != null && prof.policeState()) {
            c.police = Math.max(3, c.police);
            for (int i = 0; i < 3; i++) c.taxClass[i] += 6;
        }
    }

    public static int avgTax(City c) {
        return Math.round(c.poor * c.taxClass[0] + c.middle * c.taxClass[1] + c.rich * c.taxClass[2]);
    }

    // ---------------------------------------------------------------- money

    /** The tax the city collects each day: the rich pay the most per head, the poor the least. */
    public static long taxIncome(double pop, int wage, City c) {
        double rate = c.poor * c.taxClass[0] * 0.5D + c.middle * c.taxClass[1] + c.rich * c.taxClass[2] * 2.4D;
        double k = 0.85D + 0.03D * c.fund[CivicData.ECONOMY] + (c.law(CivicData.L_PRIVATE) ? 0.08D : 0.0D) - (c.law(CivicData.L_MIN_WAGE) ? 0.05D : 0.0D);
        return Math.round(pop * wage * rate / 100.0D * k * (0.7D + c.economy / 170.0D));
    }

    public static long sectorCost(int s, CityProfile prof, City c, double pop) {
        double scale = 0.6D + pop / 250.0D;
        double base = switch (s) {
            case CivicData.H -> 8 + (prof.hasHospital() ? 15 : 0);
            case CivicData.ROADS -> 6;
            case CivicData.HOUSING -> 6 + (prof.hasFire() ? 15 : 0);
            case CivicData.ORDER -> (6 + (prof.policeState() ? 45 : 0)) * (0.6D + 0.2D * c.police);
            case CivicData.SOCIAL -> 4;
            default -> 4;
        };
        double v = base * c.fund[s] / 5.0D * scale;
        if (s == CivicData.H && c.law(CivicData.L_FREE_MED)) v *= 1.3D;
        if (s == CivicData.ORDER && c.law(CivicData.L_CURFEW)) v += 5;
        return Math.round(v);
    }

    public static long sectorCosts(CityProfile prof, City c, double pop) {
        long sum = 0;
        for (int s = 0; s < CivicData.SECTORS; s++) sum += sectorCost(s, prof, c, pop);
        for (Post p : c.posts) if (p.filled()) sum += Tuning.POST_SALARY;
        return sum;
    }

    /**
     * Called by the daily budget of the city. income is what the taxes and the industry bring, builders what the building crews
     * cost. Returns {income, costs}. When the city cannot pay its budget the sectors are funded only in part (paidRatio), and that
     * is what makes the hospitals, roads and houses decay.
     */
    public static long[] budget(CityProfile prof, GrowthData.Growth g, City c, double pop, long income, long builders) {
        long leak = Math.round(income * c.corruption / 100.0D * 0.5D);
        long needed = sectorCosts(prof, c, pop) + leak;
        long avail = Math.max(0L, g.treasury) + income - builders;
        float ratio = needed <= 0 ? 1.0F : cl((float) ((double) Math.max(0L, avail) / needed), 0.0F, 1.0F);
        c.paidRatio = ratio;
        c.roadRepairs = (int) Math.floor(sectorCost(CivicData.ROADS, prof, c, pop) * ratio / 2.0D);
        c.houseRepairs = (int) Math.floor(sectorCost(CivicData.HOUSING, prof, c, pop) * ratio / 3.0D);
        g.tax = avgTax(c);
        return new long[]{income, builders + Math.round(needed * ratio)};
    }

    // ---------------------------------------------------------------- the day

    private static float postAdj(City c, int post) {
        Post p = c.posts[post];
        return !p.filled() ? 0.0F : p.friend ? -0.8F : 0.8F;
    }

    public static void daily(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day) {
        CivicData data = CivicData.get(server);
        double pop = Civic.population(prof, g, c);
        boolean playerRules = g.playerRuler != null;
        syncRuler(server, level, info, prof, g, c);
        if (!playerRules) npcAdjust(g, c);
        // effective funding of every sector, 0..10
        float[] f = new float[CivicData.SECTORS];
        for (int s = 0; s < f.length; s++) f[s] = c.fund[s] * c.paidRatio;
        f[CivicData.ORDER] += postAdj(c, CivicData.P_POLICE);
        f[CivicData.H] += postAdj(c, CivicData.P_HEALTH);
        f[CivicData.ECONOMY] += postAdj(c, CivicData.P_FINANCE);
        for (int s = 0; s < f.length; s++) f[s] = cl(f[s], 0.0F, 10.0F);
        float aus = c.austerity;
        c.health = cl100(c.health + (f[CivicData.H] - 4.0F) * 0.8F + (c.law(CivicData.L_FREE_MED) ? 0.9F : 0.0F) - aus * 0.12F);
        c.roads = cl100(c.roads + (f[CivicData.ROADS] - 4.2F) * 0.6F - 0.25F - aus * 0.08F);
        c.housing = cl100(c.housing + (f[CivicData.HOUSING] - 4.2F) * 0.6F - 0.25F - aus * 0.08F);
        c.order = cl100(c.order + (f[CivicData.ORDER] - 4.0F) * 0.8F + (c.police - 2) * 0.9F + (c.law(CivicData.L_CURFEW) ? 0.6F : 0.0F)
            - Math.max(0.0F, c.poor - 0.4F) * 4.0F - c.ghetto * 0.02F);
        c.economy = cl100(c.economy + (f[CivicData.ECONOMY] - 4.0F) * 0.7F + (c.law(CivicData.L_PRIVATE) ? 0.3F : 0.0F)
            - (c.law(CivicData.L_MIN_WAGE) ? 0.25F : 0.0F) - c.unrest * 0.01F - (c.rich < 0.04F ? 0.4F : 0.0F));
        c.austerity = Math.max(0.0F, c.austerity - 0.8F);
        // posts: friends bring liquidity and corruption, professionals bring order
        int friends = 0;
        for (int i = 0; i < CivicData.POSTS; i++) {
            Post p = c.posts[i];
            if (p.holder != null) {
                Entity e = Levels.findEntity(server, p.holder);
                if (e != null && !e.isAlive()) {
                    if (g.playerRuler != null) Civic.mail(server, g.playerRuler, "civic.mail.post_dead", p.name);
                    p.holder = null;
                    p.name = "";
                    p.friend = false;
                }
            }
            if (p.filled() && p.friend) friends++;
        }
        if (playerRules) c.liquidity = cl100(c.liquidity + 3.0F * friends);
        Post judge = c.posts[CivicData.P_JUDGE];
        c.corruption = cl100(c.corruption + friends * 1.2F + (judge.filled() && judge.friend ? 0.8F : 0.0F)
            - (judge.filled() && !judge.friend ? 1.2F : 0.0F) - 0.25F + (c.law(CivicData.L_PRIVATE) ? 0.3F : 0.0F));
        classes(server, info, prof, g, c, f, pop);
        approval(c, g, f);
        // a player in power is judged by the people: his own name follows the city
        if (playerRules) {
            Person pe = data.person(g.playerRuler);
            for (int i = 0; i < 3; i++) pe.rep[i] = cl100(pe.rep[i] + (c.appr[i] - 50.0F) * 0.04F);
            pe.respect = cl100(pe.respect + (c.approval - 50.0F) * 0.03F);
        }
        // unrest
        float target = 15.0F + (c.poor - 0.3F) * 90.0F + (100.0F - c.approval) * 0.45F + c.corruption * 0.25F - c.order * 0.1F
            - c.fear * 0.5F + c.grudge * 0.3F + (c.law(CivicData.L_CURFEW) ? 6.0F : 0.0F) - (c.law(CivicData.L_CENSOR) ? 5.0F : 0.0F);
        c.unrest = cl100(c.unrest + (cl100(target) - c.unrest) * 0.12F);
        c.fear = Math.max(0.0F, c.fear - 10.0F);
        c.grudge = Math.max(0.0F, c.grudge - 1.5F);
        // the ghetto spreads where the poor are many and the order is weak, even in a city that was built without one
        float gTarget = cl100((c.poor - 0.25F) * 160.0F + (60.0F - c.order) * 0.6F);
        c.ghetto += (gTarget - c.ghetto) * 0.05F;
        // sickness
        float ill = Math.max(0.0F, (55.0F - c.health) / 55.0F);
        float died = (float) (pop * ill * ill * 0.035D);
        c.pendingDeaths = Math.min(8.0F, c.pendingDeaths + died);
        c.deaths += Math.round(died);
        c.popFactor = Math.max(0.25F, c.popFactor - died / (float) (pop + 1.0D));
        if (c.approval > 55.0F && c.economy > 50.0F) c.popFactor = Math.min(1.35F, c.popFactor + 0.003F * (c.approval - 55.0F) / 45.0F);
        if (c.approval < 45.0F) c.popFactor = Math.max(0.25F, c.popFactor - 0.002F * (45.0F - c.approval) / 45.0F);
        // rally, revolt
        protests(server, level, info, prof, g, c, pop, day);
        revolt(server, level, info, prof, g, c, day);
        if (g.playerRuler != null && day % 5 == 0) {
            Civic.mail(server, g.playerRuler, "civic.mail.report", Integer.toString(Math.round(c.health)), Integer.toString(Math.round(c.order)),
                Integer.toString(Math.round(c.unrest)), Integer.toString(Math.round(c.approval)), Long.toString(Math.max(0L, g.treasury)));
        }
        data.setDirty();
    }

    /** An NPC ruler keeps the budget in balance: dearer when broke, cheaper when rich. */
    private static void npcAdjust(GrowthData.Growth g, City c) {
        if (c.paidRatio < 0.95F || g.treasury < 200L) {
            c.taxClass[1] = Math.min(25, c.taxClass[1] + 1);
            c.taxClass[2] = Math.min(35, c.taxClass[2] + 1);
        } else if (g.treasury > 6000L && c.taxClass[1] > 6) {
            c.taxClass[1]--;
        }
    }

    /** A head of state the city does not know yet (a new NPC after a death or a revolt) gets a name and a programme. */
    public static void syncRuler(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c) {
        if (g.ruler == null || g.ruler.equals(c.knownRuler)) return;
        c.knownRuler = g.ruler;
        java.util.Random r = new java.util.Random(g.ruler.getLeastSignificantBits());
        c.rulerPlatform = r.nextInt(CivicData.PLATFORMS);
        Entity e = Levels.findEntity(server, g.ruler);
        if (e instanceof CitizenEntity ce && !ce.getBaseName().isEmpty()) {
            c.rulerName = Civic.randomName(r);
            ce.setBaseName(c.rulerName);
        } else {
            c.rulerName = Civic.randomName(r);
        }
        applyPlatform(c, c.rulerPlatform, prof);
        if (c.nextElection < 0) c.nextElection = Civic.day(server) + Tuning.TERM_DAYS;
    }

    private static void classes(MinecraftServer server, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, float[] f, double pop) {
        float relief = (f[CivicData.SOCIAL] - 5.0F) * 0.004F + (f[CivicData.ECONOMY] - 5.0F) * 0.003F
            + (c.law(CivicData.L_FREE_MED) ? 0.002F : 0.0F) + (c.law(CivicData.L_MIN_WAGE) ? 0.003F : 0.0F);
        float burden = (c.taxClass[0] - 8) / 100.0F * 1.2F + (c.taxClass[1] - 12) / 100.0F;
        float corr = c.corruption / 100.0F * 0.01F;
        float m2p = c.middle * cl(0.002F + burden * 0.12F + corr - relief, 0.0F, 0.04F);
        float p2m = c.poor * cl(0.0015F + relief * 0.5F - burden * 0.05F - corr * 0.5F + (c.economy - 50.0F) / 100.0F * 0.01F, 0.0F, 0.04F);
        float m2r = c.middle * cl((20 - c.taxClass[2]) / 100.0F * 0.05F + corr + (f[CivicData.ECONOMY] - 5.0F) * 0.0008F, 0.0F, 0.02F);
        float r2m = c.rich * cl((c.taxClass[2] - 30) / 100.0F * 0.03F, 0.0F, 0.02F);
        float leave = c.rich * cl((c.poor - 0.45F) * 0.08F + (c.unrest - 50.0F) / 100.0F * 0.06F + (c.taxClass[2] - 40) / 100.0F * 0.05F, 0.0F, 0.06F);
        c.middle += -m2p + p2m - m2r + r2m;
        c.poor += m2p - p2m;
        c.rich += m2r - r2m - leave;
        c.poor = Math.max(0.01F, c.poor);
        c.middle = Math.max(0.01F, c.middle);
        c.rich = Math.max(0.0F, c.rich);
        float total = c.poor + c.middle + c.rich;
        if (leave > 0.0F) {
            c.popFactor = Math.max(0.25F, c.popFactor * (1.0F - leave));
            int gone = Math.round((float) pop * leave);
            c.emigrated += gone;
            c.pendingLeave = Math.min(6.0F, c.pendingLeave + gone);
            if (gone >= 3 && g.playerRuler != null) Civic.mail(server, g.playerRuler, "civic.mail.rich_left", Integer.toString(gone));
        }
        c.poor /= total;
        c.middle /= total;
        c.rich /= total;
    }

    private static void approval(City c, GrowthData.Growth g, float[] f) {
        boolean press = c.posts[CivicData.P_PRESS].filled();
        float poor = 50.0F + (c.health - 50.0F) * 0.3F + (f[CivicData.SOCIAL] - 5.0F) * 5.0F + (c.law(CivicData.L_MIN_WAGE) ? 8.0F : 0.0F)
            - (c.taxClass[0] - 8) * 0.8F - (c.unrest - 30.0F) * 0.2F + (c.law(CivicData.L_FREE_MED) ? 8.0F : 0.0F)
            - (c.law(CivicData.L_CURFEW) ? 5.0F : 0.0F) - (c.poor - 0.35F) * 40.0F;
        float mid = 50.0F + (c.roads - 50.0F) * 0.15F + (c.housing - 50.0F) * 0.15F + (c.order - 50.0F) * 0.2F - (c.taxClass[1] - 12) * 1.0F
            + (c.economy - 50.0F) * 0.2F - c.corruption * 0.3F - (c.law(CivicData.L_CURFEW) ? 4.0F : 0.0F);
        float rich = 50.0F + (c.order - 50.0F) * 0.3F + (c.economy - 50.0F) * 0.2F - (c.taxClass[2] - 20) * 0.8F
            + (c.law(CivicData.L_PRIVATE) ? 10.0F : 0.0F) + (c.police - 2) * 3.0F - c.unrest * 0.15F;
        if (c.law(CivicData.L_CENSOR)) {
            poor -= 3.0F;
            mid -= 3.0F;
        }
        if (press) {
            poor += 3.0F;
            mid += 3.0F;
            rich += 3.0F;
        }
        c.appr[0] = cl(poor, 5.0F, 95.0F);
        c.appr[1] = cl(mid, 5.0F, 95.0F);
        c.appr[2] = cl(rich, 5.0F, 95.0F);
        c.approval = c.poor * c.appr[0] + c.middle * c.appr[1] + c.rich * c.appr[2];
    }

    // ---------------------------------------------------------------- rallies

    private static int causeOf(City c) {
        if (c.poor > 0.45F || c.taxClass[0] > 18) return 0;
        if (c.health < 45.0F) return 1;
        if (c.corruption > 40.0F) return 2;
        if (c.police >= 3) return 3;
        return 4;
    }

    private static void protests(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, double pop, int day) {
        Protest act = c.activeProtest();
        if (act == null) {
            if (c.unrest > 38.0F) {
                float chance = (c.unrest - 35.0F) / 110.0F * (c.law(CivicData.L_RALLY_BAN) ? 1.3F : 1.0F);
                if (level.random.nextFloat() < chance) {
                    Protest p = new Protest();
                    p.id = ++c.protestSeq;
                    p.startDay = day;
                    p.size = Math.max(6, Math.min(80, Math.round((float) pop * c.unrest / 100.0F * 0.25F)));
                    p.cause = causeOf(c);
                    if (c.law(CivicData.L_RALLY_BAN)) {                    // nobody asks permission when rallies are banned
                        p.stage = 1;
                        p.size = Math.round(p.size * 1.2F);
                    }
                    c.protests.add(p);
                    while (c.protests.size() > 12) c.protests.remove(0);
                    String key = Civic.key(info);
                    if (g.playerRuler != null) {
                        Civic.mail(server, g.playerRuler, p.stage == 0 ? "civic.mail.rally_apply" : "civic.mail.rally_wild",
                            Integer.toString(p.size), "@civic.cause." + p.cause);
                    }
                    Civic.mailResidents(server, key, "civic.mail.rally_news", Integer.toString(p.size));
                }
            }
            return;
        }
        if (act.stage == 0) {                                                // the application was not decided: it is allowed
            if (!act.handled && g.playerRuler == null) npcRespond(server, level, info, prof, g, c, act);
            if (act.stage == 0) {
                act.permitted = !act.handled || act.permitted;
                act.stage = 1;
                act.days = 0;
            }
            return;
        }
        act.days++;
        c.unrest = cl100(c.unrest + (act.permitted ? -2.0F : 4.0F));
        if (act.days == 1 && g.playerRuler == null) npcRespond(server, level, info, prof, g, c, act);
        if (act.stage == 1 && act.days >= 2) end(server, level, info, g, c, act, IGNORE);
    }

    /** An NPC ruler answers a rally by his nature: a dictator shoots, a democrat pays or talks, a king sends the guard. */
    private static void npcRespond(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, Protest p) {
        p.handled = true;
        if (p.stage == 0) {
            p.permitted = !prof.policeState() && level.random.nextFloat() < 0.7F;
            return;
        }
        int act;
        if (prof.policeState()) act = c.order < 80.0F ? CRACKDOWN : DISPERSE;
        else if (prof.regime == CityProfile.Regime.MONARCHY) act = DISPERSE;
        else act = g.treasury >= 2500L ? CONCEDE : level.random.nextBoolean() ? DISPERSE : IGNORE;
        respond(server, level, info, g, c, null, p, act);
    }

    /** The ruler answers a rally. Returns a language key for the answer shown to the player. */
    public static String respond(MinecraftServer server, ServerLevel level, CityInfo info, GrowthData.Growth g, City c, @Nullable ServerPlayer by, Protest p, int action) {
        if (p.stage >= 2) return "civic.fb.protest_over";
        if (p.stage == 0) {
            if (action != ALLOW && action != BAN) return "civic.fb.protest_wait";
            p.permitted = action == ALLOW;
            p.handled = true;
            return p.permitted ? "civic.fb.allowed" : "civic.fb.banned";
        }
        if (action == ALLOW || action == BAN) return "civic.fb.protest_on";
        p.handled = true;
        end(server, level, info, g, c, p, action);
        return "civic.fb.protest_" + action;
    }

    private static void end(MinecraftServer server, ServerLevel level, CityInfo info, GrowthData.Growth g, City c, Protest p, int action) {
        p.stage = 2;
        int kills = 0;
        switch (action) {
            case DISPERSE -> {
                long cost = 40L + p.size * 4L;
                g.treasury = Math.max(0L, g.treasury - cost);
                float win = 0.45F + c.order / 200.0F + c.police * 0.06F;
                if (level.random.nextFloat() < win) {
                    c.unrest = cl100(c.unrest - 12.0F);
                    c.approval = cl100(c.approval - 2.0F);
                } else {
                    c.unrest = cl100(c.unrest + 8.0F);
                    c.approval = cl100(c.approval - 5.0F);
                }
            }
            case CRACKDOWN -> {
                kills = Math.max(1, Math.round(p.size * (0.1F + level.random.nextFloat() * 0.15F)));
                c.protestDead += kills;
                c.unrest = cl100(c.unrest - 35.0F);
                c.fear = cl100(c.fear + 60.0F);
                c.grudge = cl100(c.grudge + kills * 1.5F);
                c.approval = cl100(c.approval - 12.0F);
                for (int i = 0; i < 3; i++) c.appr[i] = cl(c.appr[i] - 8.0F, 5.0F, 95.0F);
                if (g.playerRuler != null) CityData.get(server).addSuspicion(g.playerRuler, 20.0F);
            }
            case CONCEDE -> {
                long cost = Math.max(300L, p.size * 15L);
                g.treasury = Math.max(0L, g.treasury - cost);
                c.fund[CivicData.SOCIAL] = Math.min(10, c.fund[CivicData.SOCIAL] + 1);
                c.unrest = cl100(c.unrest - 25.0F);
                c.approval = cl100(c.approval + 5.0F);
            }
            default -> {                                                    // nobody did anything
                if (p.permitted) {
                    c.unrest = cl100(c.unrest - 8.0F);
                    c.approval = cl100(c.approval - 2.0F);
                } else {
                    c.unrest = cl100(c.unrest + 6.0F);
                    c.approval = cl100(c.approval - 6.0F);
                }
            }
        }
        CivicTasks.endRally(level, info, g, kills, action == CRACKDOWN);
        if (g.playerRuler != null) {
            Civic.mail(server, g.playerRuler, "civic.mail.rally_end", "@civic.act." + action, Integer.toString(kills));
        }
        Civic.mailResidents(server, Civic.key(info), action == CRACKDOWN ? "civic.mail.rally_shot" : "civic.mail.rally_over", Integer.toString(kills));
        CivicData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- revolt

    private static void revolt(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day) {
        if (c.unrest >= 88.0F) c.revoltStreak++;
        else c.revoltStreak = Math.max(0, c.revoltStreak - 1);
        if (c.revoltStreak < 3 || c.order >= 45.0F) return;
        c.revoltStreak = 0;
        c.overthrown++;
        c.unrest = 45.0F;
        c.order = Math.max(c.order, 45.0F);
        c.approval = 50.0F;
        String key = Civic.key(info);
        String name = Civic.cityName(info);
        if (g.playerRuler != null) {
            UUID id = g.playerRuler;
            Person pe = CivicData.get(server).person(id);
            pe.respect = Math.max(0.0F, pe.respect - 50.0F);
            for (int i = 0; i < 3; i++) pe.rep[i] = Math.max(0.0F, pe.rep[i] - 40.0F);
            pe.banUntil = day + Tuning.TERM_DAYS * 2;
            CityData.get(server).addSuspicion(id, 35.0F);
            g.playerRuler = null;
            g.vacant = true;
            g.vacantDay = day - 10;
            Civic.mail(server, id, "civic.mail.overthrown", name);
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) sp.sendSystemMessage(Component.translatable("civic.msg.overthrown", name));
        } else if (g.ruler != null) {
            Entity e = Levels.findEntity(server, g.ruler);
            if (e instanceof CitizenEntity ce) ce.kill();
            g.ruler = null;
            g.vacant = true;
            g.vacantDay = day - 10;
        }
        c.knownRuler = null;
        for (Post p : c.posts) {
            p.holder = null;
            p.name = "";
            p.friend = false;
        }
        c.liquidity = 0.0F;
        c.nextElection = day + Tuning.TERM_DAYS;
        Civic.mailResidents(server, key, "civic.mail.revolt", name);
        com.maniaccity.mechanic.Government.notifyNear(level, info, Component.translatable("civic.msg.revolt", name));
    }

    // ---------------------------------------------------------------- the ruler's tools

    public static void setFund(City c, int sector, int delta) {
        if (sector < 0 || sector >= CivicData.SECTORS) return;
        c.fund[sector] = Math.max(0, Math.min(10, c.fund[sector] + delta));
    }

    public static void setTax(GrowthData.Growth g, City c, int cls, int delta) {
        if (cls < 0 || cls > 2) return;
        c.taxClass[cls] = Math.max(0, Math.min(cls == 0 ? 30 : 40, c.taxClass[cls] + delta));
        g.tax = avgTax(c);
    }

    public static void setPolice(City c, int delta) {
        c.police = Math.max(0, Math.min(4, c.police + delta));
    }

    public static void toggleLaw(City c, int index) {
        if (index < 0 || index >= CivicData.LAWS) return;
        c.laws ^= 1 << index;
    }

    /** Expensive liquidity bought out of the budget: the city pays, the hospitals and the roads feel it. */
    public static boolean buyLiquidity(GrowthData.Growth g, City c) {
        long cost = Math.max(Tuning.LIQUIDITY_PACK_COST, g.treasury / 12L);
        if (g.treasury < cost || c.liquidity >= 100.0F) return false;
        g.treasury -= cost;
        c.liquidity = cl100(c.liquidity + 10.0F);
        c.austerity += 8.0F;
        c.corruption = cl100(c.corruption + 3.0F);
        return true;
    }

    public static long liquidityCost(GrowthData.Growth g) {
        return Math.max(Tuning.LIQUIDITY_PACK_COST, g.treasury / 12L);
    }

    /** Puts a friend (or a professional) into a government post. */
    public static void appoint(City c, int post, @Nullable UUID friend, String name) {
        Post p = c.posts[post];
        p.holder = friend;
        p.name = name;
        p.friend = friend != null;
    }

    public static void dismiss(City c, int post) {
        Post p = c.posts[post];
        p.holder = null;
        p.name = "";
        p.friend = false;
    }

    /** The money the budget will make today, for the ruler's screen. */
    public static long forecast(CityProfile prof, GrowthData.Growth g, City c) {
        double pop = Civic.population(prof, g, c);
        int wage = switch (prof.tier) { case 0 -> 6; case 1 -> 14; default -> 28; };
        long biz = 30L * g.count(com.maniaccity.world.PlotBuilder.SHOP) + 25L * g.count(com.maniaccity.world.PlotBuilder.CAFE)
            + 35L * g.count(com.maniaccity.world.PlotBuilder.GARAGE) + 45L * g.count(com.maniaccity.world.PlotBuilder.OFFICE)
            + 50L * g.count(com.maniaccity.world.PlotBuilder.HOTEL) + 40L * g.count(com.maniaccity.world.PlotBuilder.CINEMA)
            + 70L * g.count(com.maniaccity.world.PlotBuilder.MALL) + 85L * g.count(com.maniaccity.world.PlotBuilder.BANK)
            + 90L * g.count(com.maniaccity.world.PlotBuilder.CASINO);
        long ind = 60L * (g.count(com.maniaccity.world.PlotBuilder.BRICKWORKS) + g.count(com.maniaccity.world.PlotBuilder.SAWMILL))
            + 90L * g.count(com.maniaccity.world.PlotBuilder.STEELWORKS);
        long income = taxIncome(pop, wage, c) + biz + ind + 25L * g.count(com.maniaccity.world.PlotBuilder.FARM);
        long builders = 15L * g.builders + 10L * g.count(com.maniaccity.world.PlotBuilder.BARRACKS);
        return income - builders - sectorCosts(prof, c, pop) - Math.round(income * c.corruption / 100.0D * 0.5D);
    }

    public static boolean isRuler(GrowthData.Growth g, UUID id) {
        return id.equals(g.playerRuler);
    }
}
