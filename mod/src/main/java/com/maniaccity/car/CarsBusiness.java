package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;

/** Business class: executive sedan, fastback, big SUV, double-cab pickup, muscle coupe. */
final class CarsBusiness {
    private CarsBusiness() {}

    static void register() {
        Cars.add(direktor());
        Cars.add(strela());
        Cars.add(monolit());
        Cars.add(mamont());
        Cars.add(buyan());
    }

    /** Dark door cut lines at the given z positions. */
    private static void doorLines(MeshBuilder b, Loft tub, float y0, float y1, float... zs) {
        for (float z : zs) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, y0, y1);
    }

    // ------------------------------------------------------------------ Director: long formal sedan

    private static CarDef direktor() {
        return CarDef.of("direktor", CarClass.BUSINESS).bb("lada_vesta").names("Директор", "Director").price(4200)
            .colors(0x16181C, 0x14264A, 0x3A3D42, 0xA9B0B8, 0xE9E9E4, 0x5C1224).accent(0x16181C).seatColor(0xC8B48A)
            .seats4(0.42F, 0.15F, -1.00F, 0.42F, 0.42F).hit(1.70F).perf(1.12F, 1.15F, 1.3F, 70F)
            .cockpit(0x1E1B18, 0xC9A227, 0xC8B48A, CarDef.HUD_LUXURY)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                float belt = 1.00F;
                Loft tub = b.loft(new float[][]{
                    {2.75F, 0.82F, 0.82F, 0.22F, 0.74F}, {2.58F, 0.96F, 0.96F, 0.18F, 0.86F}, {1.25F, 1.00F, 1.00F, 0.17F, belt},
                    {-2.00F, 1.00F, 1.00F, 0.17F, 1.01F}, {-2.55F, 0.96F, 0.96F, 0.18F, 1.00F}, {-2.72F, 0.88F, 0.88F, 0.22F, 0.90F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.25F, 0.98F, 0.98F, belt, belt}, {0.45F, 0.98F, 0.90F, belt, 1.70F},
                    {-1.60F, 0.98F, 0.90F, belt, 1.70F}, {-2.00F, 0.98F, 0.98F, belt, belt}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.08F, 0.14F).slopeSide(0.12F).pillar(-0.42F, 0.15F).pillar(-1.45F, 0.20F));
                b.wheels(tub, 1.75F, -1.75F, 0.35F, 0.35F, 0.27F, 0.27F, 6, 0.64F);
                // front: wide barred grille, tall lamps, chrome bumper
                b.box(-0.42F, 0.42F, 0.40F, 0.74F, 2.735F, 2.785F, Mat.CHROME);
                b.box(-0.37F, 0.37F, 0.44F, 0.70F, 2.74F, 2.80F, Mat.BLACK);
                for (int i = 0; i < 4; i++) b.box(-0.37F, 0.37F, 0.46F + i * 0.065F, 0.48F + i * 0.065F, 2.74F, 2.81F, Mat.CHROME);
                b.boxS(0.46F, 0.80F, 0.48F, 0.68F, 2.735F, 2.785F, Mat.HEAD);
                b.boxS(0.50F, 0.80F, 0.38F, 0.45F, 2.735F, 2.785F, Mat.AMBER);
                b.box(-0.84F, 0.84F, 0.24F, 0.32F, 2.72F, 2.82F, Mat.CHROME);
                b.box(-0.80F, 0.80F, 0.19F, 0.24F, 2.70F, 2.80F, Mat.BLACK);
                b.box(-0.26F, 0.26F, 0.33F, 0.41F, 2.74F, 2.80F, Mat.PLATE);
                b.box(-0.03F, 0.03F, 0.86F, 0.94F, 2.50F, 2.60F, Mat.CHROME); // hood ornament
                // rear
                b.boxS(0.48F, 0.86F, 0.60F, 0.78F, -2.76F, -2.70F, Mat.TAIL);
                b.box(-0.48F, 0.48F, 0.66F, 0.71F, -2.76F, -2.71F, Mat.CHROME);
                b.box(-0.26F, 0.26F, 0.38F, 0.48F, -2.77F, -2.72F, Mat.PLATE);
                b.box(-0.88F, 0.88F, 0.24F, 0.32F, -2.76F, -2.64F, Mat.CHROME);
                b.box(-0.84F, 0.84F, 0.19F, 0.24F, -2.74F, -2.62F, Mat.BLACK);
                // mirrors, chrome belt and sill lines, door cuts, handles
                b.boxS(1.00F, 1.15F, 1.00F, 1.11F, 0.92F, 1.12F, Mat.PAINT);
                b.sideDecal(tub, Mat.CHROME, -1.95F, 1.20F, 0.93F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, -2.00F, 1.20F, 0.25F, 0.28F);
                doorLines(b, tub, 0.28F, 0.97F, 0.78F, -0.42F, -1.78F);
                b.sideDecal(tub, Mat.CHROME, 0.10F, 0.34F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.CHROME, -0.88F, -0.64F, 0.84F, 0.88F);
                b.interior(new float[][]{{0.42F, 0.15F, 0.42F}, {-0.42F, 0.15F, 0.42F}, {0.42F, -1.00F, 0.42F}, {-0.42F, -1.00F, 0.42F}},
                    1.22F, -1.98F, 0.98F, 0.20F, belt);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Arrow: fastback liftback

    private static CarDef strela() {
        return CarDef.of("strela", CarClass.BUSINESS).bb("toyota_camry").names("Стрела", "Arrow").price(4800)
            .colors(0xA3162A, 0x2A5A9A, 0xB5BBC2, 0xEDEDE8, 0x30333A, 0x1F5C47).accent(0x16181C).seatColor(0x2A2C32)
            .seats4(0.42F, 0.05F, -0.78F, 0.38F, 0.38F).hit(1.64F).perf(1.2F, 1.25F, 1.2F, 65F)
            .cockpit(0x1B1D22, 0xC62828, 0x3A3D42, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                float belt = 0.96F;
                Loft tub = b.loft(new float[][]{
                    {2.45F, 0.80F, 0.80F, 0.18F, 0.54F}, {2.30F, 0.92F, 0.92F, 0.15F, 0.62F}, {1.25F, 0.99F, 0.99F, 0.14F, belt},
                    {-2.15F, 0.99F, 0.99F, 0.14F, belt}, {-2.38F, 0.95F, 0.95F, 0.15F, 0.95F}, {-2.50F, 0.87F, 0.87F, 0.17F, 0.86F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.25F, 0.96F, 0.96F, belt, belt}, {0.38F, 0.96F, 0.88F, belt, 1.62F},
                    {-0.95F, 0.96F, 0.86F, belt, 1.62F}, {-2.15F, 0.96F, 0.92F, belt, belt}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.07F, 0.17F).slopeSide(0.09F).pillar(-0.30F, 0.12F));
                b.wheels(tub, 1.50F, -1.30F, 0.33F, 0.34F, 0.27F, 0.29F, 7, 0.66F);
                // front: slim lamps, low intake, thin grille
                b.boxS(0.34F, 0.78F, 0.46F, 0.55F, 2.43F, 2.475F, Mat.HEAD);
                b.boxS(0.46F, 0.78F, 0.40F, 0.45F, 2.43F, 2.475F, Mat.AMBER);
                b.box(-0.28F, 0.28F, 0.43F, 0.52F, 2.43F, 2.48F, Mat.BLACK);
                b.box(-0.60F, 0.60F, 0.18F, 0.36F, 2.42F, 2.485F, Mat.BLACK);
                b.box(-0.82F, 0.82F, 0.15F, 0.20F, 2.38F, 2.47F, Mat.ACCENT);
                b.box(-0.24F, 0.24F, 0.37F, 0.44F, 2.44F, 2.49F, Mat.PLATE);
                // rear: full-width light band, diffuser, lip spoiler
                b.boxS(0.06F, 0.84F, 0.60F, 0.70F, -2.52F, -2.47F, Mat.TAIL);
                b.box(-0.06F, 0.06F, 0.60F, 0.70F, -2.52F, -2.47F, Mat.BLACK);
                b.box(-0.24F, 0.24F, 0.40F, 0.50F, -2.53F, -2.48F, Mat.PLATE);
                b.box(-0.78F, 0.78F, 0.17F, 0.30F, -2.52F, -2.42F, Mat.ACCENT);
                b.box(-0.90F, 0.90F, 0.95F, 1.01F, -2.45F, -2.22F, Mat.ACCENT);
                b.boxS(0.96F, 1.10F, 0.96F, 1.05F, 0.95F, 1.12F, Mat.PAINT);
                b.sideDecal(tub, Mat.ACCENT, -2.10F, 1.20F, 0.25F, 0.30F);
                doorLines(b, tub, 0.26F, 0.95F, 0.70F, -0.30F, -1.55F);
                b.sideDecal(tub, Mat.CHROME, 0.10F, 0.28F, 0.82F, 0.86F);
                b.sideDecal(tub, Mat.CHROME, -0.78F, -0.60F, 0.82F, 0.86F);
                b.interior(new float[][]{{0.42F, 0.05F, 0.38F}, {-0.42F, 0.05F, 0.38F}, {0.42F, -0.78F, 0.38F}, {-0.42F, -0.78F, 0.38F}},
                    1.22F, -2.10F, 0.96F, 0.18F, belt);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Monolith: big tall SUV

    private static CarDef monolit() {
        return CarDef.of("monolit", CarClass.BUSINESS).bb("bmw_m5").names("Монолит", "Monolith").price(5600)
            .colors(0x16181C, 0xE9E9E4, 0x1F3D2B, 0x3A3D42, 0xB59A6A, 0x1B2E52).accent(0x16181C).seatColor(0x2A2622)
            .seats4(0.42F, 0.20F, -0.95F, 0.50F, 0.52F).hit(2.04F).wheel(0.42F).perf(1.1F, 1.2F, 1.7F, 90F)
            .cockpit(0x242424, 0xB0B4BA, 0x4A4A4A, CarDef.HUD_STANDARD)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                float belt = 1.18F;
                Loft tub = b.loft(new float[][]{
                    {2.55F, 0.86F, 0.86F, 0.36F, 1.02F}, {2.40F, 1.00F, 1.00F, 0.32F, 1.08F}, {1.30F, 1.00F, 1.00F, 0.30F, belt},
                    {-2.50F, 1.00F, 1.00F, 0.30F, belt}, {-2.64F, 0.97F, 0.97F, 0.34F, 1.12F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.30F, 0.98F, 0.98F, belt, belt}, {0.52F, 0.98F, 0.94F, belt, 1.92F},
                    {-2.36F, 0.98F, 0.94F, belt, 1.92F}, {-2.50F, 0.98F, 0.98F, belt, belt}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.10F, 0.09F, 0.14F).slopeSide(0.10F).sill(0.14F)
                        .pillar(-0.38F, 0.15F).pillar(-1.45F, 0.15F));
                b.wheels(tub, 1.78F, -1.62F, 0.42F, 0.42F, 0.32F, 0.32F, 8, 0.60F);
                // front: tall flat nose, big grille, square lamps, skid plate
                b.box(-0.54F, 0.54F, 0.92F, 0.98F, 2.52F, 2.60F, Mat.CHROME);
                b.box(-0.52F, 0.52F, 0.52F, 0.92F, 2.52F, 2.60F, Mat.BLACK);
                for (int i = 0; i < 4; i++) b.box(-0.50F, 0.50F, 0.58F + i * 0.09F, 0.61F + i * 0.09F, 2.52F, 2.62F, Mat.CHROME);
                b.boxS(0.60F, 0.96F, 0.64F, 0.90F, 2.52F, 2.575F, Mat.HEAD);
                b.boxS(0.60F, 0.84F, 0.38F, 0.48F, 2.55F, 2.64F, Mat.HEAD);
                b.box(-0.90F, 0.90F, 0.34F, 0.52F, 2.48F, 2.66F, Mat.DKGRAY);
                b.box(-0.55F, 0.55F, 0.34F, 0.40F, 2.60F, 2.70F, Mat.SILVER);
                b.box(-0.26F, 0.26F, 0.54F, 0.62F, 2.50F, 2.56F, Mat.PLATE);
                // rear: vertical lamp strips, step bumper
                b.boxS(0.84F, 0.98F, 0.62F, 1.12F, -2.67F, -2.60F, Mat.TAIL);
                b.box(-0.70F, 0.70F, 0.66F, 0.74F, -2.67F, -2.62F, Mat.BLACK);
                b.box(-0.26F, 0.26F, 0.52F, 0.62F, -2.68F, -2.63F, Mat.PLATE);
                b.box(-0.98F, 0.98F, 0.34F, 0.50F, -2.76F, -2.58F, Mat.DKGRAY);
                // roof rails, cross bars and a lamp bar
                b.boxS(0.70F, 0.78F, 1.92F, 1.97F, -2.20F, 0.30F, Mat.CHROME);
                for (float zc : new float[]{0.05F, -0.80F, -1.65F}) b.box(-0.78F, 0.78F, 1.96F, 2.00F, zc - 0.05F, zc + 0.05F, Mat.BLACK);
                b.box(-0.60F, 0.60F, 1.97F, 2.04F, 0.34F, 0.44F, Mat.BLACK);
                for (int i = 0; i < 4; i++) b.box(-0.54F + i * 0.30F, -0.34F + i * 0.30F, 1.98F, 2.02F, 0.44F, 0.47F, Mat.HEAD);
                // mirrors, running boards, door cuts, handles
                b.boxS(1.00F, 1.16F, 1.16F, 1.30F, 0.95F, 1.18F, Mat.BLACK);
                b.boxS(1.00F, 1.12F, 0.40F, 0.46F, -1.10F, 1.00F, Mat.DKGRAY);
                doorLines(b, tub, 0.34F, 1.17F, 0.88F, -0.38F, -1.60F);
                b.sideDecal(tub, Mat.CHROME, 0.30F, 0.56F, 1.00F, 1.05F);
                b.sideDecal(tub, Mat.CHROME, -0.64F, -0.38F, 1.00F, 1.05F);
                b.sideDecal(tub, Mat.DKGRAY, -2.45F, 1.25F, 0.34F, 0.40F);
                // third row bench behind the rear seats
                b.box(-0.84F, 0.84F, 0.30F, 0.48F, -2.15F, -1.70F, Mat.SEAT);
                b.box(-0.84F, 0.84F, 0.48F, 1.26F, -2.22F, -2.10F, Mat.SEAT);
                b.interior(new float[][]{{0.42F, 0.20F, 0.50F}, {-0.42F, 0.20F, 0.50F}, {0.42F, -0.95F, 0.52F}, {-0.42F, -0.95F, 0.52F}},
                    1.26F, -2.46F, 0.98F, 0.30F, belt);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Mammoth: double-cab pickup

    private static CarDef mamont() {
        return CarDef.of("mamont", CarClass.BUSINESS).bb("mercedes_g63").names("Мамонт", "Mammoth").price(4500)
            .colors(0x2E4A2A, 0xE8B923, 0x9E1C1C, 0xE9E9E4, 0x16181C, 0xB59A6A, 0x3E5F8A).accent(0x16181C).seatColor(0x3A3328)
            .seats4(0.42F, 0.40F, -0.55F, 0.50F, 0.52F).hit(1.90F).wheel(0.42F).perf(1.05F, 1.2F, 1.6F, 85F)
            .cockpit(0x2B2B2B, 0xE0A020, 0x56606B, CarDef.HUD_TRUCK)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                float belt = 1.15F;
                Loft tub = b.loft(new float[][]{
                    {2.70F, 0.86F, 0.86F, 0.34F, 1.00F}, {2.56F, 1.00F, 1.00F, 0.30F, 1.04F}, {1.45F, 1.00F, 1.00F, 0.28F, belt},
                    {-1.10F, 1.00F, 1.00F, 0.28F, belt}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.45F, 0.98F, 0.98F, belt, belt}, {0.80F, 0.98F, 0.94F, belt, 1.88F},
                    {-0.95F, 0.98F, 0.94F, belt, 1.88F}, {-1.10F, 0.98F, 0.98F, belt, belt}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.10F, 0.09F, 0.12F).slopeSide(0.10F).sill(0.14F).pillar(-0.08F, 0.14F));
                b.wheels(tub, 1.85F, -1.85F, 0.42F, 0.42F, 0.32F, 0.32F, 6, 0.58F);
                // open bed: underside, liner floor, side walls, tailgate, sports bar
                b.box(-0.88F, 0.88F, 0.30F, 0.58F, -2.72F, -1.10F, Mat.UNDER);
                b.box(-0.88F, 0.88F, 0.58F, 0.64F, -2.72F, -1.10F, Mat.DKGRAY);
                b.boxS(0.88F, 1.00F, 0.30F, 1.12F, -2.72F, -1.10F, Mat.PAINT);
                b.box(-1.00F, 1.00F, 0.32F, 1.10F, -2.80F, -2.72F, Mat.PAINT);
                b.box(-0.30F, 0.30F, 0.92F, 0.98F, -2.82F, -2.78F, Mat.CHROME);
                b.boxS(0.80F, 0.98F, 0.68F, 1.00F, -2.82F, -2.78F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.48F, 0.58F, -2.82F, -2.78F, Mat.PLATE);
                b.box(-1.00F, 1.00F, 0.34F, 0.50F, -2.92F, -2.72F, Mat.CHROME);
                b.boxS(0.80F, 0.86F, 1.12F, 1.52F, -1.26F, -1.20F, Mat.CHROME);
                b.box(-0.86F, 0.86F, 1.46F, 1.52F, -1.26F, -1.20F, Mat.CHROME);
                b.box(-0.30F, 0.30F, 1.12F, 1.15F, -2.72F, -1.12F, Mat.NONE == 0 ? Mat.BLACK : Mat.DKGRAY);
                // front: grille, lamps, bull bar
                b.box(-0.46F, 0.46F, 0.56F, 0.94F, 2.69F, 2.74F, Mat.BLACK);
                b.box(-0.48F, 0.48F, 0.94F, 1.00F, 2.69F, 2.76F, Mat.CHROME);
                for (int i = 0; i < 3; i++) b.box(-0.44F, 0.44F, 0.62F + i * 0.12F, 0.65F + i * 0.12F, 2.69F, 2.76F, Mat.CHROME);
                b.boxS(0.52F, 0.94F, 0.66F, 0.90F, 2.69F, 2.735F, Mat.HEAD);
                b.boxS(0.52F, 0.80F, 0.40F, 0.50F, 2.69F, 2.735F, Mat.AMBER);
                b.boxS(0.48F, 0.54F, 0.40F, 0.92F, 2.76F, 2.84F, Mat.CHROME);
                b.box(-0.54F, 0.54F, 0.86F, 0.92F, 2.76F, 2.84F, Mat.CHROME);
                b.box(-0.54F, 0.54F, 0.44F, 0.50F, 2.76F, 2.84F, Mat.CHROME);
                b.box(-0.96F, 0.96F, 0.34F, 0.44F, 2.66F, 2.78F, Mat.DKGRAY);
                b.box(-0.24F, 0.24F, 0.58F, 0.66F, 2.84F, 2.88F, Mat.PLATE);
                // mirrors, steps, door cuts, handles
                b.boxS(1.00F, 1.16F, 1.14F, 1.30F, 1.20F, 1.42F, Mat.BLACK);
                b.boxS(1.00F, 1.12F, 0.40F, 0.46F, -0.90F, 1.00F, Mat.DKGRAY);
                doorLines(b, tub, 0.34F, 1.14F, 1.00F, -0.08F, -1.08F);
                b.sideDecal(tub, Mat.CHROME, 0.50F, 0.76F, 1.00F, 1.05F);
                b.sideDecal(tub, Mat.CHROME, -0.46F, -0.20F, 1.00F, 1.05F);
                b.interior(new float[][]{{0.42F, 0.40F, 0.50F}, {-0.42F, 0.40F, 0.50F}, {0.42F, -0.55F, 0.52F}, {-0.42F, -0.55F, 0.52F}},
                    1.42F, -1.08F, 0.98F, 0.30F, belt);
                return b.build();
            });
    }

    // ------------------------------------------------------------------ Bruiser: muscle coupe

    private static CarDef buyan() {
        return CarDef.of("buyan", CarClass.BUSINESS).bb("mercedes_e63").names("Буян", "Bruiser").price(6500)
            .colors(0xE06A10, 0xB01E1E, 0x1D4FA8, 0x16181C, 0x2E7D32, 0xF2C200).accent(0xE9E9E4).seatColor(0x5A1818)
            .seats4(0.42F, -0.15F, -1.05F, 0.38F, 0.38F).hit(1.64F).perf(1.25F, 1.45F, 1.8F, 70F)
            .cockpit(0x1A1A1A, 0xF2C200, 0x2E2E2E, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                float belt = 0.98F;
                Loft tub = b.loft(new float[][]{
                    {2.70F, 0.80F, 0.80F, 0.18F, 0.68F}, {2.54F, 0.94F, 0.94F, 0.15F, 0.78F}, {0.95F, 1.00F, 1.00F, 0.15F, belt},
                    {-1.95F, 1.00F, 1.00F, 0.15F, belt}, {-2.50F, 0.98F, 0.98F, 0.17F, 1.02F}, {-2.66F, 0.90F, 0.90F, 0.20F, 0.96F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {0.95F, 0.97F, 0.97F, belt, belt}, {0.20F, 0.97F, 0.86F, belt, 1.62F},
                    {-1.35F, 0.97F, 0.86F, belt, 1.62F}, {-1.95F, 0.97F, 0.95F, belt, belt}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.07F, 0.14F).slopeSide(0.09F).pillar(-1.00F, 0.30F));
                b.wheels(tub, 1.85F, -1.55F, 0.35F, 0.37F, 0.26F, 0.36F, 5, 0.60F);
                // hood scoop with a black mouth
                b.loft(new float[][]{{2.15F, 0.32F, 0.32F, 0.80F, 0.90F}, {1.95F, 0.34F, 0.28F, 0.80F, 0.945F}, {1.25F, 0.34F, 0.28F, 0.80F, 1.02F}})
                    .front(Mat.BLACK).rear(Mat.PAINT).decor().done();
                // racing stripes
                b.topDecal(tub, Mat.ACCENT, 2.50F, 0.98F, 0.40F, 0.56F);
                b.topDecal(tub, Mat.ACCENT, 2.50F, 0.98F, -0.56F, -0.40F);
                b.topDecal(tub, Mat.ACCENT, -1.95F, -2.50F, 0.40F, 0.56F);
                b.topDecal(tub, Mat.ACCENT, -1.95F, -2.50F, -0.56F, -0.40F);
                b.box(0.12F, 0.28F, 1.620F, 1.628F, -1.35F, 0.20F, Mat.ACCENT);
                b.box(-0.28F, -0.12F, 1.620F, 1.628F, -1.35F, 0.20F, Mat.ACCENT);
                // front: twin lamps, wide grille, air dam
                b.boxS(0.48F, 0.78F, 0.52F, 0.68F, 2.69F, 2.74F, Mat.HEAD);
                b.box(-0.44F, 0.44F, 0.50F, 0.66F, 2.69F, 2.75F, Mat.BLACK);
                b.box(-0.46F, 0.46F, 0.66F, 0.70F, 2.69F, 2.76F, Mat.CHROME);
                b.box(-0.46F, 0.46F, 0.46F, 0.50F, 2.69F, 2.76F, Mat.CHROME);
                b.box(-0.80F, 0.80F, 0.17F, 0.34F, 2.64F, 2.76F, Mat.BLACK);
                b.box(-0.24F, 0.24F, 0.36F, 0.44F, 2.70F, 2.76F, Mat.PLATE);
                // rear: panel with tri-bar lamps, ducktail, twin pipes
                b.box(-0.54F, 0.54F, 0.66F, 0.90F, -2.68F, -2.63F, Mat.BLACK);
                for (int i = 0; i < 3; i++) b.boxS(0.58F + i * 0.10F, 0.64F + i * 0.10F, 0.66F, 0.90F, -2.69F, -2.63F, Mat.TAIL);
                b.box(-0.24F, 0.24F, 0.40F, 0.48F, -2.69F, -2.64F, Mat.PLATE);
                b.box(-0.95F, 0.95F, 1.01F, 1.06F, -2.64F, -2.40F, Mat.ACCENT);
                b.cylZ(0.46F, 0.25F, -2.80F, -2.60F, 0.065F, 8, Mat.CHROME, Mat.BLACK);
                b.cylZ(-0.46F, 0.25F, -2.80F, -2.60F, 0.065F, 8, Mat.CHROME, Mat.BLACK);
                // mirrors, door cuts, handles, side gills
                b.boxS(0.99F, 1.12F, 0.98F, 1.06F, 0.72F, 0.88F, Mat.BLACK);
                doorLines(b, tub, 0.26F, 0.97F, 0.62F, -0.90F);
                b.sideDecal(tub, Mat.CHROME, -0.60F, -0.38F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.BLACK, 1.45F, 1.85F, 0.52F, 0.68F);
                b.sideDecal(tub, Mat.ACCENT, -1.90F, 1.30F, 0.27F, 0.31F);
                b.interior(new float[][]{{0.42F, -0.15F, 0.38F}, {-0.42F, -0.15F, 0.38F}, {0.42F, -1.05F, 0.38F}, {-0.42F, -1.05F, 0.38F}},
                    0.92F, -1.92F, 0.97F, 0.18F, belt);
                return b.build();
            });
    }
}
