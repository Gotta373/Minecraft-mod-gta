package com.maniaccity.car;

/**
 * Materials of the car models. A material is an int: the low byte is the swatch in the 8x4 colour atlas
 * (textures/entity/car/atlas.png, every swatch is 4x4 pixels), the next bits say which paint colour tints it
 * and whether it glows or flashes. Pure data, no Minecraft classes, so the preview tool can use it too.
 */
public final class Mat {
    private Mat() {}

    /** "No face": the builder skips it. */
    public static final int NONE = -1;

    // ---- swatches ----
    public static final int S_WHITE = 0, S_BLACK = 1, S_CHROME = 2, S_GLASS = 3, S_TIRE = 4, S_RIM = 5, S_HEAD = 6, S_TAIL = 7,
        S_AMBER = 8, S_UNDER = 9, S_DASH = 10, S_SEAT = 11, S_RED = 12, S_BLUE = 13, S_YELLOW = 14, S_GREEN = 15,
        S_ORANGE = 16, S_SILVER = 17, S_GOLD = 18, S_WOOD = 19, S_DKGLASS = 20, S_PLATE = 21, S_CARBON = 22, S_DKRED = 23,
        S_LBLUE = 24, S_LRED = 25, S_NAVY = 26, S_BEIGE = 27, S_GRAY = 28, S_BROWN = 29, S_DKGRAY = 30, S_LGRAY = 31;

    /** Atlas colours (ARGB), index = swatch. */
    public static final int[] ARGB = {
        0xFFFFFFFF, 0xFF16181C, 0xFFCFD4DA, 0x789DC2DC, 0xFF1A1A1C, 0xFFC4C8CC, 0xFFFFF4D0, 0xFFD01818,
        0xFFFFA31A, 0xFF2A2C30, 0xFF25272B, 0xFFD8D8D8, 0xFFC62828, 0xFF1D4FA8, 0xFFF2C200, 0xFF2E7D32,
        0xFFEE7A10, 0xFFA9B0B8, 0xFFC9A227, 0xFF6B4423, 0xFF18232D, 0xFFE9E9E0, 0xFF222428, 0xFF7A1010,
        0xFF3D86FF, 0xFFFF3030, 0xFF14264A, 0xFFC8B48A, 0xFF6B7078, 0xFF5A3A22, 0xFF3A3D42, 0xFF9A9EA4};

    public static final int COLS = 8, ROWS = 4, CELL = 4, ATLAS_W = COLS * CELL, ATLAS_H = ROWS * CELL;

    // ---- flags ----
    public static final int TINT_BODY = 1 << 8, TINT_ACCENT = 2 << 8, TINT_INT = 3 << 8;
    /** Full brightness while the engine runs (head and tail lights). */
    public static final int EMIT = 1 << 10;
    /** Light bar segments: flash with the engine on, otherwise dim. */
    public static final int FLASH_RED = 1 << 11, FLASH_BLUE = 1 << 12;

    // ---- ready materials ----
    public static final int PAINT = S_WHITE | TINT_BODY;
    public static final int ACCENT = S_WHITE | TINT_ACCENT;
    public static final int SEAT = S_SEAT | TINT_INT;
    public static final int BLACK = S_BLACK, CHROME = S_CHROME, GLASS = S_GLASS, TIRE = S_TIRE, RIM = S_RIM,
        UNDER = S_UNDER, DASH = S_DASH, RED = S_RED, BLUE = S_BLUE, YELLOW = S_YELLOW, GREEN = S_GREEN, ORANGE = S_ORANGE,
        SILVER = S_SILVER, GOLD = S_GOLD, WOOD = S_WOOD, DKGLASS = S_DKGLASS, PLATE = S_PLATE, CARBON = S_CARBON,
        DKRED = S_DKRED, NAVY = S_NAVY, BEIGE = S_BEIGE, GRAY = S_GRAY, BROWN = S_BROWN, DKGRAY = S_DKGRAY, LGRAY = S_LGRAY,
        WHITE = S_WHITE;
    public static final int HEAD = S_HEAD | EMIT, TAIL = S_TAIL | EMIT, AMBER = S_AMBER | EMIT;
    public static final int BAR_RED = S_LRED | FLASH_RED, BAR_BLUE = S_LBLUE | FLASH_BLUE;

    public static int swatch(int m) { return m & 0xFF; }

    /** 0 none, 1 body colour, 2 accent colour, 3 interior colour. */
    public static int tint(int m) { return (m >> 8) & 3; }

    public static boolean translucent(int m) { return swatch(m) == S_GLASS; }
}
