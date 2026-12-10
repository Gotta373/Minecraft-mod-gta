package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;

/** Premium class: luxury off-roader, limousine, grand tourer, full-size sedan, roadster. */
final class CarsPremium {
    private CarsPremium() {}

    static void register() {
        Cars.add(bastion());
        Cars.add(parad());
        Cars.add(gorizont());
        Cars.add(regent());
        Cars.add(briz());
    }

    private static float[][] seats4(float x, float zf, float zr, float hipF, float hipR) {
        return new float[][]{{x, zf, hipF}, {-x, zf, hipF}, {x, zr, hipR}, {-x, zr, hipR}};
    }

    /** A squared wheel-arch flare: three dark bars around the wheel at z. */
    private static void flare(MeshBuilder b, float zc, float yTop, float yBottom, float x0, float x1, float half) {
        b.boxS(x0, x1, yTop - 0.07F, yTop, zc - half - 0.08F, zc + half + 0.08F, Mat.DKGRAY);
        b.boxS(x0, x1, yBottom, yTop, zc - half - 0.08F, zc - half, Mat.DKGRAY);
        b.boxS(x0, x1, yBottom, yTop, zc + half, zc + half + 0.08F, Mat.DKGRAY);
    }

    // ------------------------------------------------------------------ Bastion: boxy luxury off-roader

    private static CarDef bastion() {
        return CarDef.of("bastion", CarClass.PREMIUM).bb("mercedes_g63").names("Бастион", "Bastion").price(14000)
            .colors(0x15171B, 0xE4E4E0, 0x3B4A30, 0x4A4F57, 0xB09B72, 0x5A1A1A).accent(0x2A2D32).seatColor(0x2A1E16)
            .seats4(0.42F, 0.20F, -0.95F, 0.52F, 0.52F).hit(1.90F).perf(1.12F, 1.3F, 2.0F, 100F).wheel(0.44F)
            .cockpit(0x1E2024, 0xC9A227, 0x3A3D42, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.38F, 0.98F, 0.98F, 0.36F, 1.04F}, {2.32F, 1.02F, 1.02F, 0.30F, 1.06F},
                    {1.25F, 1.02F, 1.02F, 0.30F, 1.14F}, {-2.42F, 1.02F, 1.02F, 0.30F, 1.14F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.18F, 1.02F, 1.02F, 1.14F, 1.14F}, {0.80F, 1.02F, 0.99F, 1.14F, 1.80F},
                    {-2.28F, 1.02F, 0.99F, 1.14F, 1.80F}, {-2.42F, 1.02F, 1.02F, 1.14F, 1.50F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.07F, 0.07F).sill(0.14F)
                        .pillar(-0.55F, 0.14F).pillar(-1.72F, 0.22F));
                b.wheels(tub, 1.55F, -1.50F, 0.44F, 0.44F, 0.32F, 0.32F, 6, 0.64F);
                flare(b, 1.55F, 0.97F, 0.30F, 1.01F, 1.12F, 0.50F);
                flare(b, -1.50F, 0.97F, 0.30F, 1.01F, 1.12F, 0.50F);
                b.boxS(1.00F, 1.16F, 0.34F, 0.42F, -0.90F, 0.95F, Mat.DKGRAY);          // side steps
                b.boxS(0.86F, 0.93F, 1.80F, 1.85F, -2.10F, 0.60F, Mat.BLACK);          // roof rails
                b.boxF(-0.65F, 0.65F, 1.80F, 1.90F, 0.60F, 0.74F, Mat.BLACK, Mat.BLACK, Mat.BLACK, Mat.BLACK, Mat.HEAD, Mat.BLACK); // roof lamps
                // front: LED strips, grille, steel bumper
                b.boxS(0.40F, 0.94F, 0.80F, 0.98F, 2.37F, 2.405F, Mat.BLACK);
                b.boxS(0.46F, 0.90F, 0.88F, 0.93F, 2.40F, 2.425F, Mat.HEAD);
                b.boxS(0.46F, 0.90F, 0.82F, 0.855F, 2.40F, 2.42F, Mat.HEAD);
                b.box(-0.34F, 0.34F, 0.62F, 0.96F, 2.37F, 2.405F, Mat.BLACK);
                for (int i = 0; i < 4; i++) b.box(-0.34F, 0.34F, 0.68F + i * 0.075F, 0.71F + i * 0.075F, 2.40F, 2.42F, Mat.CHROME);
                b.box(-1.00F, 1.00F, 0.32F, 0.52F, 2.30F, 2.44F, Mat.DKGRAY);
                b.box(-0.55F, 0.55F, 0.33F, 0.38F, 2.43F, 2.47F, Mat.SILVER);
                b.box(-0.26F, 0.26F, 0.42F, 0.50F, 2.44F, 2.46F, Mat.PLATE);
                b.boxS(0.62F, 0.80F, 0.40F, 0.48F, 2.44F, 2.46F, Mat.HEAD);
                b.topDecal(tub, Mat.DKGRAY, 1.62F, 1.98F, 0.24F, 0.58F);
                b.topDecal(tub, Mat.DKGRAY, 1.62F, 1.98F, -0.58F, -0.24F);
                // rear: plain flat tailgate, vertical lights, bumper, twin pipes
                b.boxS(0.80F, 0.98F, 0.52F, 1.28F, -2.455F, -2.42F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.64F, 0.74F, -2.45F, -2.42F, Mat.PLATE);
                b.box(-1.00F, 1.00F, 0.32F, 0.52F, -2.50F, -2.40F, Mat.DKGRAY);
                b.cylZ(0.62F, 0.27F, -2.58F, -2.44F, 0.055F, 6, Mat.CHROME, Mat.BLACK);
                b.cylZ(-0.62F, 0.27F, -2.58F, -2.44F, 0.055F, 6, Mat.CHROME, Mat.BLACK);
                b.boxS(1.02F, 1.20F, 1.12F, 1.28F, 0.80F, 1.02F, Mat.BLACK);            // mirrors
                for (float z : new float[]{0.62F, -0.55F, -1.72F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.34F, 1.12F);
                b.sideDecal(tub, Mat.CHROME, 0.10F, 0.32F, 0.98F, 1.02F);
                b.sideDecal(tub, Mat.CHROME, -0.95F, -0.73F, 0.98F, 1.02F);
                b.interior(seats4(0.42F, 0.20F, -0.95F, 0.52F, 0.52F), 1.16F, -2.38F, 1.02F, 0.31F, 1.14F);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Parade: stretched limousine

    private static CarDef parad() {
        return CarDef.of("parad", CarClass.PREMIUM).bb("rolls_phantom").names("Парадный", "Parade").price(16000)
            .colors(0x101114, 0xEDEDEB, 0x2A2D32, 0x14264A, 0x6B1A28).accent(0x16181C).seatColor(0xC8B48A)
            .seats4(0.42F, 0.90F, -1.60F, 0.40F, 0.40F).hit(1.66F).perf(1.15F, 1.2F, 2.2F, 95F)
            .cockpit(0x2A1E16, 0xC9A227, 0xC8B48A, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {3.25F, 0.80F, 0.80F, 0.20F, 0.70F}, {3.10F, 0.95F, 0.95F, 0.17F, 0.78F}, {1.95F, 1.00F, 1.00F, 0.16F, 0.98F},
                    {-2.90F, 1.00F, 1.00F, 0.16F, 1.00F}, {-3.10F, 0.96F, 0.96F, 0.17F, 0.98F}, {-3.25F, 0.88F, 0.88F, 0.20F, 0.88F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.92F, 1.00F, 1.00F, 0.98F, 0.98F}, {1.15F, 1.00F, 0.92F, 0.98F, 1.64F},
                    {-2.35F, 1.00F, 0.92F, 0.98F, 1.64F}, {-2.88F, 1.00F, 1.00F, 0.98F, 0.98F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(0.45F, 0.14F).pillar(-0.25F, 0.20F));
                b.wheels(tub, 2.35F, -2.30F, 0.36F, 0.36F, 0.28F, 0.28F, 5, 0.62F);
                // divider between driver and passengers
                b.box(-0.96F, 0.96F, 0.19F, 0.98F, -0.30F, -0.20F, Mat.DASH);
                b.quad(Mat.GLASS, MeshBuilder.p(0.96F, 0.98F, -0.25F), MeshBuilder.p(-0.96F, 0.98F, -0.25F),
                    MeshBuilder.p(-0.96F, 1.42F, -0.25F), MeshBuilder.p(0.96F, 1.42F, -0.25F), 0, 0, 1);
                // front: slim horizontal grille with chrome slats, tall LED stacks, ornament
                b.box(-0.40F, 0.40F, 0.34F, 0.66F, 3.23F, 3.28F, Mat.CHROME);
                b.box(-0.35F, 0.35F, 0.38F, 0.62F, 3.24F, 3.285F, Mat.BLACK);
                for (int i = -4; i <= 4; i++) b.box(i * 0.075F - 0.012F, i * 0.075F + 0.012F, 0.38F, 0.62F, 3.28F, 3.30F, Mat.CHROME);
                b.boxS(0.52F, 0.80F, 0.58F, 0.72F, 3.23F, 3.275F, Mat.HEAD);
                b.boxS(0.52F, 0.80F, 0.40F, 0.50F, 3.23F, 3.27F, Mat.AMBER);
                b.box(-0.84F, 0.84F, 0.19F, 0.32F, 3.20F, 3.32F, Mat.CHROME);
                b.box(-0.26F, 0.26F, 0.22F, 0.30F, 3.31F, 3.34F, Mat.PLATE);
                b.box(-0.03F, 0.03F, 0.78F, 0.92F, 3.00F, 3.06F, Mat.CHROME);
                // rear
                b.boxS(0.50F, 0.90F, 0.62F, 0.76F, -3.27F, -3.22F, Mat.TAIL);
                b.box(-0.44F, 0.44F, 0.66F, 0.70F, -3.27F, -3.23F, Mat.CHROME);
                b.box(-0.26F, 0.26F, 0.34F, 0.42F, -3.27F, -3.24F, Mat.PLATE);
                b.box(-0.88F, 0.88F, 0.19F, 0.32F, -3.32F, -3.20F, Mat.CHROME);
                b.boxS(1.00F, 1.14F, 0.98F, 1.08F, 1.38F, 1.56F, Mat.PAINT);
                // door seams: front door, middle, partition, rear door and the stretch seam
                for (float z : new float[]{1.55F, 0.45F, -0.30F, -0.95F, -1.95F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, 3.00F, -3.00F, 0.26F, 0.30F);
                for (float z : new float[]{0.84F, 0.18F, -1.70F, -1.30F}) b.sideDecal(tub, Mat.CHROME, z - 0.10F, z + 0.10F, 0.84F, 0.88F);
                b.interior(seats4(0.42F, 0.90F, -1.60F, 0.40F, 0.40F), 1.90F, -2.85F, 1.00F, 0.19F, 0.98F);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Horizon: grand tourer coupe

    private static CarDef gorizont() {
        return CarDef.of("gorizont", CarClass.PREMIUM).bb("toyota_camry").names("Горизонт", "Horizon").price(11000)
            .colors(0x1F3D2E, 0x14264A, 0xA9B0B8, 0x5A1A28, 0xE6DCC3, 0x3A3D42).accent(0x16181C).seatColor(0x8A5A32)
            .seats4(0.42F, 0.00F, -0.85F, 0.32F, 0.34F).hit(1.56F).perf(1.32F, 1.5F, 1.9F, 75F).wheel(0.37F)
            .cockpit(0x1C1A18, 0xC9A227, 0x8A5A32, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.55F, 0.80F, 0.80F, 0.14F, 0.52F}, {2.40F, 0.93F, 0.93F, 0.11F, 0.60F}, {1.30F, 1.00F, 1.00F, 0.10F, 0.92F},
                    {-2.20F, 0.99F, 0.99F, 0.10F, 0.92F}, {-2.50F, 0.94F, 0.94F, 0.12F, 0.84F}, {-2.62F, 0.86F, 0.86F, 0.14F, 0.78F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.30F, 0.98F, 0.98F, 0.92F, 0.92F}, {0.30F, 0.98F, 0.88F, 0.92F, 1.54F},
                    {-1.15F, 0.98F, 0.88F, 0.92F, 1.54F}, {-2.20F, 0.98F, 0.98F, 0.92F, 0.92F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.06F, 0.07F).sill(0.10F).pillar(-0.62F, 0.14F));
                b.wheels(tub, 1.65F, -1.55F, 0.37F, 0.38F, 0.28F, 0.31F, 7, 0.64F);
                // long mouth with chrome frame, slim wedge headlights
                b.box(-0.50F, 0.50F, 0.18F, 0.38F, 2.53F, 2.585F, Mat.CHROME);
                b.box(-0.45F, 0.45F, 0.21F, 0.35F, 2.54F, 2.59F, Mat.BLACK);
                b.boxS(0.50F, 0.84F, 0.38F, 0.47F, 2.50F, 2.56F, Mat.HEAD);
                b.box(-0.30F, 0.30F, 0.10F, 0.18F, 2.50F, 2.58F, Mat.BLACK);
                b.box(-0.22F, 0.22F, 0.40F, 0.47F, 2.53F, 2.57F, Mat.PLATE);
                b.topDecal(tub, Mat.DKGRAY, 1.55F, 2.15F, -0.18F, 0.18F);               // bonnet vent
                // rear: tail strip, twin chrome pipes, small lip
                b.box(-0.84F, 0.84F, 0.60F, 0.70F, -2.64F, -2.60F, Mat.TAIL);
                b.box(-0.30F, 0.30F, 0.40F, 0.48F, -2.66F, -2.62F, Mat.PLATE);
                b.cylZ(0.52F, 0.24F, -2.74F, -2.60F, 0.06F, 8, Mat.CHROME, Mat.BLACK);
                b.cylZ(-0.52F, 0.24F, -2.74F, -2.60F, 0.06F, 8, Mat.CHROME, Mat.BLACK);
                b.box(-0.70F, 0.70F, 0.86F, 0.90F, -2.58F, -2.44F, Mat.PAINT);
                b.box(-0.84F, 0.84F, 0.12F, 0.22F, -2.66F, -2.52F, Mat.BLACK);
                b.boxS(0.99F, 1.10F, 0.92F, 1.00F, 0.80F, 0.98F, Mat.PAINT);
                b.sideDecal(tub, Mat.BLACK, 0.95F - 0.008F, 0.95F + 0.008F, 0.22F, 0.90F);
                b.sideDecal(tub, Mat.BLACK, -0.62F - 0.008F, -0.62F + 0.008F, 0.22F, 0.90F);
                b.sideDecal(tub, Mat.CHROME, 0.30F, 0.50F, 0.80F, 0.84F);
                b.sideDecal(tub, Mat.CHROME, 1.00F, 1.50F, 0.20F, 0.22F);
                b.sideDecal(tub, Mat.CHROME, -2.00F, -1.00F, 0.20F, 0.22F);
                b.interior(seats4(0.42F, 0.00F, -0.85F, 0.32F, 0.34F), 1.26F, -2.15F, 0.98F, 0.12F, 0.92F);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Regent: full-size luxury sedan

    private static CarDef regent() {
        return CarDef.of("regent", CarClass.PREMIUM).bb("rolls_phantom").names("Регент", "Regent").price(9500)
            .colors(0x15171B, 0xE8E8E6, 0x14264A, 0x6B1A28, 0xA9B0B8, 0x1E3B2C).accent(0x16181C).seatColor(0xC8B48A)
            .seats4(0.42F, 0.15F, -0.95F, 0.40F, 0.40F).hit(1.66F).perf(1.22F, 1.3F, 1.6F, 85F).wheel(0.36F)
            .cockpit(0x3A2A1E, 0xC9A227, 0xC8B48A, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.65F, 0.80F, 0.80F, 0.20F, 0.70F}, {2.50F, 0.96F, 0.96F, 0.17F, 0.78F}, {1.30F, 1.00F, 1.00F, 0.16F, 0.98F},
                    {-1.90F, 1.00F, 1.00F, 0.16F, 0.98F}, {-2.50F, 0.97F, 0.97F, 0.17F, 1.00F}, {-2.65F, 0.88F, 0.88F, 0.20F, 0.90F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.30F, 1.00F, 1.00F, 0.98F, 0.98F}, {0.40F, 1.00F, 0.92F, 0.98F, 1.64F},
                    {-1.40F, 1.00F, 0.92F, 0.98F, 1.64F}, {-1.95F, 1.00F, 1.00F, 0.98F, 0.98F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(-0.50F, 0.14F));
                b.wheels(tub, 1.70F, -1.55F, 0.36F, 0.36F, 0.28F, 0.28F, 5, 0.62F);
                // big upright chrome grille, wide lamps, chrome bumpers
                b.box(-0.46F, 0.46F, 0.38F, 0.68F, 2.63F, 2.685F, Mat.CHROME);
                b.box(-0.41F, 0.41F, 0.42F, 0.64F, 2.64F, 2.69F, Mat.BLACK);
                for (int i = -5; i <= 5; i++) b.box(i * 0.07F - 0.01F, i * 0.07F + 0.01F, 0.42F, 0.64F, 2.685F, 2.705F, Mat.CHROME);
                b.boxS(0.50F, 0.78F, 0.60F, 0.72F, 2.63F, 2.68F, Mat.HEAD);
                b.boxS(0.50F, 0.78F, 0.44F, 0.52F, 2.63F, 2.67F, Mat.AMBER);
                b.box(-0.84F, 0.84F, 0.19F, 0.32F, 2.58F, 2.70F, Mat.CHROME);
                b.box(-0.26F, 0.26F, 0.23F, 0.31F, 2.69F, 2.72F, Mat.PLATE);
                b.box(-0.03F, 0.03F, 0.70F, 0.84F, 2.40F, 2.46F, Mat.CHROME);            // hood ornament
                // rear
                b.boxS(0.50F, 0.84F, 0.62F, 0.74F, -2.685F, -2.63F, Mat.TAIL);
                b.box(-0.50F, 0.50F, 0.66F, 0.70F, -2.685F, -2.645F, Mat.CHROME);
                b.box(-0.26F, 0.26F, 0.40F, 0.48F, -2.69F, -2.66F, Mat.PLATE);
                b.box(-0.88F, 0.88F, 0.19F, 0.32F, -2.72F, -2.60F, Mat.CHROME);
                b.boxS(1.00F, 1.14F, 0.98F, 1.08F, 0.88F, 1.04F, Mat.CHROME);
                for (float z : new float[]{0.78F, -0.50F, -1.80F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, -2.45F, 2.45F, 0.64F, 0.68F);                // chrome beltline
                b.sideDecal(tub, Mat.CHROME, 0.30F, 0.50F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.CHROME, -1.20F, -1.00F, 0.84F, 0.88F);
                b.interior(seats4(0.42F, 0.15F, -0.95F, 0.40F, 0.40F), 1.26F, -1.92F, 1.00F, 0.19F, 0.98F);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Breeze: open roadster

    private static CarDef briz() {
        return CarDef.of("briz", CarClass.PREMIUM).bb("mercedes_e63").names("Бриз", "Breeze").price(12500)
            .colors(0xE6DCC3, 0x9B1B30, 0x7FB4DC, 0xA9B0B8, 0x1E6B4A, 0xF0F0EE).accent(0x16181C).seatColor(0x8A4B2A)
            .seats2(0.42F, -0.10F, 0.34F).hit(1.52F).perf(1.30F, 1.45F, 1.7F, 65F).wheel(0.35F).open()
            .cockpit(0x3A2A1E, 0xC9A227, 0xC8B48A, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder().open();
                Loft tub = b.loft(new float[][]{
                    {2.30F, 0.80F, 0.80F, 0.15F, 0.58F}, {2.15F, 0.94F, 0.94F, 0.12F, 0.66F}, {0.95F, 0.99F, 0.99F, 0.11F, 0.92F},
                    {-0.65F, 0.99F, 0.99F, 0.11F, 0.93F}, {-1.55F, 0.99F, 0.99F, 0.11F, 0.99F}, {-2.25F, 0.95F, 0.95F, 0.13F, 0.86F},
                    {-2.42F, 0.86F, 0.86F, 0.16F, 0.76F}})
                    .topAt(2, Mat.NONE).topAt(3, Mat.ACCENT).topAt(4, Mat.ACCENT).done();
                // rolled windscreen: chrome frame round a glass pane
                b.framedQuad(MeshBuilder.p(0.94F, 0.92F, 0.95F), MeshBuilder.p(-0.94F, 0.92F, 0.95F),
                    MeshBuilder.p(-0.90F, 1.32F, 0.55F), MeshBuilder.p(0.90F, 1.32F, 0.55F), 0.06F, 0.05F, Mat.GLASS, Mat.CHROME, 0, 0.7F, 0.7F);
                b.boxS(0.88F, 0.96F, 0.92F, 1.28F, 0.52F, 0.60F, Mat.CHROME);            // windscreen posts
                // headrest fairings and roll bar behind the seats
                b.boxS(0.26F, 0.58F, 0.93F, 1.22F, -0.82F, -0.52F, Mat.PAINT);
                b.box(-0.62F, 0.62F, 1.18F, 1.23F, -0.72F, -0.64F, Mat.CHROME);
                b.wheels(tub, 1.50F, -1.35F, 0.35F, 0.36F, 0.27F, 0.30F, 6, 0.64F);
                // long bonnet, oval chrome grille, round-edged lamps set in the wings
                b.box(-0.48F, 0.48F, 0.22F, 0.46F, 2.27F, 2.33F, Mat.CHROME);
                b.box(-0.43F, 0.43F, 0.25F, 0.43F, 2.28F, 2.335F, Mat.BLACK);
                for (int i = -3; i <= 3; i++) b.box(i * 0.11F - 0.012F, i * 0.11F + 0.012F, 0.25F, 0.43F, 2.33F, 2.35F, Mat.CHROME);
                b.boxS(0.52F, 0.82F, 0.40F, 0.54F, 2.24F, 2.30F, Mat.HEAD);
                b.box(-0.24F, 0.24F, 0.17F, 0.24F, 2.30F, 2.34F, Mat.PLATE);
                b.box(-0.80F, 0.80F, 0.17F, 0.24F, 2.24F, 2.34F, Mat.CHROME);
                b.topDecal(tub, Mat.CHROME, 1.20F, 2.00F, -0.04F, 0.04F);                // bonnet spine
                // tail
                b.boxS(0.55F, 0.86F, 0.56F, 0.66F, -2.435F, -2.40F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.36F, 0.44F, -2.44F, -2.41F, Mat.PLATE);
                b.box(-0.80F, 0.80F, 0.17F, 0.24F, -2.46F, -2.38F, Mat.CHROME);
                b.cylZ(0.45F, 0.20F, -2.54F, -2.40F, 0.05F, 8, Mat.CHROME, Mat.BLACK);
                b.boxS(0.99F, 1.10F, 0.90F, 0.98F, 0.74F, 0.92F, Mat.CHROME);            // mirrors
                b.sideDecal(tub, Mat.BLACK, 0.40F - 0.008F, 0.40F + 0.008F, 0.24F, 0.92F);
                b.sideDecal(tub, Mat.BLACK, -0.58F - 0.008F, -0.58F + 0.008F, 0.24F, 0.92F);
                b.sideDecal(tub, Mat.CHROME, 0.84F, 0.99F, 0.74F, 0.78F);
                b.sideDecal(tub, Mat.CHROME, 0.00F, 0.20F, 0.82F, 0.86F);
                b.sideDecal(tub, Mat.CHROME, -2.00F, 1.90F, 0.46F, 0.48F);               // side trim
                b.interior(new float[][]{{0.42F, -0.10F, 0.34F}, {-0.42F, -0.10F, 0.34F}}, 0.92F, -0.62F, 0.99F, 0.13F, 0.93F);
                return b.build();
            });
    }
}
