package com.maniaccity.civic;

import com.maniaccity.Tuning;
import com.maniaccity.civic.CivicData.Candidate;
import com.maniaccity.civic.CivicData.City;
import com.maniaccity.civic.CivicData.Election;
import com.maniaccity.civic.CivicData.Person;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.mechanic.Government;
import com.maniaccity.mechanic.GrowthMechanic;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.CityProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * === ELECTIONS ===
 * The calendar: the vote is announced in the phone mail, residents may register as candidates for three days (respect,
 * popularity and a fee are needed), then voting lasts three days. Booths appear on the streets and the citizens really walk to
 * them; the rest of the city is counted in bulk by class, so a small city has few votes. Every class likes some platforms more than
 * others, the sitting ruler is judged by what he did, and a ruler with enough liquidity can stuff the ballot box (and be caught).
 */
public final class Elections {
    private Elections() {}

    public static final String[] PLATFORMS = {"order", "social", "market", "growth", "populist"};
    private static final int M_ANNOUNCE = 1, M_REG_LAST = 2, M_VOTING = 4, M_VOTE_LAST = 8;
    private static final int[] TURNOUT = {45, 65, 60};
    private static final int BOOTH_SPACING = 28;

    public static int candidateFee(CityProfile prof) {
        return Tuning.CANDIDATE_FEE * (1 + prof.tier);
    }

    public static int passportFee(CityProfile prof) {
        return Tuning.PASSPORT_FEE * (1 + prof.tier);
    }

    public static int campaignFee(CityProfile prof) {
        return Tuning.CAMPAIGN_FEE * (1 + prof.tier);
    }

    public static int turnoutPercent(City c, int cls) {
        float v = TURNOUT[cls];
        if (cls == Civic.POOR) v -= c.ghetto * 0.15F;
        if (c.unrest > 60.0F) v -= 8;
        if (c.approval > 60.0F) v += 6;
        if (c.fear > 20.0F) v -= 10;
        return Math.round(Math.max(15.0F, Math.min(90.0F, v)));
    }

    public static boolean votesFreely(CityProfile prof) {
        return prof.regime == CityProfile.Regime.DEMOCRACY || prof.regime == CityProfile.Regime.REPUBLIC;
    }

    // ---------------------------------------------------------------- the calendar

    public static void step(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day) {
        Election e = c.election;
        String key = Civic.key(info);
        if (c.nextElection < 0) c.nextElection = day + Tuning.FIRST_ELECTION_DELAY;
        switch (e.phase) {
            case 0 -> {
                boolean vacancy = g.vacant && g.playerRuler == null && votesFreely(prof) && day - g.vacantDay >= 1;
                if (day >= c.nextElection || vacancy) announce(server, level, info, prof, g, c, day, vacancy && day < c.nextElection);
            }
            case 1 -> {
                if (day >= e.voteDay) startVoting(server, info, prof, g, c, day);
                else if (day >= e.voteDay - 1 && (e.mails & M_REG_LAST) == 0) {
                    e.mails |= M_REG_LAST;
                    Civic.mailResidents(server, key, "civic.mail.reg_last", Civic.cityName(info));
                }
            }
            default -> {
                if (day >= e.endDay) finish(server, level, info, prof, g, c, day);
                else if (day >= e.endDay - 1 && (e.mails & M_VOTE_LAST) == 0) {
                    e.mails |= M_VOTE_LAST;
                    Civic.mailResidents(server, key, "civic.mail.vote_last", Civic.cityName(info));
                }
            }
        }
        CivicData.get(server).setDirty();
    }

    private static List<Integer> otherPlatforms(Random r, int taken) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < CivicData.PLATFORMS; i++) if (i != taken) l.add(i);
        Collections.shuffle(l, r);
        return l;
    }

    public static void announce(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day, boolean emergency) {
        String key = Civic.key(info);
        List<Long> booths = new ArrayList<>(c.election.booths);
        Election e = new Election();
        e.booths.addAll(booths);
        c.election = e;
        e.phase = 1;
        e.id = ((long) key.hashCode() << 16) ^ (++c.electionSeq);
        e.announceDay = day;
        e.voteDay = day + Tuning.REG_DAYS;
        e.endDay = e.voteDay + Tuning.VOTE_DAYS;
        e.emergency = emergency;
        Random r = new Random(e.id ^ info.seed());
        int taken = -1;
        if (g.ruler != null && (c.approval >= 35.0F || prof.policeState() || prof.regime == CityProfile.Regime.MONARCHY)) {
            Candidate inc = new Candidate();
            inc.name = c.rulerName.isEmpty() ? Civic.randomName(r) : c.rulerName;
            inc.platform = c.rulerPlatform >= 0 ? c.rulerPlatform : r.nextInt(CivicData.PLATFORMS);
            inc.incumbent = true;
            e.cands.add(inc);
            taken = inc.platform;
        }
        int rivals = prof.tier >= 1 ? 3 : 2;
        List<Integer> plats = otherPlatforms(r, taken);
        for (int i = 0; i < rivals && i < plats.size(); i++) {
            Candidate n = new Candidate();
            n.name = Civic.randomName(r);
            n.platform = plats.get(i);
            e.cands.add(n);
        }
        String name = Civic.cityName(info);
        Civic.mailResidents(server, key, emergency ? "civic.mail.election_early" : "civic.mail.election", name,
            Integer.toString(Tuning.REG_DAYS), Integer.toString(candidateFee(prof)),
            Integer.toString(Math.round(Tuning.CANDIDATE_RESPECT)), Integer.toString(Math.round(Tuning.CANDIDATE_POPULARITY)));
        Government.notifyNear(level, info, Component.translatable("civic.msg.election", name));
    }

    private static void startVoting(MinecraftServer server, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day) {
        Election e = c.election;
        e.phase = 2;
        double pop = Civic.population(prof, g, c);
        double exp = pop * (c.poor * turnoutPercent(c, 0) + c.middle * turnoutPercent(c, 1) + c.rich * turnoutPercent(c, 2)) / 100.0D;
        e.expected = (int) Math.max(3L, Math.round(exp));
        e.npcVotes = 0;
        if (e.booths.isEmpty()) {
            int count = Math.max(3, Math.min(8, (int) (pop / 40.0D)));
            for (BlockPos b : boothSpots(info, count)) e.booths.add(b.asLong());
        }
        for (int i = 0; i < e.cands.size(); i++) {
            Candidate cd = e.cands.get(i);
            if (cd.player != null) e.playerVotes.put(cd.player, i);       // a candidate votes for himself
        }
        e.mails |= M_VOTING;
        Civic.mailResidents(server, Civic.key(info), "civic.mail.voting", Civic.cityName(info), Integer.toString(Tuning.VOTE_DAYS));
    }

    // ---------------------------------------------------------------- the counting

    private static double mentality(CityProfile prof, int platform) {
        double v = 0.0D;
        if (prof.german()) {
            if (platform == 0) v += 0.08D;
            if (platform == 4) v -= 0.08D;
        }
        if (prof.tier == 0) {
            if (platform == 1 || platform == 4) v += 0.06D;
            if (platform == 2) v -= 0.06D;
        }
        if (prof.tier == 2) {
            if (platform == 2) v += 0.06D;
            if (platform == 1) v -= 0.04D;
        }
        return v;
    }

    /** How much a voter of a class likes a candidate, 0..1. */
    public static double appeal(MinecraftServer server, CityProfile prof, City c, Candidate cd, int cls) {
        double base = Rules.APPEAL[cd.platform][cls];
        if (cd.player != null) {
            double rep = CivicData.get(server).person(cd.player).rep[cls] / 100.0D;
            base = 0.40D * base + 0.60D * Math.min(1.0D, rep * 1.4D);
        }
        if (cd.incumbent) {
            base += (c.appr[cls] - 50.0D) / 100.0D * 0.9D;
            if (prof.regime == CityProfile.Regime.MONARCHY) base += 0.25D;
            if (prof.regime == CityProfile.Regime.DICTATORSHIP) base += 0.20D;
        }
        base += mentality(prof, cd.platform);
        return Math.max(0.0D, Math.min(1.0D, base));
    }

    private static double[] prefs(MinecraftServer server, CityProfile prof, City c, int cls) {
        List<Candidate> cs = c.election.cands;
        double[] p = new double[cs.size()];
        double sum = 0.0D;
        for (int i = 0; i < p.length; i++) {
            if (cs.get(i).disqualified) continue;
            p[i] = Math.exp(appeal(server, prof, c, cs.get(i), cls) * 4.0D);
            sum += p[i];
        }
        if (sum > 0.0D) for (int i = 0; i < p.length; i++) p[i] /= sum;
        return p;
    }

    /** A citizen reached the booth and votes. */
    public static void castNpc(MinecraftServer server, CityInfo info, CitizenEntity who) {
        City c = Civic.city(server, info);
        Election e = c.election;
        if (e.phase != 2 || e.cands.isEmpty()) return;
        int cls = Civic.classOf(who);
        if (cls < 0) return;
        double[] p = prefs(server, CityProfile.of(info), c, cls);
        double roll = who.getRandom().nextDouble();
        int pick = 0;
        double acc = 0.0D;
        for (int i = 0; i < p.length; i++) {
            acc += p[i];
            if (roll <= acc) {
                pick = i;
                break;
            }
        }
        e.cands.get(pick).real++;
        e.npcVotes++;
        CivicTasks.markVoted(who, e.id);
        if (who.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, who.getX(), who.getY() + 1.8D, who.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.0D);
        }
        CivicData.get(server).setDirty();
    }

    private static void finish(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int day) {
        Election e = c.election;
        CivicData data = CivicData.get(server);
        String key = Civic.key(info);
        String cityName = Civic.cityName(info);
        int n = e.cands.size();
        if (n == 0) {
            Candidate x = new Candidate();
            x.name = Civic.randomName(new Random(e.id));
            x.platform = 3;
            e.cands.add(x);
            n = 1;
        }
        int[] votes = new int[n];
        int bulkTotal = Math.max(0, e.expected - e.npcVotes - e.playerVotes.size());
        double[] bulk = new double[n];
        double[] shares = {c.poor * turnoutPercent(c, 0), c.middle * turnoutPercent(c, 1), c.rich * turnoutPercent(c, 2)};
        double shareSum = shares[0] + shares[1] + shares[2];
        Random r = new Random(e.id ^ 0x71E5L);
        for (int cls = 0; cls < 3; cls++) {
            double[] p = prefs(server, prof, c, cls);
            double amount = shareSum <= 0.0D ? 0.0D : bulkTotal * shares[cls] / shareSum;
            for (int i = 0; i < n; i++) bulk[i] += amount * p[i] * (0.95D + 0.10D * r.nextDouble());
        }
        for (int i = 0; i < n; i++) {
            Candidate cd = e.cands.get(i);
            votes[i] = cd.real + (int) Math.round(bulk[i]) + cd.stuffed;
        }
        for (int idx : e.playerVotes.values()) if (idx >= 0 && idx < n) votes[idx]++;
        int total = 0;
        for (int v : votes) total += v;
        // a police state counts its own way
        if (prof.policeState()) {
            for (int i = 0; i < n; i++) if (e.cands.get(i).incumbent && e.cands.get(i).player == null) votes[i] += Math.round(total * 0.25F);
        }
        // the ballot box is checked: stuffed ballots may be found
        for (int i = 0; i < n; i++) {
            Candidate cd = e.cands.get(i);
            if (cd.stuffed <= 0 || cd.player == null) continue;
            int others = Math.max(1, total - cd.stuffed);
            double chance = 0.10D + 0.5D * cd.stuffed / others + cd.stuffed * 0.001D - 0.10D * c.liquidity / 100.0D;
            CivicData.Post comm = c.posts[CivicData.P_COMMISSION], press = c.posts[CivicData.P_PRESS];
            if (comm.filled()) chance += comm.friend ? -0.15D : 0.15D;
            if (press.filled() && press.friend) chance -= 0.05D;
            chance = Math.max(0.03D, Math.min(0.95D, chance));
            if (r.nextDouble() < chance) {
                cd.disqualified = true;
                votes[i] = 0;
                caught(server, info, c, cd, day);
            }
        }
        int best = -1;
        for (int i = 0; i < n; i++) {
            if (e.cands.get(i).disqualified) continue;
            if (best < 0 || votes[i] > votes[best]) best = i;
        }
        if (best < 0) {
            best = 0;
            e.cands.get(0).disqualified = false;
        }
        Candidate w = e.cands.get(best);
        total = 0;
        for (int i = 0; i < n; i++) if (!e.cands.get(i).disqualified) total += votes[i];
        c.lastWinner = w.name;
        c.lastVotes = votes[best];
        c.lastTotal = total;
        install(server, level, info, prof, g, c, w, day);
        // letters
        Civic.mailResidents(server, key, "civic.mail.result", cityName, w.name, Integer.toString(votes[best]), Integer.toString(total));
        for (Candidate cd : e.cands) {
            if (cd.player == null || cd.disqualified) continue;
            Civic.mail(server, cd.player, cd == w ? "civic.mail.won" : "civic.mail.lost", cityName, Integer.toString(votes[e.cands.indexOf(cd)]), Integer.toString(total));
            if (cd != w) {
                Person pe = data.person(cd.player);
                pe.respect = Math.max(0.0F, pe.respect - 3.0F);
            }
        }
        Government.notifyNear(level, info, Component.translatable("civic.msg.result", cityName, w.name));
        // the election is over; booths are cleared by maintain()
        List<Long> booths = new ArrayList<>(e.booths);
        Election done = new Election();
        done.booths.addAll(booths);
        c.election = done;
        c.nextElection = day + Tuning.TERM_DAYS;
        data.setDirty();
    }

    private static void caught(MinecraftServer server, CityInfo info, City c, Candidate cd, int day) {
        if (cd.player == null) return;
        Person pe = CivicData.get(server).person(cd.player);
        pe.respect = Math.max(0.0F, pe.respect - 40.0F);
        for (int i = 0; i < 3; i++) pe.rep[i] = Math.max(0.0F, pe.rep[i] - 30.0F);
        pe.banUntil = day + Tuning.BAN_AFTER_FRAUD_DAYS;
        CityData.get(server).addSuspicion(cd.player, 40.0F);
        c.unrest = Math.min(100.0F, c.unrest + 25.0F);
        c.approval = Math.max(0.0F, c.approval - 15.0F);
        c.corruption = Math.min(100.0F, c.corruption + 10.0F);
        Civic.mail(server, cd.player, "civic.mail.fraud", Civic.cityName(info));
        Civic.mailResidents(server, Civic.key(info), "civic.mail.fraud_news", Civic.cityName(info), cd.name);
    }

    private static void retireNpc(MinecraftServer server, GrowthData.Growth g) {
        if (g.ruler == null) return;
        Entity e = Levels.findEntity(server, g.ruler);
        if (e instanceof CitizenEntity ce && ce.isAlive()) ce.setProfession(Professions.CIVILIAN);
        g.ruler = null;
    }

    private static void install(MinecraftServer server, ServerLevel level, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, Candidate w, int day) {
        if (w.player != null) {
            boolean reelected = w.player.equals(g.playerRuler);
            retireNpc(server, g);
            g.playerRuler = w.player;
            g.vacant = false;
            c.knownRuler = null;
            c.rulerName = w.name;
            c.rulerPlatform = w.platform;
            if (!reelected) {
                Rules.applyPlatform(c, w.platform, prof);
                for (int i = 0; i < CivicData.POSTS; i++) Rules.dismiss(c, i);
                c.liquidity = 0.0F;
            }
        } else {
            if (g.playerRuler != null) {
                Civic.mail(server, g.playerRuler, "civic.mail.lost_office", Civic.cityName(info));
                g.playerRuler = null;
                for (int i = 0; i < CivicData.POSTS; i++) Rules.dismiss(c, i);
                c.liquidity = 0.0F;
            }
            boolean stays = w.incumbent && g.ruler != null;
            if (!stays) {
                retireNpc(server, g);
                g.vacant = true;
                g.vacantDay = day - 10;
                GrowthMechanic.spawnRuler(level, info, prof, g);
                if (g.ruler != null && Levels.findEntity(server, g.ruler) instanceof CitizenEntity ce) ce.setBaseName(w.name);
                c.knownRuler = g.ruler;
                c.rulerName = w.name;
                c.rulerPlatform = w.platform;
                Rules.applyPlatform(c, w.platform, prof);
            }
        }
        c.termStart = day;
        c.termNo++;
        GrowthData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- booths

    /** The places for the booths: sidewalk tiles along the streets, near the centre first, spread out. */
    public static List<BlockPos> boothSpots(CityInfo info, int count) {
        List<int[]> cand = new ArrayList<>();
        int s = CityInfo.SIZE;
        for (int i = 0; i < CityLayout.GRID + 1; i++) {
            int p = CityLayout.PITCH * i;
            for (int k = 0; k < CityLayout.GRID; k++) {
                int u0 = CityLayout.PITCH * k + 5;
                for (int off : new int[]{8, 20}) {
                    int t = u0 + off;
                    for (int side : new int[]{p + 5, p - 1}) {
                        if (side < 0 || side >= s || t >= s) continue;
                        cand.add(new int[]{side, t});
                        cand.add(new int[]{t, side});
                    }
                }
            }
        }
        double mid = s / 2.0D;
        cand.sort((a, b) -> Double.compare(Math.hypot(a[0] - mid, a[1] - mid), Math.hypot(b[0] - mid, b[1] - mid)));
        List<BlockPos> out = new ArrayList<>();
        for (int[] c : cand) {
            if (out.size() >= count) break;
            BlockPos pos = new BlockPos(info.ox() + c[0], info.gy(), info.oz() + c[1]);
            boolean far = true;
            for (BlockPos o : out) if (Math.hypot(o.getX() - pos.getX(), o.getZ() - pos.getZ()) < BOOTH_SPACING) far = false;
            if (far) out.add(pos);
        }
        return out;
    }

    /** Puts a booth on every spot that is loaded and free, and takes them away when the voting is over. */
    public static void maintain(ServerLevel level, City c) {
        Election e = c.election;
        if (e.booths.isEmpty()) return;
        net.minecraft.world.level.block.Block booth = ModBlocks.VOTING_BOOTH.get();
        if (e.phase == 2) {
            for (int i = 0; i < e.booths.size(); i++) {
                BlockPos pos = BlockPos.of(e.booths.get(i));
                if (!level.isLoaded(pos) || level.getBlockState(pos).is(booth)) continue;
                BlockPos spot = freeSpot(level, pos);
                if (spot == null) continue;
                level.setBlock(spot, booth.defaultBlockState(), 3);
                e.booths.set(i, spot.asLong());
            }
        } else {
            for (int i = e.booths.size() - 1; i >= 0; i--) {
                BlockPos pos = BlockPos.of(e.booths.get(i));
                if (!level.isLoaded(pos)) continue;
                if (level.getBlockState(pos).is(booth)) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                e.booths.remove(i);
            }
        }
    }

    @Nullable
    private static BlockPos freeSpot(ServerLevel level, BlockPos pos) {
        for (int dx = 0; dx <= 2; dx++) {
            for (int dz = 0; dz <= 2; dz++) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    BlockPos p = pos.offset(dx * sx, 0, dz * sx);
                    if (!level.isLoaded(p)) continue;
                    BlockState st = level.getBlockState(p);
                    if ((st.isAir() || st.canBeReplaced()) && !level.getBlockState(p.below()).isAir()) return p;
                }
            }
        }
        return null;
    }

    public static boolean nearBooth(ServerPlayer p, City c) {
        if (c.election.phase != 2) return false;
        for (long l : c.election.booths) {
            BlockPos b = BlockPos.of(l);
            if (p.distanceToSqr(b.getX() + 0.5D, b.getY() + 0.5D, b.getZ() + 0.5D) < 36.0D) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- what a player can do

    public static boolean isCandidate(City c, UUID id) {
        for (Candidate cd : c.election.cands) if (id.equals(cd.player) && !cd.disqualified) return true;
        return false;
    }

    /** Returns a language key: why the player cannot stand for election right now, or null when they can. */
    @Nullable
    public static String registrationBlock(ServerPlayer p, CityInfo info, CityProfile prof, City c) {
        MinecraftServer server = p.server;
        Person pe = CivicData.get(server).person(p.getUUID());
        int day = Civic.day(server);
        if (!pe.city.equals(Civic.key(info))) return "civic.fb.no_passport";
        if (c.election.phase != 1) return "civic.fb.not_registration";
        if (isCandidate(c, p.getUUID())) return "civic.fb.already";
        if (day - pe.since < Tuning.PASSPORT_MIN_DAYS) return "civic.fb.need_days";
        if (pe.banUntil > day) return "civic.fb.banned_run";
        if (CityData.get(server).stars(p.getUUID()) >= 2) return "civic.fb.wanted";
        if (pe.respect < Tuning.CANDIDATE_RESPECT) return "civic.fb.need_respect";
        if (Civic.popularity(c, pe) < Tuning.CANDIDATE_POPULARITY) return "civic.fb.need_pop";
        if (!Economy.has(p, candidateFee(prof))) return "civic.fb.need_fee";
        return null;
    }

    public static String register(ServerPlayer p, CityInfo info, CityProfile prof, GrowthData.Growth g, City c, int platform) {
        String block = registrationBlock(p, info, prof, c);
        if (block != null) return block;
        if (platform < 0 || platform >= CivicData.PLATFORMS) return "civic.fb.bad";
        if (!Economy.take(p, candidateFee(prof))) return "civic.fb.need_fee";
        g.treasury += candidateFee(prof);
        Candidate cd = new Candidate();
        cd.name = p.getGameProfile().getName();
        cd.player = p.getUUID();
        cd.platform = platform;
        cd.incumbent = p.getUUID().equals(g.playerRuler);
        c.election.cands.add(cd);
        Civic.mailResidents(p.server, Civic.key(info), "civic.mail.candidate", cd.name, Civic.cityName(info));
        CivicData.get(p.server).setDirty();
        GrowthData.get(p.server).setDirty();
        return "civic.fb.registered";
    }

    /** Buys a campaign among one class: its sympathy for the player grows. */
    public static String campaign(ServerPlayer p, CityInfo info, CityProfile prof, City c, int cls) {
        MinecraftServer server = p.server;
        Person pe = CivicData.get(server).person(p.getUUID());
        if (!pe.city.equals(Civic.key(info))) return "civic.fb.no_passport";
        Election e = c.election;
        if (e.phase == 0) return "civic.fb.no_election";
        if (cls < 0 || cls > 2) return "civic.fb.bad";
        if (pe.campElection != e.id) {
            pe.campElection = e.id;
            pe.campUsed = 0;
        }
        if (pe.campUsed >= 3) return "civic.fb.camp_limit";
        if (!Economy.take(p, campaignFee(prof))) return "civic.fb.need_fee";
        pe.campUsed++;
        pe.rep[cls] = Math.min(100.0F, pe.rep[cls] + 6.0F);
        CivicData.get(server).setDirty();
        return "civic.fb.campaigned";
    }

    public static String vote(ServerPlayer p, CityInfo info, City c, int index) {
        MinecraftServer server = p.server;
        Person pe = CivicData.get(server).person(p.getUUID());
        Election e = c.election;
        if (e.phase != 2) return "civic.fb.not_voting";
        if (!pe.city.equals(Civic.key(info))) return "civic.fb.no_passport";
        if (!nearBooth(p, c)) return "civic.fb.no_booth";
        if (e.playerVotes.containsKey(p.getUUID())) return "civic.fb.voted";
        if (index < 0 || index >= e.cands.size() || e.cands.get(index).disqualified) return "civic.fb.bad";
        e.playerVotes.put(p.getUUID(), index);
        CivicData.get(server).setDirty();
        return "civic.fb.vote_ok";
    }

    /** The sitting ruler slips ballots into the box: each four ballots cost a point of liquidity. */
    public static String stuff(ServerPlayer p, CityInfo info, GrowthData.Growth g, City c, int amount) {
        Election e = c.election;
        if (e.phase != 2) return "civic.fb.not_voting";
        if (!p.getUUID().equals(g.playerRuler)) return "civic.fb.not_ruler";
        Candidate me = null;
        for (Candidate cd : e.cands) if (p.getUUID().equals(cd.player) && !cd.disqualified) me = cd;
        if (me == null) return "civic.fb.not_candidate";
        int cap = Math.max(20, e.expected / 2);
        if (me.stuffed + amount > cap) return "civic.fb.stuff_cap";
        float cost = (float) Math.ceil(amount / 4.0D);
        if (c.liquidity < cost) return "civic.fb.no_liquidity";
        c.liquidity -= cost;
        me.stuffed += amount;
        CivicData.get(p.server).setDirty();
        return "civic.fb.stuffed";
    }

    // ---------------------------------------------------------------- admin tools

    /** /city civic election start|vote|end: moves the calendar for testing. */
    public static void force(MinecraftServer server, ServerLevel level, CityInfo info, String what) {
        CityProfile prof = CityProfile.of(info);
        GrowthData.Growth g = GrowthData.get(server).of(info);
        City c = Civic.city(server, info);
        int day = Civic.day(server);
        switch (what) {
            case "start" -> {
                if (c.election.phase == 0) announce(server, level, info, prof, g, c, day, false);
            }
            case "vote" -> {
                if (c.election.phase == 0) announce(server, level, info, prof, g, c, day, false);
                if (c.election.phase == 1) startVoting(server, info, prof, g, c, day);
            }
            case "end" -> {
                if (c.election.phase == 0) announce(server, level, info, prof, g, c, day, false);
                if (c.election.phase == 1) startVoting(server, info, prof, g, c, day);
                if (c.election.phase == 2) finish(server, level, info, prof, g, c, day);
            }
            default -> {}
        }
        CivicData.get(server).setDirty();
    }
}
