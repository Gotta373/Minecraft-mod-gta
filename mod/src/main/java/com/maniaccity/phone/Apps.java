package com.maniaccity.phone;

import java.util.List;

/**
 * === APP LIBRARY ===
 * Every app of the phone. System apps come with the phone, the others are downloaded in the Play Market (needs a signal).
 * Add an app: one line here, lang keys "gui.maniaccity.app.<id>" (+ ".desc"), an icon in client/PhoneIcons and its page in PhoneScreen.
 * online = needs a cell signal to work; games and the navigator work anywhere.
 */
public final class Apps {
    private Apps() {}

    public record App(String id, int price, boolean online, boolean system, String group) {}

    public static final List<App> ALL = List.of(
        new App("store", 0, true, true, "sys"),
        new App("messenger", 0, true, true, "sys"),
        new App("sos", 0, true, true, "sys"),
        new App("bank", 0, true, true, "sys"),
        new App("mail", 0, true, true, "sys"),
        new App("city", 0, true, true, "sys"),
        new App("social", 0, true, false, "app"),
        new App("jobs", 0, true, false, "app"),
        new App("taxi", 0, true, false, "app"),
        new App("maps", 0, false, false, "app"),
        new App("weather", 0, true, false, "app"),
        new App("eats", 0, true, false, "shop"),
        new App("fashion", 0, true, false, "shop"),
        new App("bazaar", 0, true, false, "shop"),
        new App("home", 0, true, false, "shop"),
        new App("snake", 0, false, false, "game"),
        new App("g2048", 10, false, false, "game"),
        new App("mines", 15, false, false, "game"),
        new App("memory", 5, false, false, "game"));

    public static App get(String id) {
        for (App a : ALL) if (a.id().equals(id)) return a;
        return null;
    }

    /** How many downloaded apps fit into a phone of this tier (better phones have more memory). */
    public static int capacity(int tier) {
        return switch (Math.max(0, Math.min(3, tier))) { case 0 -> 6; case 1 -> 8; case 2 -> 11; default -> 15; };
    }
}
