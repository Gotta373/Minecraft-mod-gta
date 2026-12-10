package com.maniaccity.phone;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.Homes;
import com.maniaccity.world.Mall;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** World shifts: all checkpoints, incidents and pay stay on the server. */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class CityJobs {
    private CityJobs() {}
    private static final String PREFIX = "cityjob.maniaccity.";
    private static final String COURIER = "maniaccity:city_courier", GUARD = "maniaccity:city_nightwatch",
        HAULER = "maniaccity:fuel_hauler";
    private static final Map<UUID, Shift> ACTIVE = new HashMap<>();
    private static final int COURIER_PAY = 180, GUARD_PAY = 220, HAULER_PAY = 420, BONUS = 60, HAULER_BONUS = 140;
    private static final long WINDOW = 7200, HAULER_WINDOW = 14400, EXPRESS = 3000, HAULER_EXPRESS = 8400;
    private static final String[] INCIDENTS = {"clear", "wet", "spark", "blocked"};
    private static final String[] ACTIONS = {"clear", "mark", "power", "clearway"};
    private static final int[][] PATROL = {{17, 0, 10}, {26, 0, 21}, {17, 6, 31}};

    private static final class Shift {
        final ServerLevel level;
        final boolean courier, hauler;
        final BlockPos base;
        final long start;
        final List<BlockPos> stops;
        final int[] incident;
        final BitSet done = new BitSet();
        long pickedUp = -1;
        int inspected = -1;
        boolean mistake, ownTanker;
        int routeBonus;
        UUID tankerId;
        Shift(ServerLevel level, boolean courier, boolean hauler, BlockPos base, long start, List<BlockPos> stops, int[] incident) {
            this.level = level; this.courier = courier; this.hauler = hauler; this.base = base; this.start = start;
            this.stops = List.copyOf(stops); this.incident = incident;
        }
        long window() { return hauler ? HAULER_WINDOW : WINDOW; }
    }

    public static boolean handles(String id) { return COURIER.equals(id) || GUARD.equals(id) || HAULER.equals(id); }
    public static boolean active(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

    static void addEntries(ListTag jobs) {
        addEntry(jobs, COURIER, "courier", COURIER_PAY, BONUS);
        addEntry(jobs, GUARD, "guard", GUARD_PAY, BONUS);
        addEntry(jobs, HAULER, "fuel_hauler", HAULER_PAY, HAULER_BONUS);
    }

    private static void addEntry(ListTag jobs, String id, String name, int pay, int bonus) {
        CompoundTag entry = new CompoundTag();
        entry.putString("id", id);
        entry.putString("name", PREFIX + name);
        entry.putInt("pay", pay);
        entry.putInt("bonus", bonus);
        entry.putBoolean("field", true);
        jobs.add(entry);
    }

    private static boolean eligible(ServerPlayer p) {
        var cd = CityData.get(p.server);
        return p.isAlive() && !p.isSpectator() && !p.isCreative()
            && !cd.jail.containsKey(p.getUUID()) && !cd.trials.containsKey(p.getUUID());
    }

    private static CityLayout here(ServerPlayer p) {
        String dim = p.level().dimension().location().toString();
        for (var city : CityData.get(p.server).cities) {
            int x = p.getBlockX() - city.ox(), z = p.getBlockZ() - city.oz();
            if (!city.dim().equals(dim) || x < 0 || z < 0 || x >= city.sizeX() || z >= city.sizeZ()) continue;
            var l = CityLayout.of(city);
            if (l.containsBlock(x, z)) return l;
        }
        return null;
    }

    public static int start(ServerPlayer p, String id) {
        if (!handles(id)) return 0;
        if (!eligible(p)) return fail(p, "unavailable");
        if (active(p)) return status(p);
        var l = here(p);
        if (l == null) return fail(p, "no_city");
        var data = PlayerData.get(p.server);
        var profile = data.profile(p.getUUID());
        var sl = p.serverLevel();
        long now = sl.getGameTime();
        long wait = profile.lastShift + Tuning.SHIFT_COOLDOWN_TICKS - now;
        if (profile.lastShift > 0 && wait > 0) return fail(p, "wait", (wait + 19) / 20);
        if (HAULER.equals(id)) return startHauler(p, l, sl, profile, now);
        boolean courier = COURIER.equals(id);
        int[] lot = l.mallLot();
        BlockPos marker = lot == null ? null : Mall.at(l, lot, Mall.MARKER);
        // A distant lot can be unloaded: /cityjob start can be used near the mall to confirm it exists.
        boolean mall = marker != null && sl.hasChunkAt(marker)
            && sl.getBlockState(marker).is(Blocks.CHISELED_QUARTZ_BLOCK);
        BlockPos base;
        List<BlockPos> stops = new ArrayList<>();
        int[] incident = new int[PATROL.length];
        if (courier) {
            int[] shop = l.shops()[0];
            if (mall && Mall.isOpen(sl.getDayTime())) {
                Mall.Shop grocery = Mall.SHOPS.get(0);
                base = Mall.at(l, lot, grocery.cx(), grocery.cy(), grocery.cz());
            } else base = l.abs(shop[0] + 5, 0, shop[1] - 1);
            Set<BlockPos> unique = new HashSet<>();
            for (var house : l.houses()) {
                if (house.style() == Homes.ABANDONED || house.style() == Homes.PANEL) continue;
                // the garden path right in front of the door (two blocks north of the sign was the front fence)
                BlockPos dest = l.abs(Homes.frontDoorX(l.info(), house), 0, house.z() - 2);
                double d = distance2(base, dest);
                if (d >= 20 * 20 && d <= 205 * 205 && unique.add(dest)) stops.add(dest);
            }
            stops.sort(Comparator.comparingDouble(pos -> distance2(pos, base)));
            if (stops.size() < 2) return fail(p, "no_route");
            var candidates = new ArrayList<>(stops.subList(0, Math.min(10, stops.size())));
            Collections.shuffle(candidates, new Random(p.getRandom().nextLong()));
            BlockPos first = candidates.get(0);
            stops = new ArrayList<>(List.of(first));
            for (int i = 1; i < candidates.size(); i++) {
                BlockPos other = candidates.get(i);
                if (distance2(first, other) >= 15 * 15) { stops.add(other); break; }
            }
            if (stops.size() < 2) stops.add(candidates.get(1));
        } else {
            if (Mall.isOpen(sl.getDayTime())) return fail(p, "night_only");
            if (lot == null) return fail(p, "no_mall");
            base = Mall.at(l, lot, Mall.OUTSIDE);
            if (!mall || !near(p, base, 22)) return fail(p, "go_mall", coords(base));
            for (int i = 0; i < PATROL.length; i++) {
                stops.add(Mall.at(l, lot, PATROL[i]));
                incident[i] = p.getRandom().nextInt(INCIDENTS.length);
            }
            // At least one simulated incident in every patrol.
            int slot = p.getRandom().nextInt(incident.length);
            incident[slot] = 1 + p.getRandom().nextInt(INCIDENTS.length - 1);
        }
        profile.shiftJob = null; // a legacy phone mini-game cannot overlap a world shift
        ACTIVE.put(p.getUUID(), new Shift(sl, courier, false, base, now, stops, incident));
        msg(p, courier ? "courier_start" : "guard_start");
        return status(p);
    }

    private static int startHauler(ServerPlayer p, CityLayout l, ServerLevel sl, PlayerData.Profile profile, long now) {
        int[] g = l.garage();
        BlockPos base = l.abs(g[0] + 4, 0, g[1] + 15);
        List<BlockPos> stops = FuelHaulerOps.planRoute(sl, l, base, p.getRandom());
        if (stops.isEmpty()) return fail(p, "no_fuel_route");
        Shift s = new Shift(sl, false, true, base, now, stops, new int[0]);
        s.routeBonus = FuelHaulerOps.routeBonus(base, stops);
        var tanker = FuelHaulerOps.prepareTanker(sl, l, p);
        if (tanker != null) {
            if (tanker.getCisternFuel() > 0) return fail(p, "empty_tanker");
            s.tankerId = tanker.getUUID();
            s.ownTanker = !tanker.isShiftLoan();
        }
        profile.shiftJob = null;
        ACTIVE.put(p.getUUID(), s);
        msg(p, s.ownTanker ? "hauler_start_own" : "hauler_start_loan", coords(base));
        return status(p);
    }

    private static double distance2(BlockPos a, BlockPos b) {
        double x = (double) a.getX() - b.getX(), z = (double) a.getZ() - b.getZ();
        return x * x + z * z;
    }

    private static boolean near(ServerPlayer p, BlockPos pos, int radius) {
        return Math.abs(p.getY() - pos.getY()) <= 2 && distance2(p.blockPosition(), pos) <= radius * radius
            && p.serverLevel().hasChunkAt(pos);
    }

    private static Shift current(ServerPlayer p) {
        Shift s = ACTIVE.get(p.getUUID());
        if (s != null && (p.serverLevel() != s.level || !eligible(p) || s.level.getGameTime() - s.start >= s.window())) {
            ACTIVE.remove(p.getUUID());
            if (s.hauler) FuelHaulerOps.release(s.level, s.tankerId);
            clearGuide(p);
            msg(p, "expired");
            return null;
        }
        return s;
    }

    public static int cancel(ServerPlayer p) {
        Shift s = ACTIVE.remove(p.getUUID());
        if (s == null) return fail(p, "none");
        if (s.hauler) FuelHaulerOps.release(s.level, s.tankerId);
        clearGuide(p);
        msg(p, "cancelled");
        return 1;
    }

    public static int status(ServerPlayer p) {
        Shift s = current(p);
        if (s == null) return fail(p, "none");
        if ((s.courier || s.hauler) && s.pickedUp < 0) msg(p, s.hauler ? "hauler_pickup" : "pickup", coords(s.base));
        else if (s.done.cardinality() == s.stops.size()) msg(p, s.hauler ? "hauler_return" : "return", coords(s.base));
        else for (int i = 0; i < s.stops.size(); i++) {
            if (s.done.get(i)) continue;
            msg(p, s.hauler ? "hauler_point" : "point", i + 1, coords(s.stops.get(i)));
            if (!s.courier && !s.hauler) break;
        }
        long ticks = s.level.getGameTime() - s.start;
        msg(p, "time", (s.window() - ticks + 19) / 20);
        button(p, "interact", "/cityjob check");
        guide(p, s);
        return 1;
    }

    public static boolean onFuelPump(ServerPlayer p, BlockPos pumpPos) {
        Shift s = current(p);
        if (s == null || !s.hauler) return false;
        if (distance2(pumpPos, target(p, s)) > 18 * 18) return false;
        check(p);
        return true;
    }

    public static int check(ServerPlayer p) {
        Shift s = current(p);
        if (s == null) return fail(p, "none");
        if (s.hauler) return checkHauler(p, s);
        if (s.courier && s.pickedUp < 0) {
            if (!near(p, s.base, 4)) return fail(p, "not_here");
            s.pickedUp = s.level.getGameTime();
            msg(p, "packed");
            return status(p);
        }
        if (s.done.cardinality() == s.stops.size()) {
            if (!near(p, s.base, 4)) return fail(p, "not_here");
            ACTIVE.remove(p.getUUID()); // before settlement; repeating the command cannot pay twice
            clearGuide(p);
            var pd = PlayerData.get(p.server);
            pd.profile(p.getUUID()).lastShift = s.level.getGameTime();
            pd.setDirty();
            boolean bonus = s.courier ? s.level.getGameTime() - s.pickedUp <= EXPRESS : !s.mistake;
            int pay = (s.courier ? COURIER_PAY : GUARD_PAY) + (bonus ? BONUS : 0);
            Economy.addIncome(p, pay);
            msg(p, "paid", pay, bonus ? BONUS : 0);
            PhoneService.send(p);
            return 1;
        }
        if (s.courier) {
            for (int i = 0; i < s.stops.size(); i++) {
                if (!s.done.get(i) && near(p, s.stops.get(i), 4)) {
                    s.done.set(i);
                    msg(p, "delivered", s.done.cardinality(), s.stops.size());
                    return status(p);
                }
            }
            return fail(p, "not_here");
        }
        int next = s.done.nextClearBit(0);
        if (!near(p, s.stops.get(next), 3)) return fail(p, "not_here");
        s.inspected = next;
        msg(p, "incident." + INCIDENTS[s.incident[next]]);
        for (String action : ACTIONS) button(p, "action." + action, "/cityjob report " + action);
        return 1;
    }

    private static int checkHauler(ServerPlayer p, Shift s) {
        int res = FuelHaulerOps.step(p, s.level, s.base, s.stops, s.done, s.pickedUp < 0, s.tankerId,
            id -> s.tankerId = id);
        if (res < 0) return 0;
        if (res == 1) { s.pickedUp = s.level.getGameTime(); return status(p); }
        if (res == 2) return status(p);
        ACTIVE.remove(p.getUUID());
        FuelHaulerOps.release(s.level, s.tankerId);
        clearGuide(p);
        var pd = PlayerData.get(p.server);
        var prof = pd.profile(p.getUUID());
        prof.lastShift = s.level.getGameTime();
        prof.jobXp.merge(HAULER, 1, Integer::sum);
        pd.setDirty();
        boolean bonus = s.ownTanker || s.level.getGameTime() - s.pickedUp <= HAULER_EXPRESS;
        int extra = s.routeBonus + (bonus ? HAULER_BONUS : 0);
        int pay = HAULER_PAY + extra;
        Economy.addIncome(p, pay);
        msg(p, "paid", pay, extra);
        PhoneService.send(p);
        return 1;
    }

    public static int report(ServerPlayer p, String action) {
        Shift s = current(p);
        if (s == null || s.courier || s.hauler || s.done.cardinality() == s.stops.size()) return fail(p, "no_report");
        int next = s.done.nextClearBit(0);
        if (!near(p, s.stops.get(next), 3)) return fail(p, "not_here");
        if (s.inspected != next) return fail(p, "inspect_first");
        if (!ACTIONS[s.incident[next]].equals(action)) {
            s.mistake = true;
            return fail(p, "wrong_report");
        }
        s.done.set(next);
        msg(p, "reported");
        return status(p);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !active(p)) return;
        Shift s = current(p);
        if (s == null) return;
        if (p.tickCount % 10 == 0) beacon(p, target(p, s));
        if (p.tickCount % 20 == 0) guide(p, s);
    }

    // ---------------------------------------------------------------- where to go

    /** The point the player has to reach now: pickup, the nearest open address, the next patrol point or the base. */
    static BlockPos target(ServerPlayer p, Shift s) {
        if ((s.courier || s.hauler) && s.pickedUp < 0) return s.base;
        if (s.done.cardinality() == s.stops.size()) return s.base;
        if (!s.courier && !s.hauler) return s.stops.get(s.done.nextClearBit(0));
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < s.stops.size(); i++) {
            if (s.done.get(i)) continue;
            double d = distance2(p.blockPosition(), s.stops.get(i));
            if (d < bestD) { bestD = d; best = s.stops.get(i); }
        }
        return best == null ? s.base : best;
    }

    private static String targetKind(Shift s) {
        if (s.hauler) {
            if (s.pickedUp < 0) return "tanker_load";
            return s.done.cardinality() == s.stops.size() ? "tanker_return" : "tanker_drop";
        }
        if (s.courier && s.pickedUp < 0) return "pickup";
        if (s.done.cardinality() == s.stops.size()) return "return";
        return s.courier ? "drop" : "patrol";
    }

    /** HUD line on the client: what, where, how much time is left. */
    private static void guide(ServerPlayer p, Shift s) {
        BlockPos t = target(p, s);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("on", true);
        tag.putInt("x", t.getX());
        tag.putInt("y", t.getY());
        tag.putInt("z", t.getZ());
        tag.putString("kind", targetKind(s));
        tag.putInt("done", s.done.cardinality());
        tag.putInt("total", s.stops.size());
        tag.putLong("left", Math.max(0, (s.window() - (s.level.getGameTime() - s.start) + 19) / 20));
        Net.send(p, "job_target", tag);
    }

    private static void clearGuide(ServerPlayer p) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("on", false);
        Net.send(p, "job_target", tag);
    }

    /** A column of light over the target, sent to this player only and visible from far away. */
    private static void beacon(ServerPlayer p, BlockPos t) {
        double x = t.getX() + 0.5, z = t.getZ() + 0.5;
        for (int i = 0; i < 8; i++) {
            p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, x, t.getY() + 0.3 + i * 0.7, z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        p.serverLevel().sendParticles(p, ParticleTypes.HAPPY_VILLAGER, true, x, t.getY() + 0.2, z, 4, 0.6, 0.05, 0.6, 0.0);
    }

    public static boolean assigned(com.maniaccity.entity.CarEntity car) {
        Shift s = ACTIVE.get(car.getOwner());
        return s != null && s.level == car.level() && car.getUUID().equals(s.tankerId);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        Shift s = ACTIVE.remove(e.getEntity().getUUID());
        if (s != null && s.hauler) FuelHaulerOps.release(s.level, s.tankerId);
    }

    @SubscribeEvent public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent e) { ACTIVE.clear(); }

    private static String coords(BlockPos p) { return p.getX() + ", " + p.getY() + ", " + p.getZ(); }
    private static int fail(ServerPlayer p, String key, Object... args) { msg(p, key, args); return 0; }
    private static void msg(ServerPlayer p, String key, Object... args) { p.sendSystemMessage(Component.translatable(PREFIX + key, args)); }
    private static void button(ServerPlayer p, String key, String command) {
        p.sendSystemMessage(Component.translatable(PREFIX + key).withStyle(s ->
            s.withColor(net.minecraft.ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))));
    }
}
