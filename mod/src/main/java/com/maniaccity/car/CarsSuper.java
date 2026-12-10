package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;
import static com.maniaccity.car.MeshBuilder.SOLID;
import static com.maniaccity.car.MeshBuilder.p;

/**
 * Super class: low two-seaters, 30 000 to 90 000. Seats sit at hip height 0.30, the roof is 1.5 (the player model needs
 * 1.47 of headroom), ground clearance 0.10, fat rear wheels.
 */
final class CarsSuper {
    private CarsSuper() {}

    private static final float HIP = 0.30F, SX = 0.41F;

    private static float[][] seats(float z) {
        return new float[][]{{SX, z, HIP}, {-SX, z, HIP}};
    }

    /** A thin vertical blade (tail fin) at x = xc, outline given as {z, y} points, with a little thickness. */
    private static void fin(MeshBuilder b, float xc, int mat, float[]... zy) {
        float t = 0.025F, cz = 0, cy = 0;
        for (float[] q : zy) {
            cz += q[0] / zy.length;
            cy += q[1] / zy.length;
        }
        for (int s = 1; s >= -1; s -= 2) {
            float[][] pts = new float[zy.length][];
            for (int i = 0; i < zy.length; i++) pts[i] = p(xc + s * t, zy[i][1], zy[i][0]);
            b.poly(mat, s, 0, 0, pts);
        }
        for (int i = 0; i < zy.length; i++) {
            float[] a = zy[i], c = zy[(i + 1) % zy.length];
            b.quad(mat, p(xc - t, a[1], a[0]), p(xc + t, a[1], a[0]), p(xc + t, c[1], c[0]), p(xc - t, c[1], c[0]),
                0, (a[1] + c[1]) / 2 - cy, (a[0] + c[0]) / 2 - cz);
        }
    }

    private static void plate(MeshBuilder b, float z, float y, int dir) {
        b.box(-0.26F, 0.26F, y, y + 0.09F, dir > 0 ? z - 0.02F : z - 0.03F, dir > 0 ? z + 0.03F : z + 0.02F, Mat.PLATE);
    }

    static void register() {
        scorpion();
        dagger();
        peregrine();
        meteor();
    }

    // ---------------------------------------------------------------------------------------------- Scorpion

    private static void scorpion() {
        Cars.add(CarDef.of("skorpion", CarClass.SUPER).bb("bmw_m5").names("Скорпион", "Scorpion").price(30000)
            .colors(0xFFD400, 0xFF6A00, 0xE01919, 0xF2F2F2, 0x1F6FEB, 0x1A1B1E).accent(0x15161A).seatColor(0x16161A)
            .seats2(SX, -0.15F, HIP).hit(1.58F).perf(1.38F, 1.7F, 2.4F, 70F).wheel(0.36F)
            .cockpit(0x16161A, 0xFF6A00, 0x202024, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.32F, 0.80F, 0.80F, 0.10F, 0.36F}, {2.10F, 0.97F, 0.97F, 0.10F, 0.46F}, {1.40F, 1.00F, 1.00F, 0.10F, 0.70F},
                    {0.95F, 1.00F, 1.00F, 0.10F, 0.82F}, {-1.00F, 1.00F, 1.00F, 0.10F, 0.86F}, {-1.80F, 0.98F, 0.98F, 0.10F, 0.80F},
                    {-2.20F, 0.95F, 0.95F, 0.16F, 0.88F}, {-2.42F, 0.86F, 0.86F, 0.34F, 0.98F}})
                    .topAt(3, Mat.NONE).front(Mat.BLACK).done();
                b.cabin(new float[][]{
                    {0.95F, 0.97F, 0.97F, 0.82F, 0.82F}, {0.15F, 0.97F, 0.72F, 0.836F, 1.50F},
                    {-0.90F, 0.97F, 0.70F, 0.858F, 1.50F}, {-1.55F, 0.95F, 0.85F, 0.819F, 0.819F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.09F, 0.07F, 0.10F).slopeSide(0.09F));
                b.wheels(tub, 1.45F, -1.30F, 0.35F, 0.37F, 0.30F, 0.40F, 6, 0.66F);
                // nose: slit lights, black intake, big carbon splitter with end plates and canards
                b.boxS(0.38F, 0.78F, 0.23F, 0.31F, 2.30F, 2.345F, Mat.HEAD);
                b.box(-0.70F, 0.70F, 0.13F, 0.20F, 2.31F, 2.35F, Mat.BLACK);
                b.box(-0.34F, 0.34F, 0.21F, 0.30F, 2.31F, 2.35F, Mat.BLACK);
                b.box(-0.95F, 0.95F, 0.07F, 0.11F, 2.02F, 2.52F, Mat.CARBON);
                b.boxS(0.93F, 0.97F, 0.07F, 0.24F, 2.10F, 2.52F, Mat.CARBON);
                b.boxS(0.78F, 0.95F, 0.19F, 0.21F, 2.12F, 2.28F, Mat.CARBON);
                // hood: louvres and a centre stripe
                for (float z : new float[]{1.30F, 1.18F, 1.06F}) {
                    b.topDecal(tub, Mat.BLACK, z, z - 0.07F, 0.30F, 0.75F);
                    b.topDecal(tub, Mat.BLACK, z, z - 0.07F, -0.75F, -0.30F);
                }
                b.topDecal(tub, Mat.ACCENT, 2.08F, 1.42F, -0.14F, 0.14F);
                b.topDecal(tub, Mat.ACCENT, 1.38F, 0.97F, -0.14F, 0.14F);
                // flanks: door lines, front fender vent, big side intakes
                for (float z : new float[]{0.55F, -0.76F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.22F, 0.84F);
                b.sideDecal(tub, Mat.BLACK, 1.08F, 0.78F, 0.46F, 0.62F);
                b.sideDecal(tub, Mat.CARBON, -0.82F, -1.50F, 0.34F, 0.68F);
                b.sideDecal(tub, Mat.CHROME, 0.30F, 0.12F, 0.70F, 0.74F);
                b.boxS(0.98F, 1.10F, 0.84F, 0.92F, 0.55F, 0.72F, Mat.PAINT);
                // roof scoop
                b.boxF(-0.14F, 0.14F, 1.50F, 1.57F, -0.80F, -0.30F, Mat.PAINT, Mat.NONE, Mat.PAINT, Mat.PAINT, Mat.BLACK, Mat.PAINT);
                // tail: wing on struts, light bar, plate, diffuser fins and twin pipes
                b.boxS(0.46F, 0.52F, 0.88F, 1.30F, -2.30F, -2.20F, Mat.CARBON);
                b.box(-0.98F, 0.98F, 1.28F, 1.34F, -2.42F, -1.98F, Mat.CARBON);
                b.boxS(0.96F, 1.00F, 1.10F, 1.42F, -2.44F, -1.96F, Mat.CARBON);
                b.boxS(0.06F, 0.80F, 0.84F, 0.92F, -2.445F, -2.40F, Mat.TAIL);
                plate(b, -2.44F, 0.52F, -1);
                for (float x : new float[]{0.14F, 0.40F, 0.66F}) b.boxS(x, x + 0.04F, 0.10F, 0.34F, -2.40F, -2.00F, Mat.CARBON);
                b.box(-0.84F, 0.84F, 0.28F, 0.34F, -2.44F, -2.00F, Mat.CARBON);
                b.cylZ(0.28F, 0.50F, -2.58F, -2.38F, 0.085F, 8, Mat.CHROME, Mat.DKGRAY);
                b.cylZ(-0.28F, 0.50F, -2.58F, -2.38F, 0.085F, 8, Mat.CHROME, Mat.DKGRAY);
                b.interior(seats(-0.15F), 0.90F, -1.00F, 0.97F, 0.13F, 0.80F);
                return b.build();
            }));
    }

    // ---------------------------------------------------------------------------------------------- Dagger

    private static void dagger() {
        Cars.add(CarDef.of("kinzhal", CarClass.SUPER).bb("lambo_aventador").names("Кинжал", "Dagger").price(42000)
            .colors(0x9BEA2A, 0xFF7A00, 0xFFD400, 0xF4F4F4, 0x16171A, 0xD00A0A).accent(0x101114).seatColor(0x1C1C20)
            .seats2(SX, 0.05F, HIP).hit(1.52F).perf(1.45F, 1.9F, 2.8F, 75F).wheel(0.38F)
            .cockpit(0x101114, 0x9BEA2A, 0x1C1C20, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.35F, 0.66F, 0.66F, 0.10F, 0.22F}, {2.15F, 0.95F, 0.95F, 0.10F, 0.30F}, {1.50F, 1.00F, 1.00F, 0.10F, 0.70F},
                    {-0.60F, 1.00F, 1.00F, 0.10F, 0.92F}, {-1.30F, 1.00F, 1.00F, 0.10F, 0.97F}, {-2.30F, 0.92F, 0.92F, 0.14F, 0.95F},
                    {-2.40F, 0.86F, 0.86F, 0.26F, 0.90F}})
                    .topAt(2, Mat.NONE).front(Mat.BLACK).done();
                b.cabin(new float[][]{
                    {1.50F, 0.98F, 0.98F, 0.70F, 0.70F}, {0.35F, 0.98F, 0.70F, 0.82F, 1.50F},
                    {-0.55F, 0.98F, 0.70F, 0.915F, 1.50F}, {-1.35F, 0.98F, 0.90F, 0.969F, 0.969F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SOLID).rails(0.09F, 0.07F, 0.10F).slopeSide(0.10F).pillar(-0.95F, 0.80F));
                b.wheels(tub, 1.40F, -1.30F, 0.36F, 0.38F, 0.30F, 0.42F, 5, 0.64F);
                // knife nose: slit lights on the ramp and across the lip
                b.topDecal(tub, Mat.HEAD, 2.31F, 2.22F, 0.20F, 0.80F);
                b.topDecal(tub, Mat.HEAD, 2.31F, 2.22F, -0.80F, -0.20F);
                b.box(-0.60F, 0.60F, 0.14F, 0.18F, 2.34F, 2.375F, Mat.HEAD);
                b.box(-0.50F, 0.50F, 0.10F, 0.14F, 2.34F, 2.40F, Mat.CARBON);
                b.boxS(0.55F, 0.92F, 0.10F, 0.14F, 2.10F, 2.36F, Mat.CARBON);
                // sharp creases and vents on the ramp
                b.topDecal(tub, Mat.BLACK, 1.95F, 1.80F, 0.30F, 0.70F);
                b.topDecal(tub, Mat.BLACK, 1.95F, 1.80F, -0.70F, -0.30F);
                b.topDecal(tub, Mat.ACCENT, 2.12F, 1.52F, -0.06F, 0.06F);
                b.sideDecal(tub, Mat.ACCENT, 1.95F, -0.40F, 0.53F, 0.555F);
                b.sideDecal(tub, Mat.CARBON, -0.80F, -1.40F, 0.30F, 0.86F);
                for (float z : new float[]{1.05F, -0.50F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.20F, 0.76F);
                b.boxS(0.98F, 1.10F, 0.72F, 0.80F, 1.00F, 1.18F, Mat.PAINT);
                // engine deck louvres
                for (float z : new float[]{-1.45F, -1.65F, -1.85F, -2.05F}) b.topDecal(tub, Mat.BLACK, z, z - 0.09F, -0.60F, 0.60F);
                // tail: wing on pylons, light slit, plate, diffuser, centre exhaust
                b.boxS(0.36F, 0.44F, 0.95F, 1.22F, -2.30F, -2.05F, Mat.CARBON);
                b.box(-1.00F, 1.00F, 1.22F, 1.27F, -2.42F, -1.92F, Mat.CARBON);
                b.boxS(0.98F, 1.02F, 1.14F, 1.34F, -2.44F, -1.94F, Mat.CARBON);
                b.box(-0.82F, 0.82F, 0.74F, 0.80F, -2.425F, -2.38F, Mat.TAIL);
                plate(b, -2.40F, 0.40F, -1);
                b.box(-0.84F, 0.84F, 0.14F, 0.26F, -2.42F, -2.05F, Mat.CARBON);
                for (float x : new float[]{0.12F, 0.36F, 0.60F}) b.boxS(x, x + 0.04F, 0.10F, 0.26F, -2.40F, -2.05F, Mat.CARBON);
                b.cylZ(0.0F, 0.52F, -2.56F, -2.38F, 0.11F, 6, Mat.CHROME, Mat.DKGRAY);
                b.interior(seats(0.05F), 1.45F, -0.55F, 0.96F, 0.13F, 0.70F);
                return b.build();
            }));
    }

    // ---------------------------------------------------------------------------------------------- Peregrine

    private static void peregrine() {
        Cars.add(CarDef.of("sapsan", CarClass.SUPER).bb("lambo_aventador").names("Сапсан", "Peregrine").price(55000)
            .colors(0x6F8FB0, 0x1F4D3A, 0xE8DCC0, 0x701C2B, 0x15161A, 0xB8BEC6).accent(0x1A1A1E).seatColor(0x6B3A22)
            .seats2(SX, -0.55F, HIP).hit(1.52F).perf(1.45F, 1.9F, 2.6F, 80F).wheel(0.35F)
            .cockpit(0x2A1E16, 0xC9A227, 0x6B4A2E, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.45F, 0.60F, 0.60F, 0.13F, 0.36F}, {2.30F, 0.80F, 0.76F, 0.11F, 0.46F}, {2.00F, 0.92F, 0.84F, 0.10F, 0.56F},
                    {1.20F, 1.00F, 0.90F, 0.10F, 0.70F}, {0.70F, 1.00F, 0.97F, 0.10F, 0.80F}, {-1.30F, 1.00F, 0.97F, 0.10F, 0.82F},
                    {-2.00F, 0.97F, 0.88F, 0.12F, 0.86F}, {-2.30F, 0.90F, 0.80F, 0.20F, 0.92F}, {-2.45F, 0.82F, 0.76F, 0.30F, 0.98F}})
                    .topAt(4, Mat.NONE).front(Mat.BLACK).done();
                b.cabin(new float[][]{
                    {0.70F, 0.97F, 0.97F, 0.80F, 0.80F}, {-0.15F, 0.97F, 0.74F, 0.808F, 1.48F}, {-0.55F, 0.97F, 0.74F, 0.812F, 1.505F},
                    {-1.20F, 0.97F, 0.74F, 0.8195F, 1.49F}, {-1.95F, 0.95F, 0.86F, 0.857F, 0.857F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, ROOF, SLOPE).rails(0.08F).slopeSide(0.08F));
                b.wheels(tub, 1.50F, -1.40F, 0.35F, 0.36F, 0.28F, 0.34F, 10, 0.66F);
                // nose: chrome-framed grille, swept headlight pods
                b.box(-0.45F, 0.45F, 0.17F, 0.33F, 2.44F, 2.49F, Mat.BLACK);
                b.box(-0.48F, 0.48F, 0.15F, 0.17F, 2.44F, 2.50F, Mat.CHROME);
                b.box(-0.48F, 0.48F, 0.33F, 0.35F, 2.44F, 2.50F, Mat.CHROME);
                b.boxS(0.40F, 0.78F, 0.30F, 0.42F, 2.20F, 2.31F, Mat.HEAD);
                b.boxS(0.40F, 0.78F, 0.18F, 0.26F, 2.22F, 2.31F, Mat.AMBER);
                b.box(-0.30F, 0.30F, 0.10F, 0.15F, 2.40F, 2.48F, Mat.CARBON);
                // flanks: chrome sill line, fender gills, door line, mirrors
                b.sideDecal(tub, Mat.CHROME, 1.95F, -1.95F, 0.30F, 0.315F);
                for (float z : new float[]{1.02F, 0.90F, 0.78F}) b.sideDecal(tub, Mat.BLACK, z, z - 0.05F, 0.50F, 0.60F);
                for (float z : new float[]{0.50F, -1.12F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.22F, 0.80F);
                b.sideDecal(tub, Mat.CHROME, 0.30F, 0.12F, 0.70F, 0.735F);
                b.boxS(0.98F, 1.10F, 0.84F, 0.92F, 0.52F, 0.68F, Mat.PAINT);
                // tail: ducktail lip, slim light bar, plate, twin round pipes
                b.box(-0.70F, 0.70F, 0.94F, 0.99F, -2.52F, -2.32F, Mat.PAINT);
                b.boxS(0.40F, 0.78F, 0.72F, 0.80F, -2.485F, -2.44F, Mat.TAIL);
                b.box(-0.40F, 0.40F, 0.74F, 0.78F, -2.48F, -2.45F, Mat.CHROME);
                plate(b, -2.46F, 0.42F, -1);
                b.box(-0.74F, 0.74F, 0.18F, 0.30F, -2.50F, -2.38F, Mat.CARBON);
                b.cylZ(0.46F, 0.38F, -2.62F, -2.42F, 0.07F, 8, Mat.CHROME, Mat.DKGRAY);
                b.cylZ(-0.46F, 0.38F, -2.62F, -2.42F, 0.07F, 8, Mat.CHROME, Mat.DKGRAY);
                b.interior(seats(-0.55F), 0.65F, -1.30F, 0.94F, 0.13F, 0.80F);
                return b.build();
            }));
    }

    // ---------------------------------------------------------------------------------------------- Meteor

    private static void meteor() {
        Cars.add(CarDef.of("meteor", CarClass.SUPER).bb("lambo_aventador").names("Метеор", "Meteor").price(90000)
            .colors(0xF2F2F2, 0x9BEA2A, 0xFF6A00, 0x1E78FF, 0x1A1B1E, 0x7A2CF0, 0xFFD400).accent(0x0E0F12).seatColor(0x141418)
            .seats2(SX, -0.10F, HIP).hit(1.52F).perf(1.5F, 2.2F, 3.0F, 85F).wheel(0.38F)
            .cockpit(0x0E0F12, 0xFF6A00, 0x18181C, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.40F, 0.56F, 0.56F, 0.10F, 0.20F}, {2.20F, 0.84F, 0.84F, 0.10F, 0.30F}, {1.45F, 1.02F, 1.02F, 0.10F, 0.52F},
                    {0.90F, 1.00F, 1.00F, 0.10F, 0.64F}, {-0.70F, 1.00F, 0.98F, 0.10F, 0.72F}, {-1.40F, 1.02F, 0.92F, 0.10F, 0.78F},
                    {-2.20F, 0.86F, 0.80F, 0.12F, 0.74F}, {-2.45F, 0.74F, 0.70F, 0.28F, 0.70F}})
                    .topAt(3, Mat.NONE).front(Mat.BLACK).done();
                b.cabin(new float[][]{
                    {0.90F, 0.98F, 0.98F, 0.64F, 0.64F}, {0.20F, 0.98F, 0.74F, 0.675F, 1.50F}, {-0.50F, 0.98F, 0.74F, 0.71F, 1.50F},
                    {-1.20F, 0.90F, 0.40F, 0.763F, 1.10F}, {-1.85F, 0.80F, 0.50F, 0.7575F, 0.7575F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SOLID, SOLID).rails(0.09F, 0.07F, 0.10F, 0.10F).slopeSide(0.10F).pillar(-1.15F, 1.20F));
                b.wheels(tub, 1.45F, -1.35F, 0.37F, 0.39F, 0.30F, 0.44F, 5, 0.62F);
                // light strips instead of headlamps
                b.topDecal(tub, Mat.HEAD, 2.37F, 2.29F, 0.12F, 0.66F);
                b.topDecal(tub, Mat.HEAD, 2.37F, 2.29F, -0.66F, -0.12F);
                b.sideDecal(tub, Mat.HEAD, 1.95F, 1.60F, 0.40F, 0.44F);
                b.box(-0.45F, 0.45F, 0.11F, 0.17F, 2.39F, 2.43F, Mat.BLACK);
                b.box(-0.80F, 0.80F, 0.08F, 0.12F, 2.00F, 2.40F, Mat.CARBON);
                // floating fender blades over open wheel arches
                b.boxS(0.74F, 1.06F, 0.80F, 0.86F, 1.12F, 1.78F, Mat.PAINT);
                b.boxS(0.74F, 1.08F, 0.86F, 0.92F, -1.80F, -0.95F, Mat.PAINT);
                b.boxS(0.74F, 0.80F, 0.52F, 0.80F, 1.70F, 1.76F, Mat.PAINT);
                b.boxS(0.74F, 0.80F, 0.60F, 0.86F, -1.02F, -0.96F, Mat.PAINT);
                // flanks
                for (float z : new float[]{0.85F, -0.60F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.20F, 0.68F);
                b.sideDecal(tub, Mat.CARBON, -0.55F, -0.92F, 0.30F, 0.70F);
                b.sideDecal(tub, Mat.ACCENT, 1.00F, 0.30F, 0.36F, 0.40F);
                b.boxS(0.98F, 1.10F, 0.70F, 0.78F, 0.78F, 0.92F, Mat.PAINT);
                // twin tail fins, big diffuser, light strip, centre exhaust
                for (float x : new float[]{0.33F, -0.33F}) {
                    fin(b, x, Mat.PAINT, new float[]{-1.45F, 0.76F}, new float[]{-2.46F, 0.72F}, new float[]{-2.46F, 1.22F}, new float[]{-2.12F, 1.14F});
                }
                b.box(-0.70F, 0.70F, 0.60F, 0.66F, -2.47F, -2.43F, Mat.TAIL);
                b.box(-0.86F, 0.86F, 0.20F, 0.28F, -2.62F, -2.15F, Mat.CARBON);
                for (float x : new float[]{0.0F, 0.20F, 0.42F, 0.66F}) {
                    if (x == 0.0F) b.box(-0.02F, 0.02F, 0.10F, 0.28F, -2.60F, -2.10F, Mat.CARBON);
                    else b.boxS(x, x + 0.04F, 0.10F, 0.28F, -2.60F, -2.10F, Mat.CARBON);
                }
                b.cylZ(0.0F, 0.48F, -2.60F, -2.40F, 0.12F, 8, Mat.CHROME, Mat.DKGRAY);
                plate(b, -2.46F, 0.34F, -1);
                b.interior(seats(-0.10F), 0.85F, -0.60F, 0.98F, 0.13F, 0.64F);
                return b.build();
            }));
    }
}
