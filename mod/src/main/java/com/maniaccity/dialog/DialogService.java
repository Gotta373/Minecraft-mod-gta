package com.maniaccity.dialog;

import com.maniaccity.Tuning;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.entity.Skins;
import com.maniaccity.item.PhoneItem;
import com.maniaccity.library.Professions;
import com.maniaccity.mechanic.TrustMechanic;
import com.maniaccity.net.Net;
import com.maniaccity.phone.Coverage;
import com.maniaccity.phone.Favors;
import com.maniaccity.phone.PhoneService;
import com.maniaccity.phone.ShopService;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * === NPC DIALOGUE ===
 * Right click on a citizen opens a window (see client/DialogScreen). The server owns the whole conversation: the window
 * only shows the line and the options sent in the "dialog" packet and answers with "dialog_act" (option id + menu).
 * Menus: main, favors, dirs. Add an option: a case in {@link #act}, a line in {@link #options}, a lang key "dlg.maniaccity.opt.ID".
 */
public final class DialogService {
    private DialogService() {}

    private static final Random RNG = new Random();
    private static final double RANGE_SQ = 49.0D;
    private static final long TALK_COOLDOWN = 600L;
    private static final int TALK_TRUST_CAP = 55;

    public static void open(ServerPlayer p, CitizenEntity c) {
        c.beginTalk(p, 600);
        Component line;
        if (c.isYouth()) {
            line = Component.translatable("dlg.maniaccity.youth." + c.getProfession().id().getPath());
        } else if (c.getProfession().isLaw()) {
            line = Component.translatable("dlg.maniaccity.greet.law");
        } else {
            float trust = c.getTrust(p.getUUID());
            String tier = trust >= 50.0F ? "friend" : trust < 8.0F ? "cold" : "normal";
            line = Component.translatable("dlg.maniaccity.greet." + tier + "." + RNG.nextInt(tier.equals("cold") ? 2 : 3));
            if (tier.equals("friend")) c.gesture(CitizenEntity.GESTURE_WAVE, 40);
        }
        send(p, c, "main", line, false);
    }

    /** A "dialog_act" packet: {id: citizen uuid, opt: option id, menu: menu the option was in}. */
    public static void act(ServerPlayer p, CompoundTag t) {
        UUID id;
        try {
            id = UUID.fromString(t.getString("id"));
        } catch (IllegalArgumentException e) {
            return;
        }
        Entity e = Levels.findEntity(p.server, id);
        String opt = t.getString("opt");
        if (!(e instanceof CitizenEntity c)) {
            if (!opt.equals("bye")) closeWindow(p);
            return;
        }
        if (opt.equals("bye")) {
            if (c.getTalkTarget() == p) c.endTalk();
            return;
        }
        if (!c.isAlive() || c.level() != p.level() || c.distanceToSqr(p) > RANGE_SQ || c.isBound()) {
            if (c.getTalkTarget() == p) c.endTalk();
            closeWindow(p);
            return;
        }
        c.beginTalk(p, 600);
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        String menu = t.getString("menu");
        if (!menu.equals("favors") && !menu.equals("dirs")) menu = "main";
        String next = menu;
        if (c.isYouth() && !opt.equals("talk") && !opt.equals("joke")) return;
        Component line;
        switch (opt) {
            case "talk" -> line = talk(p, c);
            case "joke" -> line = joke(p, c);
            case "gift" -> line = reply(TrustMechanic.gift(p, c), "");
            case "number" -> line = hasPhone(p) ? reply(Favors.number(p, pd, pr, c)) : reply("number_nophone", "");
            case "follow" -> line = reply(Favors.follow(p, c));
            case "wait" -> {
                if (c.getLureTarget() == p) {
                    c.stopLure();
                    line = reply("wait_ok", "");
                } else {
                    line = reply("wait_none", "");
                }
            }
            case "favors" -> {
                next = "favors";
                line = reply("favors_ask", "");
            }
            case "directions" -> {
                next = "dirs";
                line = reply("dirs_ask", "");
            }
            case "back" -> {
                next = "main";
                line = reply("more", "");
            }
            case "borrow" -> line = reply(Favors.borrow(p, c, pr.contacts.get(c.getUUID())));
            case "errand" -> line = com.maniaccity.transit.TransitErrands.ask(p,c);
            case "hire" -> line = reply(Favors.hire(p, pr, c));
            case "dismiss" -> line = reply(Favors.dismiss(p, pr, c));
            case "alms" -> {
                if (c.getProfession() != Professions.BUM) {
                    return;
                }
                long now = p.level().getGameTime();
                if (c.getPersistentData().contains("alms_cd") && now - c.getPersistentData().getLong("alms_cd") < TALK_COOLDOWN) {
                    line = reply("talk_tired", "");
                } else if (!Economy.has(p, 5L)) {
                    line = reply("alms_poor", "");
                } else {
                    c.getPersistentData().putLong("alms_cd", now);
                    Economy.take(p, 5L);
                    c.addTrust(p.getUUID(), 10.0F);
                    com.maniaccity.civic.Civic.help(p, com.maniaccity.civic.Civic.POOR, 0.4F, 3.0F);
                    line = reply("alms_ok", "");
                }
            }
            case "trade" -> {
                if (ShopService.canTrade(c)) ShopService.open(p, c);
                return;
            }
            default -> {
                if (!opt.startsWith("dir")) return;
                int idx;
                try {
                    idx = Integer.parseInt(opt.substring(3));
                } catch (NumberFormatException ex) {
                    return;
                }
                line = directions(p, c, idx);
            }
        }
        send(p, c, next, line, false);
    }

    // ---- replies ----

    private static Component reply(Favors.Reply r) {
        return reply(r.key(), r.arg());
    }

    private static Component reply(String key, String arg) {
        return arg.isEmpty() ? Component.translatable("dlg.maniaccity.reply." + key) : Component.translatable("dlg.maniaccity.reply." + key, arg);
    }

    /** Who the citizen sounds like: the profession or the social class of their skin. */
    private static String voice(CitizenEntity c) {
        if (c.getProfession().isLaw()) return "law";
        if (c.getProfession().isFamous()) return "star";
        if (c.getProfession() == Professions.BUM) return "bum";
        int skin = c.getSkin();
        return Skins.CLASSES[skin >= 0 ? Skins.classOf(skin) : Skins.MIDDLE];
    }

    private static boolean tired(CitizenEntity c, long now) {
        return c.getPersistentData().contains("talk_cd") && now - c.getPersistentData().getLong("talk_cd") < TALK_COOLDOWN;
    }

    private static Component talk(ServerPlayer p, CitizenEntity c) {
        long now = p.level().getGameTime();
        c.gesture(CitizenEntity.GESTURE_TALK, 60);
        if (tired(c, now)) return reply("talk_tired", "");
        c.getPersistentData().putLong("talk_cd", now);
        if (c.getTrust(p.getUUID()) < TALK_TRUST_CAP) c.addTrust(p.getUUID(), 2.0F);
        if (c.isYouth()) return Component.translatable("dlg.maniaccity.youth.chat." + RNG.nextInt(3));
        return Component.translatable("dlg.maniaccity.talk." + voice(c) + "." + RNG.nextInt(3));
    }

    private static Component joke(ServerPlayer p, CitizenEntity c) {
        long now = p.level().getGameTime();
        c.gesture(CitizenEntity.GESTURE_TALK, 60);
        if (tired(c, now)) return reply("talk_tired", "");
        c.getPersistentData().putLong("talk_cd", now);
        if (RNG.nextFloat() < 0.55F && !c.getProfession().isLaw()) {
            if (c.getTrust(p.getUUID()) < 70.0F) c.addTrust(p.getUUID(), 3.0F);
            return Component.translatable("dlg.maniaccity.joke.ok." + RNG.nextInt(3));
        }
        c.addTrust(p.getUUID(), -2.0F);
        return Component.translatable("dlg.maniaccity.joke.bad." + RNG.nextInt(3));
    }

    private static Component directions(ServerPlayer p, CitizenEntity c, int idx) {
        if (c.getTrust(p.getUUID()) < 8.0F) return reply("dir_no", "");
        List<PhoneService.Dest> ds = PhoneService.taxiDestinations(p);
        if (idx < 0 || idx >= ds.size()) return reply("dir_none", "");
        PhoneService.Dest d = ds.get(idx);
        int dx = d.pos().getX() - p.getBlockX(), dz = d.pos().getZ() - p.getBlockZ();
        int dist = (int) Math.sqrt((double) dx * dx + (double) dz * dz);
        return Component.translatable("dlg.maniaccity.reply.dir_tell", Component.translatable(d.key()), dist,
            Component.translatable("gui.maniaccity.dir." + Coverage.dir8(dx, dz)));
    }

    private static boolean hasPhone(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).getItem() instanceof PhoneItem) return true;
        }
        return false;
    }

    // ---- the packet ----

    private static void closeWindow(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("close", true);
        Net.send(p, "dialog", t);
    }

    private static void option(ListTag list, String id, String label, int need) {
        CompoundTag o = new CompoundTag();
        o.putString("id", id);
        o.putString("label", label);
        o.putInt("need", need);
        list.add(o);
    }

    private static ListTag options(ServerPlayer p, CitizenEntity c, String menu) {
        ListTag out = new ListTag();
        if (c.isYouth()) {
            option(out, "talk", "", 0); option(out, "joke", "", 0); option(out, "bye", "", 0);
            return out;
        }
        PlayerData.Profile pr = PlayerData.get(p.server).profile(p.getUUID());
        switch (menu) {
            case "favors" -> {
                option(out, "borrow", "", (int) Tuning.TRUST_TO_BORROW);
                if(c.homeCity()!=null||!pr.transitErrand.isEmpty())option(out,"errand","",0);
                if (p.getUUID().equals(c.getBoss())) option(out, "dismiss", "", 0);
                else if (!c.getProfession().isLaw() && !c.getProfession().isFamous()) option(out, "hire", "", (int) Tuning.TRUST_TO_HIRE);
                option(out, "directions", "", 0);
                if (c.getLureTarget() == p) option(out, "wait", "", 0);
                option(out, "back", "", 0);
            }
            case "dirs" -> {
                List<PhoneService.Dest> ds = PhoneService.taxiDestinations(p);
                for (int i = 0; i < ds.size(); i++) option(out, "dir" + i, ds.get(i).key(), 0);
                option(out, "back", "", 0);
            }
            default -> {
                option(out, "talk", "", 0);
                option(out, "joke", "", 0);
                if (TrustMechanic.isGift(p.getMainHandItem())) option(out, "gift", "", 0);
                if (!pr.contacts.containsKey(c.getUUID()) && !c.getProfession().isLaw() && hasPhone(p)) {
                    option(out, "number", "", (int) (Tuning.TRUST_TO_GIVE_NUMBER * (c.getProfession().isFamous() ? 2.5F : 1.0F)));
                }
                option(out, "follow", "", c.getProfession().isLaw() ? 0 : (int) Tuning.TRUST_TO_LURE);
                option(out, "favors", "", 0);
                if (ShopService.canTrade(c)) option(out, "trade", "", 0);
                if (c.getProfession() == Professions.BUM) option(out, "alms", "", 0);
            }
        }
        option(out, "bye", "", 0);
        return out;
    }

    /** The texture of the citizen (a path under textures/ in this mod's namespace), the same one the renderer uses. */
    private static String texture(CitizenEntity c) {
        return Skins.texture(c);
    }

    private static void send(ServerPlayer p, CitizenEntity c, String menu, Component line, boolean close) {
        CompoundTag t = new CompoundTag();
        t.putString("id", c.getUUID().toString());
        t.putString("name", c.getBaseName());
        t.putString("prof", c.getProfession().translationKey());
        t.putBoolean("star", c.getProfession().isFamous());
        t.putInt("trust", (int) c.getTrust(p.getUUID()));
        t.putString("tex", texture(c));
        t.putString("menu", menu);
        t.putString("line", Component.Serializer.toJson(line));
        t.putBoolean("close", close);
        t.put("options", options(p, c, menu));
        Net.send(p, "dialog", t);
    }
}
