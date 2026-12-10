package com.maniaccity.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything the smartphone knows: money, job experience, contacts and chats, the social network feed. */
public class PlayerData extends SavedData {
    private static final String NAME = "maniaccity_players";
    public static final long START_MONEY = 150L;

    /** One chat line. key is a translation key, arg an optional %s argument. */
    public record Msg(boolean mine, String key, String arg, int day) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putBoolean("M", mine); t.putString("K", key); t.putString("A", arg); t.putInt("D", day);
            return t;
        }
        static Msg load(CompoundTag t) {
            return new Msg(t.getBoolean("M"), t.getString("K"), t.getString("A"), t.getInt("D"));
        }
    }

    public static class Contact {
        public final UUID citizen;
        public String name;
        public String profession;
        public final List<Msg> thread = new ArrayList<>();
        /** Game time until which the contact does not answer (offline/busy). */
        public long busyUntil;
        public boolean unread;
        public String offerKind = "";
        public int offerAmount;
        public long offerDue;
        public int owedToPlayer;
        public long repayAt;
        public long nextPingAt;

        public Contact(UUID citizen, String name, String profession) {
            this.citizen = citizen; this.name = name; this.profession = profession;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", citizen); t.putString("Name", name); t.putString("Prof", profession); t.putLong("Busy", busyUntil);
            if (unread) t.putBoolean("Unread", true);
            if (!offerKind.isEmpty()) {
                t.putString("OKind", offerKind); t.putInt("OAmt", offerAmount); t.putLong("ODue", offerDue);
            }
            if (owedToPlayer > 0) {
                t.putInt("Owed", owedToPlayer); t.putLong("Repay", repayAt);
            }
            if (nextPingAt > 0L) t.putLong("Ping", nextPingAt);
            ListTag l = new ListTag();
            for (Msg m : thread) l.add(m.save());
            t.put("Thread", l);
            return t;
        }
        static Contact load(CompoundTag t) {
            Contact c = new Contact(t.getUUID("Id"), t.getString("Name"), t.getString("Prof"));
            c.busyUntil = t.getLong("Busy");
            c.unread = t.getBoolean("Unread");
            c.offerKind = t.getString("OKind");
            c.offerAmount = t.getInt("OAmt");
            c.offerDue = t.getLong("ODue");
            c.owedToPlayer = t.getInt("Owed");
            c.repayAt = t.getLong("Repay");
            c.nextPingAt = t.getLong("Ping");
            for (Tag x : t.getList("Thread", Tag.TAG_COMPOUND)) c.thread.add(Msg.load((CompoundTag) x));
            return c;
        }
    }

    /** A casino owned by a player; the vault is what the house has won (it may go negative on a bad night). */
    public static class Casino {
        public UUID owner;
        public String ownerName = "";
        public long vault;
    }

    /** An oil derrick. Oil is accrued lazily when the owner visits it. */
    public static class Derrick {
        public UUID owner;
        public long last;
        public int stored;
    }

    /** An online order on its way to the player: the item and the game time it arrives. */
    public static class Order {
        public final CompoundTag stack;
        public final long readyAt;
        public final String shop;
        public Order(CompoundTag stack, long readyAt, String shop) {
            this.stack = stack; this.readyAt = readyAt; this.shop = shop;
        }
    }

    /** Cell towers placed by players ("dim|x,y,z"); the city's own antennas come from the city layout. */
    public final List<String> towers = new ArrayList<>();

    public final Map<String, Casino> casinos = new HashMap<>();
    public final Map<String, Derrick> derricks = new HashMap<>();
    /** Gang flags (occupied territory): key "dim|x,y,z" -> owner. */
    public final Map<String, UUID> flags = new HashMap<>();
    public int lastOccupyDay = -1;
    public int lastArmyDay = -1;
    /** City-wide petrol stock in litres: lots of stock makes petrol cheap, a shortage makes it dear. */
    public float fuelStock = 200.0F;
    public int lastTaxDay = -1;
    public int lastNewsDay = -1;

    public static class Profile {
        public long money = START_MONEY;
        public int cents;
        public CompoundTag transitErrand = new CompoundTag();
        public long nextTransitErrand;
        /** Money from crime: cannot be spent honestly, must be laundered. */
        public long dirty;
        /** Declared income and laundered amount since the last tax day. */
        public long taxable, laundered;
        /** Hired henchmen (citizen UUIDs). */
        public final Set<UUID> crew = new HashSet<>();
        public final Map<String, Integer> jobXp = new HashMap<>();
        public long lastShift;
        public final Map<UUID, Contact> contacts = new java.util.LinkedHashMap<>();
        public final Set<Integer> liked = new HashSet<>();
        public final Set<UUID> following = new HashSet<>();
        /** Open mini-game: job id and start tick (not saved). */
        public String shiftJob;
        public long shiftStart;
        /** Army service: day when it ends (-1 = not serving) and whether the player has served. */
        public int armyUntil = -1;
        public boolean veteran;
        /** The guide book has been handed out. */
        public boolean guideGiven;
        public boolean originChosen;
        public int origin;
        /** Downloaded phone apps (system apps are always there). */
        public final Set<String> apps = new LinkedHashSet<>();
        /** Best score per phone game. */
        public final Map<String, Integer> scores = new HashMap<>();
        /** Online orders that have not arrived yet. */
        public final List<Order> orders = new ArrayList<>();
        /** Last tick a high-trust contact texted a police/raid warning (runtime cooldown). */
        public long lastWarnAt;
    }

    /** A social network post: a "photo" is drawn from the seed, the caption is a numbered translation key. */
    public static class Post {
        public int id;
        public UUID author;
        public String name;
        public int day;
        public int seed;
        public int caption;       // index into social.maniaccity.caption.N, -1 = memorial
        public int likes;
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", id); t.putUUID("A", author); t.putString("N", name); t.putInt("D", day);
            t.putInt("S", seed); t.putInt("C", caption); t.putInt("L", likes);
            return t;
        }
        static Post load(CompoundTag t) {
            Post p = new Post();
            p.id = t.getInt("Id"); p.author = t.getUUID("A"); p.name = t.getString("N"); p.day = t.getInt("D");
            p.seed = t.getInt("S"); p.caption = t.getInt("C"); p.likes = t.getInt("L");
            return p;
        }
    }

    /** A bought house, keyed by the position of its sign post ("dim|x,y,z"). */
    public record Property(UUID owner, String ownerName, int cachedRent) {
        public Property(UUID owner, String ownerName) {
            this(owner, ownerName, com.maniaccity.Tuning.PROPERTY_DAILY_INCOME);
        }
    }

    public final Map<String, Property> properties = new HashMap<>();
    public int lastIncomeDay = -1;

    public static String propKey(String dim, net.minecraft.core.BlockPos pos) {
        return dim + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public final Map<UUID, Profile> profiles = new HashMap<>();
    public final List<Post> posts = new ArrayList<>();
    public int nextPostId = 1;
    public int lastPostDay = -1;

    public static PlayerData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PlayerData::load, PlayerData::new, NAME);
    }

    public Profile profile(UUID id) {
        return profiles.computeIfAbsent(id, k -> new Profile());
    }

    public Post addPost(UUID author, String name, int day, int seed, int caption) {
        Post p = new Post();
        p.id = nextPostId++; p.author = author; p.name = name; p.day = day; p.seed = seed; p.caption = caption;
        posts.add(p);
        while (posts.size() > 60) posts.remove(0);
        setDirty();
        return p;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag pl = new ListTag();
        profiles.forEach((id, p) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", id); t.putLong("Money", p.money); t.putInt("Cents",p.cents); t.putLong("Dirty", p.dirty); t.putLong("Taxable", p.taxable); t.putLong("Laund", p.laundered);
            if(!p.transitErrand.isEmpty())t.put("TransitErrand",p.transitErrand.copy());
            t.putLong("NextTransitErrand",p.nextTransitErrand);
            ListTag crewTag = new ListTag();
            for (UUID u : p.crew) crewTag.add(StringTag.valueOf(u.toString()));
            t.put("Crew", crewTag); t.putLong("Shift", p.lastShift);
            t.putInt("ArmyUntil", p.armyUntil); t.putBoolean("Veteran", p.veteran); t.putBoolean("Guide", p.guideGiven); t.putBoolean("OriginChosen", p.originChosen); t.putInt("Origin", p.origin);
            CompoundTag xp = new CompoundTag();
            p.jobXp.forEach(xp::putInt);
            t.put("Xp", xp);
            ListTag cl = new ListTag();
            for (Contact c : p.contacts.values()) cl.add(c.save());
            t.put("Contacts", cl);
            t.put("Liked", new IntArrayTag(p.liked.stream().mapToInt(Integer::intValue).toArray()));
            ListTag fl = new ListTag();
            for (UUID f : p.following) fl.add(StringTag.valueOf(f.toString()));
            t.put("Following", fl);
            ListTag appsTag = new ListTag();
            for (String a : p.apps) appsTag.add(StringTag.valueOf(a));
            t.put("Apps", appsTag);
            CompoundTag sc = new CompoundTag();
            p.scores.forEach(sc::putInt);
            t.put("Scores", sc);
            ListTag orderTag = new ListTag();
            for (Order o : p.orders) {
                CompoundTag ot = new CompoundTag();
                ot.put("Stack", o.stack); ot.putLong("Ready", o.readyAt); ot.putString("Shop", o.shop);
                orderTag.add(ot);
            }
            t.put("Orders", orderTag);
            pl.add(t);
        });
        tag.put("Profiles", pl);
        ListTag posts = new ListTag();
        for (Post p : this.posts) posts.add(p.save());
        tag.put("Posts", posts);
        ListTag props = new ListTag();
        properties.forEach((k, v) -> {
            CompoundTag t = new CompoundTag();
            t.putString("K", k); t.putUUID("O", v.owner()); t.putString("N", v.ownerName()); t.putInt("R", v.cachedRent());
            props.add(t);
        });
        tag.put("Properties", props);
        ListTag towerTag = new ListTag();
        for (String k : towers) towerTag.add(StringTag.valueOf(k));
        tag.put("Towers", towerTag);
        ListTag cas = new ListTag();
        casinos.forEach((k, v) -> {
            CompoundTag t = new CompoundTag();
            t.putString("K", k); t.putUUID("O", v.owner); t.putString("N", v.ownerName); t.putLong("V", v.vault);
            cas.add(t);
        });
        tag.put("Casinos", cas);
        ListTag fl = new ListTag();
        flags.forEach((k, v) -> {
            CompoundTag t = new CompoundTag();
            t.putString("K", k); t.putUUID("O", v);
            fl.add(t);
        });
        tag.put("Flags", fl);
        tag.putInt("LastOccupyDay", lastOccupyDay);
        tag.putInt("LastArmyDay", lastArmyDay);
        ListTag der = new ListTag();
        derricks.forEach((k, v) -> {
            CompoundTag t = new CompoundTag();
            t.putString("K", k); t.putUUID("O", v.owner); t.putLong("L", v.last); t.putInt("S", v.stored);
            der.add(t);
        });
        tag.put("Derricks", der);
        tag.putFloat("FuelStock", fuelStock);
        tag.putInt("LastTaxDay", lastTaxDay);
        tag.putInt("LastNewsDay", lastNewsDay);
        tag.putInt("LastIncomeDay", lastIncomeDay);
        tag.putInt("NextPost", nextPostId);
        tag.putInt("LastPostDay", lastPostDay);
        return tag;
    }

    public static PlayerData load(CompoundTag tag) {
        PlayerData d = new PlayerData();
        for (Tag x : tag.getList("Profiles", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Profile p = new Profile();
            p.money = t.getLong("Money"); p.lastShift = t.getLong("Shift");
            p.cents=net.minecraft.util.Mth.clamp(t.getInt("Cents"),0,99);
            p.transitErrand=t.getCompound("TransitErrand").copy();p.nextTransitErrand=t.getLong("NextTransitErrand");
            p.armyUntil = t.contains("ArmyUntil") ? t.getInt("ArmyUntil") : -1; p.veteran = t.getBoolean("Veteran"); p.guideGiven = t.getBoolean("Guide"); p.originChosen = t.getBoolean("OriginChosen"); p.origin = t.getInt("Origin");
            p.dirty = t.getLong("Dirty"); p.taxable = t.getLong("Taxable"); p.laundered = t.getLong("Laund");
            for (Tag cr : t.getList("Crew", Tag.TAG_STRING)) {
                try { p.crew.add(UUID.fromString(cr.getAsString())); } catch (IllegalArgumentException ignored) {}
            }
            CompoundTag xp = t.getCompound("Xp");
            for (String k : xp.getAllKeys()) p.jobXp.put(k, xp.getInt(k));
            for (Tag c : t.getList("Contacts", Tag.TAG_COMPOUND)) {
                Contact ct = Contact.load((CompoundTag) c);
                p.contacts.put(ct.citizen, ct);
            }
            for (int i : t.getIntArray("Liked")) p.liked.add(i);
            for (Tag f : t.getList("Following", Tag.TAG_STRING)) {
                try { p.following.add(UUID.fromString(f.getAsString())); } catch (IllegalArgumentException ignored) {}
            }
            if (t.contains("Apps")) {
                for (Tag a : t.getList("Apps", Tag.TAG_STRING)) p.apps.add(a.getAsString());
            } else {
                // worlds from before the app store: keep what the phone could already do
                p.apps.add("social"); p.apps.add("jobs"); p.apps.add("taxi");
            }
            CompoundTag sc = t.getCompound("Scores");
            for (String k : sc.getAllKeys()) p.scores.put(k, sc.getInt(k));
            for (Tag o : t.getList("Orders", Tag.TAG_COMPOUND)) {
                CompoundTag ot = (CompoundTag) o;
                p.orders.add(new Order(ot.getCompound("Stack"), ot.getLong("Ready"), ot.getString("Shop")));
            }
            d.profiles.put(t.getUUID("Id"), p);
        }
        for (Tag x : tag.getList("Towers", Tag.TAG_STRING)) d.towers.add(x.getAsString());
        for (Tag x : tag.getList("Posts", Tag.TAG_COMPOUND)) d.posts.add(Post.load((CompoundTag) x));
        for (Tag x : tag.getList("Properties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            int rent = t.contains("R") ? t.getInt("R") : com.maniaccity.Tuning.PROPERTY_DAILY_INCOME;
            d.properties.put(t.getString("K"), new Property(t.getUUID("O"), t.getString("N"), rent));
        }
        for (Tag x : tag.getList("Casinos", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Casino c = new Casino();
            c.owner = t.getUUID("O"); c.ownerName = t.getString("N"); c.vault = t.getLong("V");
            d.casinos.put(t.getString("K"), c);
        }
        for (Tag x : tag.getList("Flags", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            d.flags.put(t.getString("K"), t.getUUID("O"));
        }
        d.lastOccupyDay = tag.contains("LastOccupyDay") ? tag.getInt("LastOccupyDay") : -1;
        d.lastArmyDay = tag.contains("LastArmyDay") ? tag.getInt("LastArmyDay") : -1;
        for (Tag x : tag.getList("Derricks", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Derrick e = new Derrick();
            e.owner = t.getUUID("O"); e.last = t.getLong("L"); e.stored = t.getInt("S");
            d.derricks.put(t.getString("K"), e);
        }
        d.fuelStock = tag.contains("FuelStock") ? tag.getFloat("FuelStock") : 200.0F;
        d.lastTaxDay = tag.contains("LastTaxDay") ? tag.getInt("LastTaxDay") : -1;
        d.lastNewsDay = tag.contains("LastNewsDay") ? tag.getInt("LastNewsDay") : -1;
        d.lastIncomeDay = tag.contains("LastIncomeDay") ? tag.getInt("LastIncomeDay") : -1;
        d.nextPostId = tag.getInt("NextPost") == 0 ? 1 : tag.getInt("NextPost");
        d.lastPostDay = tag.contains("LastPostDay") ? tag.getInt("LastPostDay") : -1;
        return d;
    }
}
