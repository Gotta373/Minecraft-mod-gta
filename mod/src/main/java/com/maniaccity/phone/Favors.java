package com.maniaccity.phone;

import com.maniaccity.Tuning;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Economy;
import net.minecraft.server.level.ServerPlayer;

/**
 * Things a player can ask a citizen for, shared by the messenger and the dialogue window.
 * Each returns a reply key (text "sms.maniaccity.reply.KEY" in the messenger, "dlg.maniaccity.reply.KEY" face to face) and an argument.
 */
public final class Favors {
    private Favors() {}

    public record Reply(String key, String arg) {
        static Reply of(String key) { return new Reply(key, ""); }
    }

    /** @param contact the phone contact of this citizen (its cooldown is saved), or null when talking face to face */
    public static Reply borrow(ServerPlayer p, CitizenEntity cit, PlayerData.Contact contact) {
        long now = p.level().getGameTime();
        long until = Math.max(cit.borrowUntil, contact == null ? 0L : contact.busyUntil);
        if (now < until) return Reply.of("borrow_again");
        if (cit.getTrust(p.getUUID()) < Tuning.TRUST_TO_BORROW) return Reply.of("borrow_no");
        cit.borrowUntil = now + 24000L;
        if (contact != null) contact.busyUntil = now + 24000L;
        cit.addTrust(p.getUUID(), -5f);
        Economy.add(p, Tuning.BORROW_AMOUNT);
        return new Reply("borrow_ok", String.valueOf(Tuning.BORROW_AMOUNT));
    }

    /** Asks for the citizen's phone number: it lands in the messenger. */
    public static Reply number(ServerPlayer p, PlayerData pd, PlayerData.Profile pr, CitizenEntity cit) {
        if (pr.contacts.containsKey(cit.getUUID())) return Reply.of("number_have");
        if (cit.getProfession().isLaw()) return Reply.of("number_law");
        float need = Tuning.TRUST_TO_GIVE_NUMBER * (cit.getProfession().isFamous() ? 2.5f : 1f);
        if (cit.getTrust(p.getUUID()) < need) return new Reply("number_no", String.valueOf((int) need));
        pr.contacts.put(cit.getUUID(), new PlayerData.Contact(cit.getUUID(), cit.getBaseName(), cit.getProfession().translationKey()));
        pd.setDirty();
        return Reply.of("number_ok");
    }

    /** Ask them to come along. */
    public static Reply follow(ServerPlayer p, CitizenEntity cit) {
        if (cit.getProfession().isLaw()) return Reply.of("duty");
        if (cit.getTrust(p.getUUID()) < Tuning.TRUST_TO_LURE) return Reply.of("meet_no");
        cit.startLure(p);
        return Reply.of("meet_ok");
    }

    public static Reply hire(ServerPlayer p, PlayerData.Profile pr, CitizenEntity cit) {
        float trust = cit.getTrust(p.getUUID());
        if (p.getUUID().equals(cit.getBoss())) return Reply.of("hire_already");
        if (cit.getBoss() != null || cit.getProfession().isLaw() || cit.getProfession().isFamous()) return Reply.of("hire_busy");
        if (trust < Tuning.TRUST_TO_HIRE) return Reply.of("hire_no");
        if (pr.crew.size() >= Tuning.CREW_MAX + (pr.veteran ? 2 : 0)) return Reply.of("hire_full");
        if (!Economy.take(p, pr.veteran ? Tuning.HIRE_COST / 2 : Tuning.HIRE_COST)) return Reply.of("hire_poor");
        cit.setBoss(p.getUUID());
        pr.crew.add(cit.getUUID());
        return new Reply("hire_ok", String.valueOf(Tuning.CREW_WAGE));
    }

    public static Reply dismiss(ServerPlayer p, PlayerData.Profile pr, CitizenEntity cit) {
        if (!p.getUUID().equals(cit.getBoss())) return Reply.of("dismiss_no");
        cit.setBoss(null);
        pr.crew.remove(cit.getUUID());
        return Reply.of("dismiss_ok");
    }
}
