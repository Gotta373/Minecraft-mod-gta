import java.awt.*;
import java.awt.image.BufferedImage;

final class TankerAtlas {
    static final int W = 256, H = 256;

    static BufferedImage paint() {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x24292E));
        g.fillRect(0, 0, W, H);

        paintGrad(g, 0, 0, 48, 48, new Color(0xF06A1D), new Color(0xC6490C), true);
        addNoise(img, 0, 0, 48, 48, 5, 101L);
        g.setColor(new Color(0xFFF3D1)); g.fillRect(0, 38, 48, 3);
        g.setColor(new Color(0x8C2F05)); g.drawRect(0, 0, 47, 47);

        paintGrad(g, 48, 0, 48, 48, new Color(0xFA7B2D), new Color(0xD65513), false);
        addNoise(img, 48, 0, 48, 48, 4, 102L);
        g.setColor(new Color(0xB8440B));
        for (int rx = 56; rx < 90; rx += 8) g.fillRect(rx, 4, 2, 40);

        for (int idx = 0; idx < 2; idx++) {
            int ox = idx * 48, oy = 48;
            paintGrad(g, ox, oy, 48, 48, new Color(0xEC6418), new Color(0xBA4209), true);
            addNoise(img, ox, oy, 48, 48, 5, 110L + idx);
            g.setColor(new Color(0x22272C)); g.fillRect(ox, oy + 30, 48, 10);
            g.setColor(new Color(0xF6F8FA)); g.fillRect(ox, oy + 27, 48, 3);
            g.setColor(new Color(0xFFB300)); g.fillRect(ox, oy + 32, 48, 3);
            g.setColor(new Color(0x782805)); g.drawRect(ox + 1, oy + 1, 45, 45);
        }

        g.setColor(new Color(0x14171A)); g.fillRect(96, 0, 64, 40);
        g.setColor(new Color(0x22272E));
        for (int y = 2; y < 38; y += 3) for (int x = 98 + (y % 2); x < 158; x += 3) g.fillRect(x, y, 2, 2);
        for (int y = 5; y <= 33; y += 7) {
            g.setColor(new Color(0x9DA7B3)); g.fillRect(99, y, 58, 2);
            g.setColor(new Color(0x303740)); g.fillRect(99, y + 2, 58, 3);
        }
        g.setColor(new Color(0xC6CFD8)); g.drawRect(97, 1, 61, 37);

        paintGrad(g, 160, 0, 32, 32, new Color(0x323840), new Color(0x1E2228), true);
        addNoise(img, 160, 0, 32, 32, 6, 120L);
        paintGrad(g, 192, 0, 32, 32, new Color(0x2B2F36), new Color(0x171A1E), true);
        addNoise(img, 192, 0, 32, 32, 7, 121L);
        g.setColor(new Color(0x454C56));
        for (int bx = 196; bx < 222; bx += 6) g.fillRect(bx, 4, 2, 2);
        paintGrad(g, 224, 0, 32, 32, new Color(0xF5F8FC), new Color(0x9AA5B4), true);
        g.setColor(Color.WHITE); g.fillRect(224, 9, 32, 4);

        paintGrad(g, 160, 32, 48, 32, new Color(0xC9D2DC), new Color(0x949FA9), false);
        for (int y = 34; y < 62; y += 4) for (int x = 162 + ((y / 4) % 2) * 2; x < 206; x += 4) {
            g.setColor(new Color(0x444C56)); g.fillRect(x, y, 2, 2);
            g.setColor(new Color(0xEEF3F8)); g.fillRect(x, y - 1, 2, 1);
        }
        paintGrad(g, 208, 32, 24, 48, new Color(0xDCE3EC), new Color(0x8B96A3), false);
        g.setColor(new Color(0x282D34));
        for (int y = 36; y < 76; y += 5) for (int x = 211; x < 229; x += 4) g.fillRect(x, y, 2, 3);
        paintGrad(g, 232, 32, 24, 24, new Color(0x242629), new Color(0x141618), true);
        addNoise(img, 232, 32, 24, 24, 8, 130L);
        g.setColor(new Color(0x1B1D20)); g.fillRect(96, 40, 32, 32);
        g.setColor(new Color(0x2B2F35));
        for (int y = 41; y < 71; y += 5) {
            g.fillRect(98, y, 8, 3); g.fillRect(108, y + 2, 8, 3); g.fillRect(118, y, 8, 3);
        }
        addNoise(img, 96, 40, 32, 32, 6, 140L);
        paintGrad(g, 128, 40, 32, 32, new Color(0xBCC6D0), new Color(0x747E8A), true);
        g.setColor(new Color(0x2A2F36)); g.fillOval(133, 45, 22, 22);
        g.setColor(new Color(0x9BA5B0)); g.fillOval(136, 48, 16, 16);
        g.setColor(new Color(0x1F2329));
        for (int a = 0; a < 8; a++) {
            double rad = a * Math.PI / 4.0;
            g.fillRect(144 + (int) Math.round(5.5 * Math.cos(rad)) - 1, 56 + (int) Math.round(5.5 * Math.sin(rad)) - 1, 2, 2);
        }
        g.setColor(new Color(0x252B33)); g.fillRect(96, 72, 24, 16);
        g.setColor(new Color(0xD9F0FF)); g.fillRect(98, 74, 9, 8); g.fillRect(109, 74, 9, 8);
        g.setColor(Color.WHITE); g.fillRect(100, 76, 5, 4); g.fillRect(111, 76, 5, 4);
        g.setColor(new Color(0xFFE799)); g.fillRect(98, 83, 20, 3);
        g.setColor(new Color(0xD96B00)); g.fillRect(120, 72, 16, 16);
        g.setColor(new Color(0xFFBE2E)); g.fillRect(122, 74, 12, 12);
        g.setColor(new Color(0xFFF0A8)); g.fillRect(125, 77, 6, 6);
        g.setColor(new Color(0x1C2026)); g.fillRect(136, 72, 32, 16);
        g.setColor(new Color(0xFF9E1B)); g.fillRect(138, 74, 8, 12);
        g.setColor(new Color(0xE51C23)); g.fillRect(147, 74, 12, 12);
        g.setColor(new Color(0xFF6B6B)); g.fillRect(149, 76, 8, 8);
        g.setColor(new Color(0xE8F1F8)); g.fillRect(160, 74, 6, 12);
        g.setColor(new Color(145, 190, 218, 225)); g.fillRect(168, 64, 40, 32);
        g.setColor(new Color(220, 242, 255, 240));
        g.fillPolygon(new Polygon(new int[]{172, 182, 198, 188}, new int[]{64, 64, 96, 96}, 4));
        g.setColor(new Color(45, 62, 78, 250)); g.drawRect(168, 64, 39, 31);
        paintGrad(g, 208, 80, 24, 16, new Color(0x2E333B), new Color(0x1B1E24), true);
        paintGrad(g, 232, 56, 24, 24, new Color(0x464E59), new Color(0x2D333B), true);
        g.setColor(new Color(0xD95B16)); g.drawRect(234, 58, 19, 19);
        for (int sy = 62; sy < 76; sy += 4) g.drawLine(235, sy, 252, sy);
        g.setColor(new Color(0x11151A)); g.fillRect(232, 80, 24, 16);
        g.setColor(new Color(0x48E5C2)); g.drawOval(234, 83, 8, 8); g.drawOval(245, 83, 8, 8);
        g.setColor(new Color(0xFFB74D)); g.drawLine(238, 87, 241, 85); g.drawLine(249, 87, 252, 85);
        paintSteel(g, 0, 96, 128, 32); addNoise(img, 0, 96, 128, 32, 4, 201L);
        paintGrad(g, 128, 96, 40, 32, new Color(0x9BA6B2), new Color(0x5E6873), true);
        g.setColor(new Color(0xDCE4EC)); g.fillRect(128, 102, 40, 4);
        paintSide(g, 0, 128, 128, 48); paintSide(g, 128, 128, 128, 48);
        paintBulkhead(g, 0, 176, 64, 48, true); paintBulkhead(g, 64, 176, 64, 48, false);
        g.setColor(new Color(0x16181A)); g.fillRect(128, 176, 40, 28);
        g.setColor(new Color(0xFF7A00)); g.fillRect(130, 178, 36, 24);
        g.setColor(new Color(0x16181A)); g.fillRect(130, 189, 36, 2);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
        centerText(g, "30", 148, 188); centerText(g, "1203", 148, 200);
        paintSteel(g, 168, 176, 32, 32);
        Polygon dia = new Polygon(new int[]{184, 198, 184, 170}, new int[]{178, 192, 206, 192}, 4);
        g.setColor(new Color(0xD91E18)); g.fillPolygon(dia);
        g.setColor(Color.WHITE); g.drawPolygon(dia);
        g.fillPolygon(new Polygon(new int[]{184, 188, 186, 189, 184, 179, 182, 180}, new int[]{182, 187, 189, 194, 197, 194, 189, 187}, 8));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 7)); centerText(g, "3", 184, 204);
        g.setColor(new Color(0xF4F6F8)); g.fillRect(128, 208, 96, 16);
        g.setColor(new Color(0xD62828));
        for (int cx = 120; cx < 228; cx += 16) {
            g.setClip(128, 208, 96, 16);
            g.fillPolygon(new Polygon(new int[]{cx, cx + 8, cx + 16, cx + 8}, new int[]{224, 224, 208, 208}, 4));
            g.setClip(null);
        }
        g.setColor(new Color(0x1F242A)); g.drawRect(128, 208, 95, 15);
        g.setColor(new Color(0x181B20)); g.fillRect(200, 176, 48, 16);
        g.setColor(new Color(0xF5F7FA)); g.fillRect(202, 178, 44, 12);
        g.setColor(new Color(0x1D4FA8)); g.fillRect(238, 178, 8, 12);
        g.setColor(new Color(0x14171A)); g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 9));
        g.drawString("M840TK", 204, 187);
        paintGrad(g, 200, 192, 24, 16, new Color(0xE3B341), new Color(0x9E731B), true);
        paintGrad(g, 224, 192, 24, 16, new Color(0xE02828), new Color(0x991414), true);
        paintGrad(g, 224, 208, 24, 16, new Color(0xFFD60A), new Color(0xC9A200), true);
        paintGrad(g, 0, 224, 64, 32, new Color(0x2F363F), new Color(0x1D2228), true);
        g.setColor(new Color(0x6D7885)); g.drawRect(2, 226, 59, 27);
        g.setColor(new Color(0x121518)); g.fillRect(6, 229, 32, 22);
        g.setColor(new Color(0x323840)); g.drawOval(11, 231, 18, 18); g.drawOval(14, 234, 12, 12);
        g.setColor(new Color(0xE3B341)); g.fillRect(28, 238, 6, 4);
        g.setColor(new Color(0xEEF3F8)); g.fillOval(43, 230, 10, 10);
        g.setColor(new Color(0xD62828)); g.drawLine(48, 235, 51, 232); g.fillOval(45, 243, 7, 7);
        paintSteel(g, 64, 224, 64, 32);
        g.setColor(new Color(0x7B8694)); g.drawRect(65, 225, 61, 29);
        g.dispose();
        return img;
    }
    static void paintGrad(Graphics2D g, int x, int y, int w, int h, Color hi, Color lo, boolean vert) {
        g.setPaint(vert ? new GradientPaint(x, y, hi, x, y + h, lo)
                        : new GradientPaint(x, y, lo, x + w * 0.5f, y + h * 0.5f, hi, true));
        g.fillRect(x, y, w, h);
    }

    static void paintSteel(Graphics2D g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            double t = row / (double) Math.max(1, h - 1);
            double sh = 0.66 + 0.30 * Math.exp(-Math.pow((t - 0.32) / 0.22, 2)) - 0.16 * Math.exp(-Math.pow((t - 0.72) / 0.18, 2));
            g.setColor(new Color(clamp((int) (212 * sh)), clamp((int) (220 * sh)), clamp((int) (230 * sh))));
            g.fillRect(x, y + row, w, 1);
        }
    }

    static void paintSide(Graphics2D g, int x, int y, int w, int h) {
        paintSteel(g, x, y, w, h);
        g.setColor(new Color(0x1F242B)); g.fillRect(x, y + 10, w, 28);
        g.setColor(new Color(0xF06A1D)); g.fillRect(x, y + 12, w, 24);
        g.setColor(new Color(0xFFF3D1)); g.fillRect(x, y + 13, w, 2); g.fillRect(x, y + 33, w, 2);
        g.setColor(Color.WHITE); g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        centerText(g, "ОГНЕОПАСНО", x + w / 2, y + 29);
    }

    static void paintBulkhead(Graphics2D g, int x, int y, int w, int h, boolean rear) {
        paintSteel(g, x, y, w, h);
        g.setColor(new Color(120, 132, 145, 90));
        g.drawOval(x + 4, y + 6, w - 8, h - 12); g.drawOval(x + 10, y + 11, w - 20, h - 22);
        if (rear) { g.setColor(new Color(0xF06A1D)); g.fillRect(x + 4, y + h / 2 - 4, w - 8, 8); }
    }

    static void centerText(Graphics2D g, String s, int cx, int by) {
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, by);
    }

    static void addNoise(BufferedImage img, int x0, int y0, int w, int h, int amp, long seed) {
        long s = seed ^ 0x9E3779B97F4A7C15L;
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) {
            s = s * 6364136223846793005L + 1442695040888963407L;
            int d = (int) ((s >>> 56) % (2 * amp + 1)) - amp, argb = img.getRGB(x, y);
            img.setRGB(x, y, (argb & 0xFF000000) | (clamp(((argb >>> 16) & 255) + d) << 16)
                | (clamp(((argb >>> 8) & 255) + d) << 8) | clamp((argb & 255) + d));
        }
    }

    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
