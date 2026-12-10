package com.maniaccity.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.HashMap;
import java.util.Map;

/**
 * Detailed modern smartphone app icons: squircle tiles with soft drop shadow, vertical gradient,
 * glossy top specular rim, and crisp drop-shadowed pixel glyphs.
 */
public final class PhoneIcons {
    private PhoneIcons() {}

    private static final Map<String, String[]> BITS = new HashMap<>();
    private static final Map<String, Integer> COLORS = new HashMap<>();

    private static void def(String id, int color, String... rows) {
        BITS.put(id, rows);
        COLORS.put(id, color);
    }

    static {
        def("store", 0xFF1E9E62,
            ".........", ".##......", ".####....", ".######..", ".#######.", ".######..", ".####....", ".##......", ".........");
        def("messenger", 0xFF22B14C,
            ".#######.", "#########", "##.#.#.##", "#########", ".#######.", "..##.....", "..#......", ".........", ".........");
        def("sos", 0xFFE03E3E,
            ".........", "...###...", "...###...", ".#######.", ".#######.", ".#######.", "...###...", "...###...", ".........");
        def("bank", 0xFF1F74D6,
            "....#....", "..#####..", ".##.#....", ".##.#....", "..#####..", "....#.##.", "....#.##.", "..#####..", "....#....");
        def("mail", 0xFF28B0A6,
            ".........", "#########", "##.....##", "#.#...#.#", "#..#.#..#", "#...#...#", "#.......#", "#########", ".........");
        def("city", 0xFF536CC2,
            "....#....", "...###...", "#########", ".#######.", ".#.#.#.#.", ".#.#.#.#.", ".#.#.#.#.", "#########", ".........");
        def("social", 0xFFEA4682,
            ".........", ".###.###.", "#########", "#########", "#########", ".#######.", "..#####..", "...###...", "....#....");
        def("jobs", 0xFFEF7A1E,
            ".........", "...###...", "...#.#...", "#########", "#########", "####.####", "#########", "#########", ".........");
        def("taxi", 0xFFF4B928,
            ".........", "..#####..", ".#######.", "#########", "#########", "#########", ".##...##.", ".##...##.", ".........");
        def("maps", 0xFF39AA52,
            "...###...", "..#####..", ".###.###.", ".###.###.", ".#######.", "..#####..", "...###...", "....#....", "....#....");
        def("weather", 0xFF2BB0F0,
            ".........", "...###...", "..#####..", ".#######.", "#########", "#########", ".#######.", ".........", ".........");
        def("eats", 0xFFEB522A,
            ".........", "..#####..", ".#######.", "#########", "+++++++++", "#########", "+++++++++", ".#######.", ".........");
        def("fashion", 0xFFA542C4,
            ".........", "##.###.##", "#########", "#########", ".#######.", "..#####..", "..#####..", "..#####..", ".........");
        def("bazaar", 0xFFE69114,
            ".........", "...###...", "..#...#..", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", ".........");
        def("home", 0xFF875D4B,
            "....#....", "...###...", "..#####..", ".#######.", "#########", ".##...##.", ".##...##.", ".##...##.", ".........");
        def("snake", 0xFF2F9A44,
            ".........", ".#######.", ".#......#", ".#######.", ".......#.", ".#######.", ".#.......", ".#.......", ".........");
        def("g2048", 0xFFEEA045,
            ".........", ".###.###.", ".###.###.", ".###.###.", ".........", ".###.###.", ".###.###.", ".###.###.", ".........");
        def("mines", 0xFF5D788A,
            "....#....", ".#..#..#.", "..#####..", "..#####..", "#########", "..#####..", "..#####..", ".#..#..#.", "....#....");
        def("memory", 0xFF8360DB,
            "..#####..", ".##...##.", ".##...##.", ".....##..", "....##...", "....##...", ".........", "....##...", ".........");
    }

    public static int color(String id) {
        Integer c = COLORS.get(id);
        return c == null ? 0xFF55606E : c;
    }

    /** Draws the modern shaded squircle icon tile of an app. */
    public static void draw(GuiGraphics g, String id, int x, int y, int size) {
        tile(g, x, y, size, color(id));
        glyph(g, id, x, y, size, 0xFFFFFFFF);
    }

    /** A modern rounded squircle tile with drop shadow, vertical gradient, and glass top rim. */
    public static void tile(GuiGraphics g, int x, int y, int size, int color) {
        int top = lighten(color, 26);
        int bot = darken(color, 20);
        // subtle drop shadow
        g.fill(x + 2, y + size, x + size - 1, y + size + 1, 0x55000000);
        g.fill(x + size, y + 2, x + size + 1, y + size - 1, 0x33000000);
        // rounded squircle body with vertical gradient
        g.fillGradient(x + 1, y, x + size - 1, y + size, top, bot);
        g.fillGradient(x, y + 1, x + size, y + size - 1, top, bot);
        // glossy top specular rim & subtle inner bottom shade
        g.fill(x + 2, y, x + size - 2, y + 1, 0x55FFFFFF);
        g.fill(x + 1, y + 1, x + size - 1, y + 2, 0x22FFFFFF);
        g.fill(x + 2, y + size - 1, x + size - 2, y + size, 0x33000000);
    }

    public static void glyph(GuiGraphics g, String id, int x, int y, int size, int color) {
        String[] rows = BITS.get(id);
        if (rows == null) return;
        int u = size >= 22 ? 2 : 1;
        int ox = x + (size - 9 * u) / 2, oy = y + (size - 9 * u) / 2;
        int soft = (color & 0x00FFFFFF) | 0xA8000000;
        int shad = 0x44000000;
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == '#' || ch == '+') {
                    g.fill(ox + c * u + 1, oy + r * u + 1, ox + (c + 1) * u + 1, oy + (r + 1) * u + 1, shad);
                }
            }
        }
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            for (int c = 0; c < row.length(); c++) {
                char ch = row.charAt(c);
                if (ch == '#') g.fill(ox + c * u, oy + r * u, ox + (c + 1) * u, oy + (r + 1) * u, color);
                else if (ch == '+') g.fill(ox + c * u, oy + r * u, ox + (c + 1) * u, oy + (r + 1) * u, soft);
            }
        }
    }

    public static int lighten(int argb, int amount) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + amount);
        int gr = Math.min(255, ((argb >> 8) & 0xFF) + amount);
        int b = Math.min(255, (argb & 0xFF) + amount);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    public static int darken(int argb, int amount) {
        int r = Math.max(0, ((argb >> 16) & 0xFF) - amount);
        int gr = Math.max(0, ((argb >> 8) & 0xFF) - amount);
        int b = Math.max(0, (argb & 0xFF) - amount);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }
}
