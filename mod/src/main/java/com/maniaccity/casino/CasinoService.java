package com.maniaccity.casino;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of the casino: slots, roulette, blackjack. Everything is decided here, the client only shows it.
 * Betting dirty chips returns clean winnings (that is laundering, at the house edge). When a player owns the
 * casino, what the house wins goes into its vault.
 */
public final class CasinoService {
    private CasinoService() {}

    private static final int[] SLOT_WEIGHT = {30, 25, 20, 15, 7, 3};
    private static final int[] SLOT_PAY = {4, 6, 10, 20, 50, 150};
    private static final Set<Integer> REDS = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    private static final class Bj {
        final List<Integer> deck = new ArrayList<>(), player = new ArrayList<>(), dealer = new ArrayList<>();
        int bet;
        boolean dirty;
    }

    private static final Map<UUID, Bj> BJ = new HashMap<>();

    public static void clearState() { BJ.clear(); }
    public static void clearPlayer(UUID id) { BJ.remove(id); }

    public static String siteKey(ServerLevel sl, BlockPos pos) {
        return PlayerData.propKey(Levels.dimOf(sl), pos);
    }

    /** The casino deed position of the city the player is standing in, if they are close to the casino. */
    @Nullable
    private static BlockPos site(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        CityData data = CityData.get(sl.getServer());
        int idx = data.nearestCity(Levels.dimOf(sl), p.position(), 200.0D);
        if (idx < 0) return null;
        CityInfo info = data.cities.get(idx);
        BlockPos deed = CityLayout.of(info).casinoDeed();
        return p.blockPosition().distSqr(deed) < 30 * 30 ? deed : null;
    }

    public static void open(ServerPlayer p) {
        send(p, null, null, "");
    }

    public static void handle(ServerPlayer p, CompoundTag d) {
        BlockPos deed = site(p);
        if (deed == null) return;
        String a = d.getString("a");
        int bet = d.getInt("bet");
        boolean dirty = d.getBoolean("dirty");
        RandomSource r = p.getRandom();
        Bj bj = BJ.get(p.getUUID());
        switch (a) {
            case "slots" -> {
                if (bj != null || !stake(p, bet, dirty)) return;
                int[] reels = new int[3];
                for (int i = 0; i < 3; i++) reels[i] = pick(r);
                long pay = 0;
                if (reels[0] == reels[1] && reels[1] == reels[2]) pay = (long) bet * SLOT_PAY[reels[0]];
                else if (reels[0] == reels[1] || reels[1] == reels[2] || reels[0] == reels[2]) pay = bet;
                CompoundTag extra = new CompoundTag();
                extra.putIntArray("reels", reels);
                finish(p, deed, bet, pay, dirty, extra, "slots");
            }
            case "roulette" -> {
                if (bj != null || !stake(p, bet, dirty)) return;
                int n = r.nextInt(37);
                String c = d.getString("choice");
                boolean red = REDS.contains(n);
                long pay = 0;
                switch (c) {
                    case "red" -> pay = red ? 2L * bet : 0;
                    case "black" -> pay = n != 0 && !red ? 2L * bet : 0;
                    case "even" -> pay = n != 0 && n % 2 == 0 ? 2L * bet : 0;
                    case "odd" -> pay = n % 2 == 1 ? 2L * bet : 0;
                    case "low" -> pay = n >= 1 && n <= 18 ? 2L * bet : 0;
                    case "high" -> pay = n >= 19 ? 2L * bet : 0;
                    default -> {
                        if (c.startsWith("n:")) {
                            try { pay = Integer.parseInt(c.substring(2)) == n ? 36L * bet : 0; } catch (NumberFormatException ignored) {}
                        }
                    }
                }
                CompoundTag extra = new CompoundTag();
                extra.putInt("num", n);
                finish(p, deed, bet, pay, dirty, extra, "roulette");
            }
            case "bj_deal" -> {
                if (bj != null || !stake(p, bet, dirty)) return;
                Bj g = new Bj();
                g.bet = bet;
                g.dirty = dirty;
                for (int i = 0; i < 52; i++) g.deck.add(i);
                Collections.shuffle(g.deck, new java.util.Random(r.nextLong()));
                g.player.add(g.deck.remove(0)); g.dealer.add(g.deck.remove(0));
                g.player.add(g.deck.remove(0)); g.dealer.add(g.deck.remove(0));
                BJ.put(p.getUUID(), g);
                if (total(g.player) == 21) {
                    long pay = total(g.dealer) == 21 ? g.bet : g.bet * 5L / 2;
                    endBj(p, deed, g, pay);
                } else {
                    send(p, g, null, "");
                }
            }
            case "bj_hit" -> {
                if (bj == null) return;
                bj.player.add(bj.deck.remove(0));
                int t = total(bj.player);
                if (t > 21) endBj(p, deed, bj, 0);
                else if (t == 21) stand(p, deed, bj);
                else send(p, bj, null, "");
            }
            case "bj_stand" -> {
                if (bj != null) stand(p, deed, bj);
            }
            default -> send(p, bj, null, "");
        }
    }

    private static int pick(RandomSource r) {
        int x = r.nextInt(100), acc = 0;
        for (int i = 0; i < SLOT_WEIGHT.length; i++) {
            acc += SLOT_WEIGHT[i];
            if (x < acc) return i;
        }
        return 0;
    }

    private static boolean stake(ServerPlayer p, int bet, boolean dirty) {
        if (bet < 10 || bet > Tuning.CASINO_MAX_BET) return false;
        boolean ok = dirty ? Economy.takeDirty(p, bet) : Economy.take(p, bet);
        if (!ok) send(p, BJ.get(p.getUUID()), null, "no_money");
        return ok;
    }

    private static void stand(ServerPlayer p, BlockPos deed, Bj g) {
        while (total(g.dealer) < 17) g.dealer.add(g.deck.remove(0));
        int pl = total(g.player), de = total(g.dealer);
        long pay = de > 21 || pl > de ? 2L * g.bet : pl == de ? g.bet : 0;
        endBj(p, deed, g, pay);
    }

    private static void endBj(ServerPlayer p, BlockPos deed, Bj g, long pay) {
        BJ.remove(p.getUUID());
        CompoundTag extra = new CompoundTag();
        extra.putIntArray("pl", g.player.stream().mapToInt(Integer::intValue).toArray());
        extra.putIntArray("de", g.dealer.stream().mapToInt(Integer::intValue).toArray());
        finish(p, deed, g.bet, pay, g.dirty, extra, "blackjack");
    }

    /** Pays out (clean money), books the house result and tells the client. */
    private static void finish(ServerPlayer p, BlockPos deed, int bet, long pay, boolean dirty, CompoundTag extra, String game) {
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        if (pay > 0) {
            pr.money += pay;
            if (dirty) pr.laundered += pay;
        }
        PlayerData.Casino house = pd.casinos.get(siteKey(p.serverLevel(), deed));
        if (house != null && !house.owner.equals(p.getUUID())) house.vault += bet - pay;
        pd.setDirty();
        String mk = pay > bet ? "win" : pay == bet ? "push" : "lose";
        extra.putString("game", game);
        extra.putLong("pay", pay);
        send(p, null, extra, mk);
    }

    private static void send(ServerPlayer p, @Nullable Bj live, @Nullable CompoundTag extra, String mk) {
        PlayerData.Profile pr = PlayerData.get(p.server).profile(p.getUUID());
        CompoundTag t = extra != null ? extra : new CompoundTag();
        t.putLong("balance", pr.money);
        t.putLong("dirtyBalance", pr.dirty);
        t.putString("mk", mk);
        if (live != null) {
            t.putBoolean("active", true);
            t.putIntArray("pl", live.player.stream().mapToInt(Integer::intValue).toArray());
            t.putIntArray("de", new int[]{live.dealer.get(0), -1});
            t.putInt("bjBet", live.bet);
        }
        Net.send(p, "casino", t);
    }

    /** Blackjack hand value: aces count 11 until that would bust. */
    public static int total(List<Integer> hand) {
        int sum = 0, aces = 0;
        for (int c : hand) {
            int rank = c % 13;
            if (rank == 0) { aces++; sum += 11; }
            else sum += Math.min(10, rank + 1);
        }
        while (sum > 21 && aces-- > 0) sum -= 10;
        return sum;
    }
}
