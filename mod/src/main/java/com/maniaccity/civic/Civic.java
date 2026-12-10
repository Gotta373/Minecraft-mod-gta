package com.maniaccity.civic;

import com.maniaccity.Tuning;
import com.maniaccity.civic.CivicData.City;
import com.maniaccity.civic.CivicData.Mail;
import com.maniaccity.civic.CivicData.Person;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.Skins;
import com.maniaccity.library.Professions;
import com.maniaccity.mechanic.Government;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.PlotBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.Random;
import java.util.UUID;

/**
 * === CIVIC LIFE ===
 * A player arrives in a city, gets a passport at the town hall and becomes a resident. Residents earn respect and the sympathy
 * of the classes of people (poor, middle, rich) by donating and helping, run for office when the election comes, vote at the
 * street booths and, once elected, rule. This class holds the shared helpers; the work is split:
 * Elections (calendar, candidates, booths, tally), Rules (budget, laws, classes, protests), Decay (what bad rule does to the
 * world), CivicService (the town hall window), CivicMechanic (the clock).
 */
public final class Civic {
    private Civic() {}

    public static final int POOR = 0, MIDDLE = 1, RICH = 2;
    private static final String[] PRE = {"Ash", "North", "East", "West", "South", "Oak", "Stone", "River", "Iron", "Silver", "Grey", "Red",
        "High", "Low", "Black", "Green", "Fair", "Wolf", "Raven", "King", "Mill", "Salt", "Coal", "Bright"};
    private static final String[] SUF = {"ford", "bridge", "haven", "port", "field", "ton", "burg", "mouth", "gate", "wick", "ham", "stead",
        "dale", "crest", "minster", "bury"};
    private static final String[] FIRST = {"Ivan", "Anna", "Piotr", "Olga", "Dmitri", "Marta", "Viktor", "Elena", "Boris", "Nina",
        "Pavel", "Irina", "Oleg", "Katya", "Sergei", "Vera", "Gleb", "Tanya", "Misha", "Lena", "Andrei", "Sonya", "Yuri", "Dasha"};
    private static final String[] LAST = {"Volkov", "Smirnov", "Kuznetsov", "Popov", "Sokolov", "Lebedev", "Morozov", "Novikov",
        "Fedorov", "Orlov", "Belov", "Gromov", "Zaitsev", "Kovalev", "Tarasov", "Medvedev"};

    // ---------------------------------------------------------------- cities

    public static String key(CityInfo info) {
        return GrowthData.key(info);
    }

    /** A pronounceable name for a city, derived from its seed (the same everywhere, no saved data). */
    public static String cityName(CityInfo info) {
        long h = Math.floorMod(info.seed() ^ (info.seed() >>> 17) ^ 0x5DEECE66DL, (long) (PRE.length * SUF.length));
        return PRE[(int) (h % PRE.length)] + SUF[(int) (h / PRE.length)];
    }

    @Nullable
    public static CityInfo cityAt(ServerPlayer p, double maxDist) {
        return Government.cityAt(p.serverLevel(), p.position(), maxDist);
    }

    /** A city is an irregular footprint, not a circle around the town hall. Ignore altitude. */
    @Nullable
    public static CityInfo districtAt(ServerPlayer p) {
        CityInfo nearest = null;
        double best = Double.MAX_VALUE;
        for (CityInfo i : CityData.get(p.server).cities) {
            if (!i.dim().equals(p.level().dimension().location().toString()) || !inside(i, p.getX(), p.getZ(), 0)) continue;
            var l = com.maniaccity.world.CityLayout.of(i);
            if (!l.containsBlock(p.getBlockX() - i.ox(), p.getBlockZ() - i.oz())) continue;
            double d = Math.hypot(i.center().x - p.getX(), i.center().z - p.getZ());
            if (d < best) { best = d; nearest = i; }
        }
        return nearest;
    }

    @Nullable
    public static CityInfo byKey(MinecraftServer server, String key) {
        for (CityInfo i : CityData.get(server).cities) if (key(i).equals(key)) return i;
        return null;
    }

    /** True when the point is inside the walls of the city (plus a margin). */
    public static boolean inside(CityInfo info, double x, double z, int margin) {
        return x >= info.ox() - margin && x < info.ox() + CityInfo.SIZE + margin && z >= info.oz() - margin && z < info.oz() + CityInfo.SIZE + margin;
    }

    /** The civic state of a city, created from its profile the first time it is looked at. */
    public static City city(MinecraftServer server, CityInfo info) {
        CivicData data = CivicData.get(server);
        City c = data.city(key(info));
        if (!c.init) init(server, info, c);
        return c;
    }

    private static void init(MinecraftServer server, CityInfo info, City c) {
        CityProfile prof = CityProfile.of(info);
        int day = (int) (server.overworld().getDayTime() / 24000L);
        float[] s;
        if (prof.capital) s = new float[]{0.05F, 0.45F, 0.50F};
        else if (prof.policeState()) s = new float[]{0.25F, 0.55F, 0.20F};
        else s = switch (prof.tier) { case 0 -> new float[]{0.55F, 0.40F, 0.05F}; case 1 -> new float[]{0.30F, 0.55F, 0.15F}; default -> new float[]{0.12F, 0.50F, 0.38F}; };
        System.arraycopy(s, 0, c.base, 0, 3);
        c.poor = s[0];
        c.middle = s[1];
        c.rich = s[2];
        c.health = prof.hasHospital() ? 72 : 55;
        c.roads = 85;
        c.housing = prof.tier == 0 ? 62 : 85;
        c.order = prof.policeState() ? 85 : 70;
        c.economy = switch (prof.tier) { case 0 -> 40; case 1 -> 58; default -> 72; };
        c.corruption = prof.policeState() ? 30 : prof.tier == 0 ? 12 : 5;
        c.approval = 55;
        c.unrest = prof.policeState() ? 12 : 20;
        c.police = prof.policeState() ? 4 : 2;
        c.taxClass[0] = prof.policeState() ? 14 : 6;
        c.taxClass[1] = prof.policeState() ? 22 : 10;
        c.taxClass[2] = prof.policeState() ? 30 : 16;
        c.ghetto = prof.tier == 0 ? 25 : 0;
        c.nextElection = day + Tuning.FIRST_ELECTION_DELAY + (int) Math.floorMod(info.seed(), 3L);
        c.rulerPlatform = (int) Math.floorMod(info.seed() >>> 5, (long) CivicData.PLATFORMS);
        c.rulerName = randomName(new Random(info.seed() ^ 0x52554C4552L));
        Rules.applyPlatform(c, c.rulerPlatform, prof);
        if (prof.policeState()) c.police = 4;
        if (prof.lawless()) {
            c.order = 0; c.police = 0; c.ghetto = 100; c.health = 25;
            c.taxClass[0] = 0; c.taxClass[1] = 0; c.taxClass[2] = 0;
        }
        c.init = true;
        CivicData.get(server).setDirty();
    }

    public static String randomName(Random r) {
        return FIRST[r.nextInt(FIRST.length)] + " " + LAST[r.nextInt(LAST.length)];
    }

    // ---------------------------------------------------------------- people

    public static Person person(MinecraftServer server, UUID id) {
        return CivicData.get(server).person(id);
    }

    public static boolean isResident(MinecraftServer server, UUID id, String cityKey) {
        Person p = CivicData.get(server).people.get(id);
        return p != null && p.city.equals(cityKey);
    }

    public static String playerName(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return p.getGameProfile().getName();
        var prof = server.getProfileCache() == null ? java.util.Optional.<com.mojang.authlib.GameProfile>empty() : server.getProfileCache().get(id);
        return prof.map(com.mojang.authlib.GameProfile::getName).orElse("?");
    }

    /** How popular a resident is: what each class thinks of them, weighted by how many people the class has. */
    public static float popularity(City c, Person p) {
        return c.poor * p.rep[POOR] + c.middle * p.rep[MIDDLE] + c.rich * p.rep[RICH];
    }

    /** Which class a citizen belongs to: 0 poor, 1 middle, 2 rich, -1 nobody who votes (criminals). */
    public static int classOf(CitizenEntity c) {
        if (c.getProfession() == Professions.BANDIT) return -1;
        if (c.getProfession() == Professions.BUM) return POOR;
        int skin = c.getSkin();
        if (skin < 0) return c.getProfession().isFamous() ? RICH : MIDDLE;
        return switch (Skins.classOf(skin)) {
            case Skins.POOR, Skins.GHETTO -> POOR;
            case Skins.RICH -> RICH;
            case Skins.BANDIT -> -1;
            default -> MIDDLE;
        };
    }

    /** A good deed in the passport city: a little respect and sympathy of one class. Limited per day so it cannot be farmed. */
    public static void help(ServerPlayer p, int cls, float respect, float rep) {
        MinecraftServer server = p.server;
        CivicData data = CivicData.get(server);
        Person pe = data.people.get(p.getUUID());
        if (pe == null || pe.city.isEmpty()) return;
        CityInfo home = byKey(server, pe.city);
        if (home == null || !inside(home, p.getX(), p.getZ(), 60)) return;           // good deeds count in the city of the passport
        int day = (int) (server.overworld().getDayTime() / 24000L);
        if (pe.capDay != day) {
            pe.capDay = day;
            pe.donGain = 0;
            pe.helpGain = 0;
        }
        float room = Tuning.HELP_RESPECT_CAP_PER_DAY - pe.helpGain;
        if (room <= 0) return;
        float k = Math.min(1.0F, room / Math.max(0.01F, respect));
        pe.helpGain += respect * k;
        pe.respect = Math.min(100.0F, pe.respect + respect * k);
        if (cls >= 0 && cls < 3) pe.rep[cls] = Math.min(100.0F, pe.rep[cls] + rep * k);
        data.setDirty();
    }

    /** The city whose passport the player holds, or null. */
    @Nullable
    public static CityInfo homeCity(MinecraftServer server, UUID id) {
        Person pe = CivicData.get(server).people.get(id);
        if (pe == null || pe.city.isEmpty()) return null;
        return byKey(server, pe.city);
    }

    public static ItemStack passportBook(MinecraftServer server, ServerPlayer p, CityInfo info, int day) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Passport");
        tag.putString("author", cityName(info));
        tag.putInt("generation", 0);
        tag.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        Component page = Component.translatable("civic.passport.page", p.getGameProfile().getName(), cityName(info), day + 1);
        pages.add(StringTag.valueOf(Component.Serializer.toJson(page)));
        tag.put("pages", pages);
        book.setHoverName(Component.translatable("civic.passport.item", cityName(info)));
        return book;
    }

    // ---------------------------------------------------------------- population

    /** How many people live in the city: the base of its tier, the houses, minus those who died or left. */
    public static double population(CityProfile prof, GrowthData.Growth g, City c) {
        int cot = g.count(PlotBuilder.COTTAGE), brick = g.count(PlotBuilder.BRICK), flats = g.count(PlotBuilder.FLATS);
        int villas = g.count(PlotBuilder.VILLA), hotels = g.count(PlotBuilder.HOTEL), gbar = g.count(PlotBuilder.GHETTO_BARRACK);
        double pop = switch (prof.tier) { case 0 -> 30; case 1 -> 60; default -> 90; } + 2 * cot + 3 * brick + 9 * flats + 5 * villas + 12 * hotels + 6 * gbar;
        pop *= c.popFactor;
        if (g.tax > 20) pop *= Math.max(0.3D, 1.0D - (g.tax - 20) * 0.02D);
        return Math.max(8.0D, pop);
    }

    // ---------------------------------------------------------------- mail

    /** A letter to one player's phone. The key needs ".s" (subject) and ".b" (text) lines in the language files. An argument that starts with @ is a language key. */
    public static void mail(MinecraftServer server, UUID to, String key, String... args) {
        CivicData data = CivicData.get(server);
        java.util.List<Mail> box = data.inbox(to);
        Mail m = new Mail();
        m.day = (int) (server.overworld().getDayTime() / 24000L);
        m.key = key;
        for (String a : args) m.args.add(a);
        box.add(0, m);
        while (box.size() > 40) box.remove(box.size() - 1);
        data.setDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(to);
        if (p != null) {
            Object[] shown = new Object[args.length];
            for (int i = 0; i < shown.length; i++) shown[i] = args[i].startsWith("@") ? Component.translatable(args[i].substring(1)) : args[i];
            p.sendSystemMessage(Component.translatable("civic.mail.new", Component.translatable(key + ".s", shown)));
        }
    }

    /** The same letter to every resident of a city. */
    public static void mailResidents(MinecraftServer server, String cityKey, String key, String... args) {
        CivicData data = CivicData.get(server);
        for (java.util.Map.Entry<UUID, Person> e : new java.util.ArrayList<>(data.people.entrySet())) {
            if (e.getValue().city.equals(cityKey)) mail(server, e.getKey(), key, args);
        }
    }

    public static int day(MinecraftServer server) {
        return (int) (server.overworld().getDayTime() / 24000L);
    }
}
