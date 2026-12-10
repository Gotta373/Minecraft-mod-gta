package com.maniaccity.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The small games of the phone: snake, 2048, minesweeper, memory. Each works offline.
 * A game draws itself into a W x H area (origin passed to render) and gets mouse positions relative to that origin.
 * Add a game: a Game subclass, a line in {@link #create}, an entry in phone/Apps, an icon in PhoneIcons.
 */
public final class PhoneGames {
    private PhoneGames() {}

    public static final int W = 160, H = 186;

    private static final int K_LEFT = 263, K_RIGHT = 262, K_DOWN = 264, K_UP = 265, K_A = 65, K_D = 68, K_S = 83, K_W = 87, K_R = 82;

    public abstract static class Game {
        protected final Random rnd = new Random();

        public abstract void render(GuiGraphics g, Font font, int ox, int oy, int mx, int my);

        public void click(int x, int y, int button) {}

        public boolean key(int code) { return false; }

        /** A swipe with the mouse: the distance moved while the button was held. */
        public void drag(int dx, int dy) {}

        public void tick() {}

        public abstract int score();

        public abstract boolean over();

        public abstract void restart();
    }

    public static Game create(String id) {
        Game g = switch (id) {
            case "snake" -> new Snake();
            case "g2048" -> new G2048();
            case "mines" -> new Mines();
            case "memory" -> new Memory();
            default -> null;
        };
        if (g != null) g.restart();
        return g;
    }

    // ---- shared bits ----

    /** Direction index of a key: 0 left, 1 up, 2 down, 3 right; -1 for other keys. */
    private static int dirOfKey(int code) {
        if (code == K_LEFT || code == K_A) return 0;
        if (code == K_UP || code == K_W) return 1;
        if (code == K_DOWN || code == K_S) return 2;
        if (code == K_RIGHT || code == K_D) return 3;
        return -1;
    }

    private static final int PAD_X = 8, PAD_W = 34, PAD_STEP = 38, PAD_H = 18;

    /** The four arrow buttons (left, up, down, right) at the given y. */
    private static void pad(GuiGraphics g, int ox, int oy, int mx, int my) {
        for (int i = 0; i < 4; i++) {
            int x = ox + PAD_X + i * PAD_STEP;
            boolean hot = mx >= x && mx < x + PAD_W && my >= oy && my < oy + PAD_H;
            g.fill(x, oy, x + PAD_W, oy + PAD_H, hot ? 0xFF4A5A78 : 0xFF33405A);
            tri(g, x + PAD_W / 2, oy + PAD_H / 2, i, 0xFFDDE6F5);
        }
    }

    /** Which arrow button (0..3) is at x,y when the pad's top is at padY; -1 for none. */
    private static int padAt(int x, int y, int padY) {
        if (y < padY || y >= padY + PAD_H) return -1;
        for (int i = 0; i < 4; i++) {
            int bx = PAD_X + i * PAD_STEP;
            if (x >= bx && x < bx + PAD_W) return i;
        }
        return -1;
    }

    private static int dirOfDrag(int dx, int dy) {
        if (Math.abs(dx) < 10 && Math.abs(dy) < 10) return -1;
        if (Math.abs(dx) > Math.abs(dy)) return dx < 0 ? 0 : 3;
        return dy < 0 ? 1 : 2;
    }

    private static void tri(GuiGraphics g, int cx, int cy, int dir, int color) {
        for (int i = 0; i < 5; i++) {
            switch (dir) {
                case 0 -> g.fill(cx - 3 + i, cy - i, cx - 2 + i, cy + i + 1, color);
                case 3 -> g.fill(cx + 3 - i, cy - i, cx + 4 - i, cy + i + 1, color);
                case 1 -> g.fill(cx - i, cy - 3 + i, cx + i + 1, cy - 2 + i, color);
                default -> g.fill(cx - i, cy + 3 - i, cx + i + 1, cy + 4 - i, color);
            }
        }
    }

    private static void banner(GuiGraphics g, Font font, int ox, int oy, int y, String key, String sub) {
        g.fill(ox + 10, oy + y, ox + W - 10, oy + y + 34, 0xDD10141C);
        g.drawCenteredString(font, Component.translatable(key), ox + W / 2, oy + y + 6, 0xFFE066);
        g.drawCenteredString(font, Component.translatable(sub), ox + W / 2, oy + y + 20, 0xAAB8C8);
    }

    // ---- snake ----

    private static final class Snake extends Game {
        static final int N = 15, C = 9, GX = 12, GY = 4, PADY = 146;
        final List<int[]> body = new ArrayList<>();
        int dx, dy, nx, ny, timer, speed, score;
        int[] food = new int[2];
        boolean dead;

        @Override
        public void restart() {
            body.clear();
            body.add(new int[]{7, 7});
            body.add(new int[]{6, 7});
            body.add(new int[]{5, 7});
            dx = 1; dy = 0; nx = 1; ny = 0;
            score = 0; speed = 6; timer = 0; dead = false;
            placeFood();
        }

        private void placeFood() {
            for (int tries = 0; tries < 400; tries++) {
                int x = rnd.nextInt(N), y = rnd.nextInt(N);
                boolean free = true;
                for (int[] b : body) if (b[0] == x && b[1] == y) { free = false; break; }
                if (free) { food[0] = x; food[1] = y; return; }
            }
        }

        private void turn(int dir) {
            int ddx = dir == 0 ? -1 : dir == 3 ? 1 : 0;
            int ddy = dir == 1 ? -1 : dir == 2 ? 1 : 0;
            if (ddx == -dx && ddy == -dy) return;
            nx = ddx;
            ny = ddy;
        }

        @Override
        public void tick() {
            if (dead || ++timer < speed) return;
            timer = 0;
            dx = nx;
            dy = ny;
            int[] head = body.get(0);
            int hx = head[0] + dx, hy = head[1] + dy;
            if (hx < 0 || hy < 0 || hx >= N || hy >= N) { dead = true; return; }
            for (int i = 0; i < body.size() - 1; i++) {
                if (body.get(i)[0] == hx && body.get(i)[1] == hy) { dead = true; return; }
            }
            body.add(0, new int[]{hx, hy});
            if (hx == food[0] && hy == food[1]) {
                score += 10;
                speed = Math.max(2, 6 - score / 80);
                placeFood();
            } else {
                body.remove(body.size() - 1);
            }
        }

        @Override
        public boolean key(int code) {
            if (code == K_R && dead) { restart(); return true; }
            int d = dirOfKey(code);
            if (d < 0) return false;
            turn(d);
            return true;
        }

        @Override
        public void drag(int ddx, int ddy) {
            int d = dirOfDrag(ddx, ddy);
            if (d >= 0) turn(d);
        }

        @Override
        public void click(int x, int y, int button) {
            if (dead) { restart(); return; }
            int d = padAt(x, y, PADY);
            if (d >= 0) turn(d);
        }

        @Override
        public void render(GuiGraphics g, Font font, int ox, int oy, int mx, int my) {
            g.fill(ox + GX - 2, oy + GY - 2, ox + GX + N * C + 2, oy + GY + N * C + 2, 0xFF2D3646);
            g.fill(ox + GX, oy + GY, ox + GX + N * C, oy + GY + N * C, 0xFF151A22);
            g.fill(ox + GX + food[0] * C + 1, oy + GY + food[1] * C + 1, ox + GX + food[0] * C + C - 1, oy + GY + food[1] * C + C - 1, 0xFFE53935);
            for (int i = body.size() - 1; i >= 0; i--) {
                int[] b = body.get(i);
                int col = i == 0 ? 0xFF9CE86B : (i % 2 == 0 ? 0xFF4CAF50 : 0xFF43A047);
                g.fill(ox + GX + b[0] * C, oy + GY + b[1] * C, ox + GX + b[0] * C + C - 1, oy + GY + b[1] * C + C - 1, col);
            }
            pad(g, ox, oy + PADY, mx, my);
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.game.keys"), ox + W / 2, oy + PADY + 24, 0x7F8CA0);
            if (dead) banner(g, font, ox, oy, 50, "gui.maniaccity.game.over", "gui.maniaccity.game.tap");
        }

        @Override public int score() { return score; }
        @Override public boolean over() { return dead; }
    }

    // ---- 2048 ----

    private static final class G2048 extends Game {
        static final int PADY = 166;
        final int[][] b = new int[4][4];
        int score;
        boolean dead;

        @Override
        public void restart() {
            for (int[] row : b) java.util.Arrays.fill(row, 0);
            score = 0;
            dead = false;
            spawn();
            spawn();
        }

        private void spawn() {
            List<int[]> free = new ArrayList<>();
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) if (b[r][c] == 0) free.add(new int[]{r, c});
            if (free.isEmpty()) return;
            int[] f = free.get(rnd.nextInt(free.size()));
            b[f[0]][f[1]] = rnd.nextInt(10) == 0 ? 4 : 2;
        }

        private int get(int dir, int i, int j) {
            return switch (dir) {
                case 0 -> b[i][j];
                case 3 -> b[i][3 - j];
                case 1 -> b[j][i];
                default -> b[3 - j][i];
            };
        }

        private void put(int dir, int i, int j, int v) {
            switch (dir) {
                case 0 -> b[i][j] = v;
                case 3 -> b[i][3 - j] = v;
                case 1 -> b[j][i] = v;
                default -> b[3 - j][i] = v;
            }
        }

        private void move(int dir) {
            if (dead) return;
            boolean moved = false;
            for (int i = 0; i < 4; i++) {
                int[] line = new int[4];
                List<Integer> vals = new ArrayList<>();
                for (int j = 0; j < 4; j++) {
                    line[j] = get(dir, i, j);
                    if (line[j] != 0) vals.add(line[j]);
                }
                List<Integer> merged = new ArrayList<>();
                for (int j = 0; j < vals.size(); j++) {
                    if (j + 1 < vals.size() && vals.get(j).intValue() == vals.get(j + 1).intValue()) {
                        int s = vals.get(j) * 2;
                        merged.add(s);
                        score += s;
                        j++;
                    } else {
                        merged.add(vals.get(j));
                    }
                }
                for (int j = 0; j < 4; j++) {
                    int nv = j < merged.size() ? merged.get(j) : 0;
                    if (nv != line[j]) moved = true;
                    put(dir, i, j, nv);
                }
            }
            if (!moved) return;
            spawn();
            dead = !hasMove();
        }

        private boolean hasMove() {
            for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) {
                if (b[r][c] == 0) return true;
                if (c < 3 && b[r][c] == b[r][c + 1]) return true;
                if (r < 3 && b[r][c] == b[r + 1][c]) return true;
            }
            return false;
        }

        @Override
        public boolean key(int code) {
            if (code == K_R && dead) { restart(); return true; }
            int d = dirOfKey(code);
            if (d < 0) return false;
            move(d);
            return true;
        }

        @Override
        public void drag(int dx, int dy) {
            int d = dirOfDrag(dx, dy);
            if (d >= 0) move(d);
        }

        @Override
        public void click(int x, int y, int button) {
            if (dead) { restart(); return; }
            int d = padAt(x, y, PADY);
            if (d >= 0) move(d);
        }

        private static int color(int v) {
            return switch (v) {
                case 0 -> 0xFF3A4150;
                case 2 -> 0xFFEEE4DA;
                case 4 -> 0xFFEDE0C8;
                case 8 -> 0xFFF2B179;
                case 16 -> 0xFFF59563;
                case 32 -> 0xFFF67C5F;
                case 64 -> 0xFFF65E3B;
                case 128 -> 0xFFEDCF72;
                case 256 -> 0xFFEDCC61;
                case 512 -> 0xFFEDC850;
                case 1024 -> 0xFFEDC53F;
                case 2048 -> 0xFFEDC22E;
                default -> 0xFF3C3A32;
            };
        }

        @Override
        public void render(GuiGraphics g, Font font, int ox, int oy, int mx, int my) {
            g.fill(ox + 2, oy + 4, ox + 158, oy + 160, 0xFF2B303B);
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    int x = ox + 6 + c * 38, y = oy + 8 + r * 38, v = b[r][c];
                    g.fill(x, y, x + 34, y + 34, color(v));
                    if (v != 0) {
                        String s = String.valueOf(v);
                        int col = v <= 4 ? 0xFF776E65 : 0xFFFFFFFF;
                        if (v >= 1024) {
                            g.pose().pushPose();
                            g.pose().translate(x + 17, y + 13, 0);
                            g.pose().scale(0.75F, 0.75F, 1.0F);
                            g.drawString(font, s, -font.width(s) / 2, 0, col, false);
                            g.pose().popPose();
                        } else {
                            g.drawString(font, s, x + 17 - font.width(s) / 2, y + 13, col, false);
                        }
                    }
                }
            }
            pad(g, ox, oy + PADY, mx, my);
            if (dead) banner(g, font, ox, oy, 62, "gui.maniaccity.game.over", "gui.maniaccity.game.tap");
        }

        @Override public int score() { return score; }
        @Override public boolean over() { return dead; }
    }

    // ---- minesweeper ----

    private static final class Mines extends Game {
        static final int N = 9, C = 16, GX = 8, GY = 4, MINES = 10, MODEY = 152;
        boolean[][] mine = new boolean[N][N], open = new boolean[N][N], flag = new boolean[N][N];
        int[][] near = new int[N][N];
        boolean placed, dead, won, flagMode;
        int revealed;

        @Override
        public void restart() {
            mine = new boolean[N][N];
            open = new boolean[N][N];
            flag = new boolean[N][N];
            near = new int[N][N];
            placed = false; dead = false; won = false; revealed = 0;
        }

        private void placeMines(int sx, int sy) {
            int left = MINES;
            while (left > 0) {
                int x = rnd.nextInt(N), y = rnd.nextInt(N);
                if (mine[x][y] || (Math.abs(x - sx) <= 1 && Math.abs(y - sy) <= 1)) continue;
                mine[x][y] = true;
                left--;
            }
            for (int x = 0; x < N; x++) for (int y = 0; y < N; y++) {
                int n = 0;
                for (int ax = -1; ax <= 1; ax++) for (int ay = -1; ay <= 1; ay++) {
                    int qx = x + ax, qy = y + ay;
                    if (qx >= 0 && qy >= 0 && qx < N && qy < N && mine[qx][qy]) n++;
                }
                near[x][y] = n;
            }
            placed = true;
        }

        private void reveal(int sx, int sy) {
            if (flag[sx][sy] || open[sx][sy]) return;
            if (!placed) placeMines(sx, sy);
            if (mine[sx][sy]) { dead = true; open[sx][sy] = true; return; }
            List<int[]> stack = new ArrayList<>();
            stack.add(new int[]{sx, sy});
            while (!stack.isEmpty()) {
                int[] p = stack.remove(stack.size() - 1);
                int x = p[0], y = p[1];
                if (x < 0 || y < 0 || x >= N || y >= N || open[x][y] || flag[x][y] || mine[x][y]) continue;
                open[x][y] = true;
                revealed++;
                if (near[x][y] == 0) {
                    for (int ax = -1; ax <= 1; ax++) for (int ay = -1; ay <= 1; ay++) stack.add(new int[]{x + ax, y + ay});
                }
            }
            if (revealed >= N * N - MINES) won = true;
        }

        @Override
        public void click(int x, int y, int button) {
            if (y >= MODEY && y < MODEY + 18) {
                if (x >= 8 && x < 78) flagMode = false;
                else if (x >= 82 && x < 152) flagMode = true;
                return;
            }
            if (dead || won) { restart(); return; }
            int gx = (x - GX) / C, gy = (y - GY) / C;
            if (x < GX || y < GY || gx < 0 || gy < 0 || gx >= N || gy >= N) return;
            if (button == 1 || flagMode) {
                if (!open[gx][gy]) flag[gx][gy] = !flag[gx][gy];
            } else {
                reveal(gx, gy);
            }
        }

        private static int numColor(int n) {
            return switch (n) {
                case 1 -> 0xFF4FC3F7;
                case 2 -> 0xFF66BB6A;
                case 3 -> 0xFFEF5350;
                case 4 -> 0xFFB388FF;
                case 5 -> 0xFFFF8A65;
                default -> 0xFFFFD54F;
            };
        }

        @Override
        public void render(GuiGraphics g, Font font, int ox, int oy, int mx, int my) {
            int flags = 0;
            for (int x = 0; x < N; x++) {
                for (int y = 0; y < N; y++) {
                    int cx = ox + GX + x * C, cy = oy + GY + y * C;
                    boolean shown = open[x][y] || ((dead || won) && mine[x][y]);
                    if (flag[x][y]) flags++;
                    if (!shown) {
                        g.fill(cx, cy, cx + C - 1, cy + C - 1, 0xFF566176);
                        g.fill(cx, cy, cx + C - 1, cy + 1, 0xFF7A879E);
                        if (flag[x][y]) {
                            g.fill(cx + 7, cy + 3, cx + 8, cy + 12, 0xFFDDDDDD);
                            g.fill(cx + 4, cy + 3, cx + 7, cy + 7, 0xFFE53935);
                        }
                    } else if (mine[x][y]) {
                        g.fill(cx, cy, cx + C - 1, cy + C - 1, dead ? 0xFF8E2B2B : 0xFF2B6B3A);
                        g.fill(cx + 4, cy + 4, cx + 11, cy + 11, 0xFF10141C);
                    } else {
                        g.fill(cx, cy, cx + C - 1, cy + C - 1, 0xFF1E242E);
                        if (near[x][y] > 0) {
                            String s = String.valueOf(near[x][y]);
                            g.drawString(font, s, cx + 8 - font.width(s) / 2, cy + 4, numColor(near[x][y]), false);
                        }
                    }
                }
            }
            for (int i = 0; i < 2; i++) {
                int bx = ox + 8 + i * 74;
                boolean sel = (i == 1) == flagMode;
                g.fill(bx, oy + MODEY, bx + 70, oy + MODEY + 18, sel ? 0xFF3E6FD0 : 0xFF33405A);
                g.drawCenteredString(font, Component.translatable(i == 0 ? "gui.maniaccity.game.dig" : "gui.maniaccity.game.flag"),
                    bx + 35, oy + MODEY + 5, 0xFFFFFF);
            }
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.game.mines_left", Math.max(0, MINES - flags)),
                ox + W / 2, oy + MODEY + 24, 0x9FB0C8);
            if (dead) banner(g, font, ox, oy, 56, "gui.maniaccity.game.boom", "gui.maniaccity.game.tap");
            else if (won) banner(g, font, ox, oy, 56, "gui.maniaccity.game.win", "gui.maniaccity.game.tap");
        }

        @Override public int score() { return revealed + (won ? 50 : 0); }
        @Override public boolean over() { return dead || won; }
    }

    // ---- memory ----

    private static final class Memory extends Game {
        static final String[] SYMS = {"social", "maps", "eats", "taxi", "bazaar", "home", "jobs", "weather"};
        final int[] cards = new int[16];
        final boolean[] up = new boolean[16], done = new boolean[16];
        int first, second, hideAt, tickN, moves;

        @Override
        public void restart() {
            List<Integer> deck = new ArrayList<>();
            for (int i = 0; i < 8; i++) { deck.add(i); deck.add(i); }
            java.util.Collections.shuffle(deck, rnd);
            for (int i = 0; i < 16; i++) { cards[i] = deck.get(i); up[i] = false; done[i] = false; }
            first = -1; second = -1; moves = 0; tickN = 0; hideAt = 0;
        }

        @Override
        public void tick() {
            tickN++;
            if (second >= 0 && tickN >= hideAt) {
                up[first] = false;
                up[second] = false;
                first = -1;
                second = -1;
            }
        }

        @Override
        public void click(int x, int y, int button) {
            if (over()) { restart(); return; }
            if (second >= 0) return;
            int c = (x - 6) / 38, r = (y - 8) / 38;
            if (x < 6 || y < 8 || c < 0 || r < 0 || c > 3 || r > 3) return;
            if ((x - 6) % 38 >= 34 || (y - 8) % 38 >= 34) return;
            int i = r * 4 + c;
            if (up[i] || done[i]) return;
            up[i] = true;
            if (first < 0) {
                first = i;
            } else {
                second = i;
                moves++;
                if (cards[first] == cards[second]) {
                    done[first] = true;
                    done[second] = true;
                    first = -1;
                    second = -1;
                } else {
                    hideAt = tickN + 16;
                }
            }
        }

        @Override
        public void render(GuiGraphics g, Font font, int ox, int oy, int mx, int my) {
            g.fill(ox + 2, oy + 4, ox + 158, oy + 160, 0xFF2B303B);
            for (int i = 0; i < 16; i++) {
                int x = ox + 6 + (i % 4) * 38, y = oy + 8 + (i / 4) * 38;
                if (up[i] || done[i]) {
                    String sym = SYMS[cards[i]];
                    PhoneIcons.tile(g, x, y, 34, done[i] ? PhoneIcons.darken(PhoneIcons.color(sym), 50) : PhoneIcons.color(sym));
                    PhoneIcons.glyph(g, sym, x + 4, y + 4, 26, done[i] ? 0x99FFFFFF : 0xFFFFFFFF);
                } else {
                    g.fill(x, y, x + 34, y + 34, 0xFF3F4C6B);
                    g.fill(x, y, x + 34, y + 2, 0xFF5B6B92);
                    g.drawCenteredString(font, "?", x + 17, y + 13, 0xFF8FA0C8);
                }
            }
            g.drawCenteredString(font, Component.translatable("gui.maniaccity.game.moves", moves), ox + W / 2, oy + 168, 0x9FB0C8);
            if (over()) banner(g, font, ox, oy, 62, "gui.maniaccity.game.win", "gui.maniaccity.game.tap");
        }

        @Override
        public int score() {
            return over() ? Math.max(10, 200 - moves * 6) : 0;
        }

        @Override
        public boolean over() {
            for (boolean d : done) if (!d) return false;
            return true;
        }
    }
}
