package com.maniaccity.civic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything civic: passports and reputation of the players, their mail, and for every city the state of the people
 * (health, roads, housing, class shares, unrest...), the budget and laws of the ruler, the government posts, protests and the
 * running election. Cities are keyed like GrowthData (dim|ox|oz). The money of the city itself stays in GrowthData.
 */
public class CivicData extends SavedData {
    private static final String NAME = "maniaccity_civic";

    public static final int SECTORS = 6;                       // health, roads, housing, order, social, economy
    public static final int H = 0, ROADS = 1, HOUSING = 2, ORDER = 3, SOCIAL = 4, ECONOMY = 5;
    public static final int POSTS = 6;                         // police chief, health minister, finance, judge, press secretary, election commission
    public static final int P_POLICE = 0, P_HEALTH = 1, P_FINANCE = 2, P_JUDGE = 3, P_PRESS = 4, P_COMMISSION = 5;
    public static final int L_CURFEW = 1, L_FREE_MED = 2, L_MIN_WAGE = 4, L_RALLY_BAN = 8, L_CENSOR = 16, L_PRIVATE = 32;
    public static final int LAWS = 6;
    public static final int PLATFORMS = 5;

    // ---------------------------------------------------------------- records

    /** The civic record of one player: a passport of one city, respect, how each class of people sees them. */
    public static class Person {
        public String city = "";
        public int since;
        public float respect;
        public final float[] rep = new float[3];               // poor, middle, rich
        public long donated;
        public int capDay = -1;
        public float donGain, helpGain;
        public int banUntil = -1;                              // cannot stand for election before this day
        public int campDay = -1, campUsed;                     // campaign bought for the election in progress
        public long campElection = -1;
        public final Map<String, Integer> traitor = new HashMap<>();   // city key -> day they were declared a traitor

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("City", city); t.putInt("Since", since); t.putFloat("Resp", respect);
            for (int i = 0; i < 3; i++) t.putFloat("Rep" + i, rep[i]);
            t.putLong("Don", donated); t.putInt("CapDay", capDay); t.putFloat("DG", donGain); t.putFloat("HG", helpGain);
            t.putInt("Ban", banUntil); t.putInt("CampDay", campDay); t.putInt("CampUsed", campUsed); t.putLong("CampEl", campElection);
            ListTag tl = new ListTag();
            traitor.forEach((k, v) -> {
                CompoundTag x = new CompoundTag();
                x.putString("K", k); x.putInt("D", v);
                tl.add(x);
            });
            t.put("Traitor", tl);
            return t;
        }

        static Person load(CompoundTag t) {
            Person p = new Person();
            p.city = t.getString("City"); p.since = t.getInt("Since"); p.respect = t.getFloat("Resp");
            for (int i = 0; i < 3; i++) p.rep[i] = t.getFloat("Rep" + i);
            p.donated = t.getLong("Don"); p.capDay = t.contains("CapDay") ? t.getInt("CapDay") : -1;
            p.donGain = t.getFloat("DG"); p.helpGain = t.getFloat("HG");
            p.banUntil = t.contains("Ban") ? t.getInt("Ban") : -1;
            p.campDay = t.contains("CampDay") ? t.getInt("CampDay") : -1; p.campUsed = t.getInt("CampUsed");
            p.campElection = t.contains("CampEl") ? t.getLong("CampEl") : -1;
            for (Tag x : t.getList("Traitor", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) x;
                p.traitor.put(c.getString("K"), c.getInt("D"));
            }
            return p;
        }
    }

    /** A letter in the phone: key + ".s" is the subject, key + ".b" the text, args fill the %s. */
    public static class Mail {
        public int day;
        public String key = "";
        public final List<String> args = new ArrayList<>();
        public boolean read;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("D", day); t.putString("K", key); t.putBoolean("R", read);
            ListTag l = new ListTag();
            for (String a : args) l.add(StringTag.valueOf(a));
            t.put("A", l);
            return t;
        }

        static Mail load(CompoundTag t) {
            Mail m = new Mail();
            m.day = t.getInt("D"); m.key = t.getString("K"); m.read = t.getBoolean("R");
            for (Tag a : t.getList("A", Tag.TAG_STRING)) m.args.add(a.getAsString());
            return m;
        }
    }

    public static class Candidate {
        public String name = "";
        @Nullable public UUID player;
        public int platform;
        public boolean incumbent;
        public int real;                                       // votes from citizens who walked to a booth
        public int stuffed;                                    // ballots the ruler slipped in
        public boolean disqualified;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("N", name); if (player != null) t.putUUID("P", player);
            t.putInt("Pl", platform); t.putBoolean("I", incumbent); t.putInt("R", real); t.putInt("S", stuffed);
            t.putBoolean("X", disqualified);
            return t;
        }

        static Candidate load(CompoundTag t) {
            Candidate c = new Candidate();
            c.name = t.getString("N"); if (t.hasUUID("P")) c.player = t.getUUID("P");
            c.platform = t.getInt("Pl"); c.incumbent = t.getBoolean("I"); c.real = t.getInt("R"); c.stuffed = t.getInt("S");
            c.disqualified = t.getBoolean("X");
            return c;
        }
    }

    public static class Election {
        public int phase;                                      // 0 none, 1 registration, 2 voting
        public long id;
        public int announceDay, voteDay, endDay;
        public boolean emergency;
        public int mails;                                      // bit mask of the letters already sent
        public int expected;                                   // expected turnout, fixed when the voting starts
        public int npcVotes;
        public final List<Candidate> cands = new ArrayList<>();
        public final Map<UUID, Integer> playerVotes = new HashMap<>();
        public final List<Long> booths = new ArrayList<>();

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Ph", phase); t.putLong("Id", id); t.putInt("A", announceDay); t.putInt("V", voteDay); t.putInt("E", endDay);
            t.putBoolean("Em", emergency); t.putInt("M", mails); t.putInt("Ex", expected); t.putInt("N", npcVotes);
            ListTag cl = new ListTag();
            for (Candidate c : cands) cl.add(c.save());
            t.put("C", cl);
            ListTag pv = new ListTag();
            playerVotes.forEach((k, v) -> {
                CompoundTag x = new CompoundTag();
                x.putUUID("U", k); x.putInt("V", v);
                pv.add(x);
            });
            t.put("PV", pv);
            t.putLongArray("B", booths);
            return t;
        }

        static Election load(CompoundTag t) {
            Election e = new Election();
            e.phase = t.getInt("Ph"); e.id = t.getLong("Id"); e.announceDay = t.getInt("A"); e.voteDay = t.getInt("V"); e.endDay = t.getInt("E");
            e.emergency = t.getBoolean("Em"); e.mails = t.getInt("M"); e.expected = t.getInt("Ex"); e.npcVotes = t.getInt("N");
            for (Tag x : t.getList("C", Tag.TAG_COMPOUND)) e.cands.add(Candidate.load((CompoundTag) x));
            for (Tag x : t.getList("PV", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) x;
                e.playerVotes.put(c.getUUID("U"), c.getInt("V"));
            }
            for (long l : t.getLongArray("B")) e.booths.add(l);
            return e;
        }
    }

    /** A rally. stage 0 = applied for (the ruler may allow or ban it), 1 = taking place, 2 = over. */
    public static class Protest {
        public int id, startDay, stage, size, cause, days;
        public boolean permitted, handled;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", id); t.putInt("S", startDay); t.putInt("St", stage); t.putInt("Sz", size); t.putInt("C", cause); t.putInt("D", days);
            t.putBoolean("P", permitted); t.putBoolean("H", handled);
            return t;
        }

        static Protest load(CompoundTag t) {
            Protest p = new Protest();
            p.id = t.getInt("Id"); p.startDay = t.getInt("S"); p.stage = t.getInt("St"); p.size = t.getInt("Sz"); p.cause = t.getInt("C");
            p.days = t.getInt("D"); p.permitted = t.getBoolean("P"); p.handled = t.getBoolean("H");
            return p;
        }
    }

    public static class Post {
        @Nullable public UUID holder;
        public String name = "";
        public boolean friend;

        public boolean filled() { return !name.isEmpty(); }
    }

    public record Damage(long pos, int sector, BlockState original, BlockState damaged) {}

    /** All the civic state of one city. */
    public static class City {
        public boolean init;
        public int lastDay = -1;
        // condition of the city, 0..100
        public float health = 70, roads = 85, housing = 85, order = 70, economy = 60;
        public float unrest = 20, corruption = 5, approval = 55, ghetto, liquidity, austerity, fear, grudge;
        public float poor = 0.30F, middle = 0.55F, rich = 0.15F;
        public float popFactor = 1.0F;
        public final float[] appr = {50, 50, 50};
        // what the ruler decides
        public final int[] fund = {5, 5, 5, 5, 5, 5};
        public final int[] taxClass = {8, 12, 20};
        public int laws, police = 2;
        public float paidRatio = 1.0F;
        public final Post[] posts = new Post[POSTS];
        // consequences
        public float pendingDeaths, pendingLeave;
        public final float[] base = {0.30F, 0.55F, 0.15F};      // the class shares the city started with
        public int deaths, emigrated, brokenRoads, protestDead, revoltStreak, overthrown;
        // the head of state
        public int nextElection = -1, termStart, termNo;
        public String rulerName = "";
        public int rulerPlatform = -1;
        @Nullable public UUID knownRuler;
        public final List<Protest> protests = new ArrayList<>();
        public final List<Long> decor = new ArrayList<>();        // litter placed by Decay, so that it can be cleaned up again
        public final Map<Long, Damage> damage = new java.util.LinkedHashMap<>();
        public int roadRepairs, houseRepairs;                      // work already paid for in the last daily budget
        public int protestSeq;
        public Election election = new Election();
        public long electionSeq;
        public String lastWinner = "";
        public int lastVotes, lastTotal;

        public City() {
            for (int i = 0; i < POSTS; i++) posts[i] = new Post();
        }

        public boolean law(int bit) { return (laws & bit) != 0; }

        @Nullable public Protest activeProtest() {
            for (Protest p : protests) if (p.stage < 2) return p;
            return null;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("Init", init); t.putInt("Day", lastDay);
            t.putFloat("Health", health); t.putFloat("Roads", roads); t.putFloat("Housing", housing); t.putFloat("Order", order);
            t.putFloat("Eco", economy); t.putFloat("Unrest", unrest); t.putFloat("Corr", corruption); t.putFloat("Appr", approval);
            t.putFloat("Ghetto", ghetto); t.putFloat("Liq", liquidity); t.putFloat("Aust", austerity); t.putFloat("Fear", fear);
            t.putFloat("Grudge", grudge); t.putFloat("Poor", poor); t.putFloat("Mid", middle); t.putFloat("Rich", rich);
            t.putFloat("PopF", popFactor);
            for (int i = 0; i < 3; i++) t.putFloat("A" + i, appr[i]);
            t.putIntArray("Fund", fund); t.putIntArray("Tax", taxClass);
            t.putInt("Laws", laws); t.putInt("Police", police); t.putFloat("Paid", paidRatio);
            ListTag pl = new ListTag();
            for (Post p : posts) {
                CompoundTag x = new CompoundTag();
                if (p.holder != null) x.putUUID("U", p.holder);
                x.putString("N", p.name); x.putBoolean("F", p.friend);
                pl.add(x);
            }
            t.put("Posts", pl);
            t.putFloat("Pend", pendingDeaths); t.putFloat("Leave", pendingLeave);
            for (int i = 0; i < 3; i++) t.putFloat("B" + i, base[i]); t.putInt("Deaths", deaths); t.putInt("Emig", emigrated); t.putInt("Broken", brokenRoads);
            t.putInt("PDead", protestDead); t.putInt("Revolt", revoltStreak); t.putInt("Over", overthrown);
            t.putInt("Next", nextElection); t.putInt("Term", termStart); t.putInt("TermNo", termNo);
            t.putString("RName", rulerName); t.putInt("RPlat", rulerPlatform);
            if (knownRuler != null) t.putUUID("Known", knownRuler);
            ListTag pr = new ListTag();
            for (Protest p : protests) pr.add(p.save());
            t.put("Protests", pr);
            t.putLongArray("Decor", decor); t.putInt("PSeq", protestSeq); t.putLong("ESeq", electionSeq);
            ListTag repairs = new ListTag();
            for (Damage d : damage.values()) {
                CompoundTag e = new CompoundTag();
                e.putLong("Pos", d.pos()); e.putInt("Sector", d.sector());
                e.put("Before", NbtUtils.writeBlockState(d.original())); e.put("After", NbtUtils.writeBlockState(d.damaged()));
                repairs.add(e);
            }
            t.put("Damage", repairs); t.putInt("RoadCrew", roadRepairs); t.putInt("HouseCrew", houseRepairs);
            t.put("Election", election.save());
            t.putString("LWin", lastWinner); t.putInt("LVotes", lastVotes); t.putInt("LTotal", lastTotal);
            return t;
        }

        static City load(CompoundTag t) {
            City c = new City();
            c.init = t.getBoolean("Init"); c.lastDay = t.contains("Day") ? t.getInt("Day") : -1;
            c.health = t.getFloat("Health"); c.roads = t.getFloat("Roads"); c.housing = t.getFloat("Housing"); c.order = t.getFloat("Order");
            c.economy = t.getFloat("Eco"); c.unrest = t.getFloat("Unrest"); c.corruption = t.getFloat("Corr"); c.approval = t.getFloat("Appr");
            c.ghetto = t.getFloat("Ghetto"); c.liquidity = t.getFloat("Liq"); c.austerity = t.getFloat("Aust"); c.fear = t.getFloat("Fear");
            c.grudge = t.getFloat("Grudge"); c.poor = t.getFloat("Poor"); c.middle = t.getFloat("Mid"); c.rich = t.getFloat("Rich");
            c.popFactor = t.contains("PopF") ? t.getFloat("PopF") : 1.0F;
            for (int i = 0; i < 3; i++) c.appr[i] = t.contains("A" + i) ? t.getFloat("A" + i) : 50;
            int[] f = t.getIntArray("Fund");
            for (int i = 0; i < SECTORS && i < f.length; i++) c.fund[i] = f[i];
            int[] x = t.getIntArray("Tax");
            for (int i = 0; i < 3 && i < x.length; i++) c.taxClass[i] = x[i];
            c.laws = t.getInt("Laws"); c.police = t.contains("Police") ? t.getInt("Police") : 2;
            c.paidRatio = t.contains("Paid") ? t.getFloat("Paid") : 1.0F;
            ListTag pl = t.getList("Posts", Tag.TAG_COMPOUND);
            for (int i = 0; i < POSTS && i < pl.size(); i++) {
                CompoundTag p = pl.getCompound(i);
                c.posts[i].holder = p.hasUUID("U") ? p.getUUID("U") : null;
                c.posts[i].name = p.getString("N");
                c.posts[i].friend = p.getBoolean("F");
            }
            c.pendingDeaths = t.getFloat("Pend"); c.pendingLeave = t.getFloat("Leave");
            for (int i = 0; i < 3; i++) c.base[i] = t.contains("B" + i) ? t.getFloat("B" + i) : c.base[i]; c.deaths = t.getInt("Deaths"); c.emigrated = t.getInt("Emig"); c.brokenRoads = t.getInt("Broken");
            c.protestDead = t.getInt("PDead"); c.revoltStreak = t.getInt("Revolt"); c.overthrown = t.getInt("Over");
            c.nextElection = t.contains("Next") ? t.getInt("Next") : -1; c.termStart = t.getInt("Term"); c.termNo = t.getInt("TermNo");
            c.rulerName = t.getString("RName"); c.rulerPlatform = t.contains("RPlat") ? t.getInt("RPlat") : -1;
            if (t.hasUUID("Known")) c.knownRuler = t.getUUID("Known");
            for (Tag p : t.getList("Protests", Tag.TAG_COMPOUND)) c.protests.add(Protest.load((CompoundTag) p));
            for (long l : t.getLongArray("Decor")) c.decor.add(l);
            c.roadRepairs = t.getInt("RoadCrew"); c.houseRepairs = t.getInt("HouseCrew");
            for (Tag entry : t.getList("Damage", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) entry;
                long pos = e.getLong("Pos");
                c.damage.put(pos, new Damage(pos, e.getInt("Sector"), NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), e.getCompound("Before")),
                    NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), e.getCompound("After"))));
            }
            c.protestSeq = t.getInt("PSeq"); c.electionSeq = t.getLong("ESeq");
            if (t.contains("Election")) c.election = Election.load(t.getCompound("Election"));
            c.lastWinner = t.getString("LWin"); c.lastVotes = t.getInt("LVotes"); c.lastTotal = t.getInt("LTotal");
            return c;
        }
    }

    // ---------------------------------------------------------------- the store

    public final Map<String, City> cities = new HashMap<>();
    public final Map<UUID, Person> people = new HashMap<>();
    public final Map<UUID, List<Mail>> mail = new HashMap<>();

    public static CivicData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(CivicData::load, CivicData::new, NAME);
    }

    public City city(String key) {
        return cities.computeIfAbsent(key, k -> new City());
    }

    public Person person(UUID id) {
        return people.computeIfAbsent(id, k -> new Person());
    }

    public List<Mail> inbox(UUID id) {
        return mail.computeIfAbsent(id, k -> new ArrayList<>());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag cl = new ListTag();
        cities.forEach((k, c) -> {
            CompoundTag t = c.save();
            t.putString("K", k);
            cl.add(t);
        });
        tag.put("Cities", cl);
        ListTag pl = new ListTag();
        people.forEach((k, p) -> {
            CompoundTag t = p.save();
            t.putUUID("U", k);
            pl.add(t);
        });
        tag.put("People", pl);
        ListTag ml = new ListTag();
        mail.forEach((k, list) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("U", k);
            ListTag l = new ListTag();
            for (Mail m : list) l.add(m.save());
            t.put("L", l);
            ml.add(t);
        });
        tag.put("Mail", ml);
        return tag;
    }

    public static CivicData load(CompoundTag tag) {
        CivicData d = new CivicData();
        for (Tag x : tag.getList("Cities", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            d.cities.put(t.getString("K"), City.load(t));
        }
        for (Tag x : tag.getList("People", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            d.people.put(t.getUUID("U"), Person.load(t));
        }
        for (Tag x : tag.getList("Mail", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            List<Mail> list = new ArrayList<>();
            for (Tag m : t.getList("L", Tag.TAG_COMPOUND)) list.add(Mail.load((CompoundTag) m));
            d.mail.put(t.getUUID("U"), list);
        }
        return d;
    }
}
