package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;

final class CarsStandard {
    private CarsStandard() {}

    static void register() {
        Cars.add(CarDef.of("magistral", CarClass.STANDARD).bb("vaz_2114").names("Магистраль", "Magistral").price(1800)
            .colors(0xC62828, 0x1D4FA8, 0x2E7D32, 0xCFD4DA, 0x222222, 0x8A8F96).accent(0x16181C).seatColor(0x3A3A40)
            .seats4(0.42F, 0.10F, -0.85F, 0.40F, 0.40F).hit(1.68F).perf(1.0F, 1.0F, 1.0F, 55F)
            .cockpit(0x2B2B2B, 0xC62828, 0x6B6B6B, CarDef.HUD_STANDARD)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.45F, 0.78F, 0.78F, 0.20F, 0.66F}, {2.30F, 0.93F, 0.93F, 0.17F, 0.74F}, {1.20F, 0.99F, 0.99F, 0.16F, 0.97F},
                    {-1.65F, 0.99F, 0.99F, 0.16F, 0.98F}, {-2.30F, 0.95F, 0.95F, 0.17F, 0.96F}, {-2.45F, 0.85F, 0.85F, 0.20F, 0.84F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.12F, 0.97F, 0.97F, 0.97F, 0.97F}, {0.32F, 0.97F, 0.90F, 0.97F, 1.66F},
                    {-1.15F, 0.97F, 0.90F, 0.97F, 1.66F}, {-1.70F, 0.97F, 0.97F, 0.97F, 0.97F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(-0.40F, 0.13F));
                b.wheels(tub, 1.55F, -1.40F, 0.34F, 0.34F, 0.26F, 0.26F, 5, 0.62F);
                b.boxS(0.42F, 0.76F, 0.52F, 0.64F, 2.43F, 2.485F, Mat.HEAD);
                b.box(-0.38F, 0.38F, 0.40F, 0.58F, 2.43F, 2.48F, Mat.BLACK);
                b.box(-0.26F, 0.26F, 0.28F, 0.36F, 2.44F, 2.49F, Mat.PLATE);
                b.box(-0.80F, 0.80F, 0.17F, 0.30F, 2.40F, 2.50F, Mat.BLACK);
                b.boxS(0.45F, 0.78F, 0.60F, 0.74F, -2.485F, -2.43F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.40F, 0.48F, -2.49F, -2.44F, Mat.PLATE);
                b.box(-0.84F, 0.84F, 0.17F, 0.30F, -2.50F, -2.40F, Mat.BLACK);
                b.boxS(0.99F, 1.12F, 0.98F, 1.08F, 0.70F, 0.88F, Mat.PAINT);
                for (float z : new float[]{0.62F, -0.40F, -1.30F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, 0.18F, 0.36F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.CHROME, -0.62F, -0.44F, 0.84F, 0.88F);
                b.interior(new float[][]{{0.42F, 0.10F, 0.40F}, {-0.42F, 0.10F, 0.40F}, {0.42F, -0.85F, 0.40F}, {-0.42F, -0.85F, 0.40F}},
                    1.10F, -1.65F, 0.97F, 0.19F, 0.97F);
                return b.build();
            }));

        // ---------------------------------------------------------------- Dacha Wagon
        Cars.add(CarDef.of("dachnik", CarClass.STANDARD).bb("gaz_3110").names("Дачник", "Dacha Wagon").price(1500)
            .colors(0x8A9A5B, 0xC8B48A, 0x5A6E8C, 0xE4E4DE, 0x8C3B2E, 0x4A4F55).accent(0x16181C).seatColor(0x6B5A44)
            .seats4(0.42F, 0.10F, -0.85F, 0.40F, 0.40F).hit(1.76F).perf(0.98F, 0.98F, 1.0F, 58F)
            .cockpit(0x3A3226, 0xB08D57, 0xA89A80, CarDef.HUD_STANDARD)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.40F, 0.78F, 0.78F, 0.20F, 0.64F}, {2.25F, 0.93F, 0.93F, 0.17F, 0.72F}, {1.15F, 0.99F, 0.99F, 0.16F, 0.97F},
                    {-2.35F, 0.99F, 0.99F, 0.16F, 0.98F}, {-2.48F, 0.92F, 0.92F, 0.20F, 0.86F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.12F, 0.97F, 0.97F, 0.97F, 0.97F}, {0.32F, 0.97F, 0.90F, 0.97F, 1.68F},
                    {-2.08F, 0.97F, 0.90F, 0.97F, 1.68F}, {-2.40F, 0.97F, 0.95F, 0.97F, 0.97F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(-0.40F, 0.13F).pillar(-1.40F, 0.16F));
                b.wheels(tub, 1.52F, -1.55F, 0.34F, 0.34F, 0.26F, 0.26F, 5, 0.62F);
                // front: full width black grille with a chrome bar, slim lamps at the ends
                b.box(-0.50F, 0.50F, 0.38F, 0.58F, 2.38F, 2.43F, Mat.BLACK);
                b.box(-0.46F, 0.46F, 0.47F, 0.50F, 2.43F, 2.45F, Mat.CHROME);
                b.boxS(0.52F, 0.78F, 0.46F, 0.62F, 2.38F, 2.44F, Mat.HEAD);
                b.box(-0.26F, 0.26F, 0.26F, 0.36F, 2.38F, 2.45F, Mat.PLATE);
                b.box(-0.82F, 0.82F, 0.17F, 0.30F, 2.34F, 2.44F, Mat.BLACK);
                // rear: tall tail lamps in the corners, plate, bumper
                b.boxS(0.80F, 0.94F, 0.52F, 1.00F, -2.52F, -2.42F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.40F, 0.48F, -2.53F, -2.47F, Mat.PLATE);
                b.box(-0.88F, 0.88F, 0.17F, 0.30F, -2.54F, -2.42F, Mat.BLACK);
                b.box(-0.12F, 0.12F, 0.74F, 0.80F, -2.50F, -2.46F, Mat.CHROME);
                b.boxS(0.99F, 1.12F, 0.98F, 1.08F, 0.70F, 0.88F, Mat.BLACK);
                // roof rails with posts
                b.boxS(0.55F, 0.63F, 1.72F, 1.76F, -2.00F, 0.20F, Mat.BLACK);
                for (float z : new float[]{-1.90F, -1.00F, -0.10F, 0.15F}) b.boxS(0.55F, 0.63F, 1.67F, 1.72F, z - 0.04F, z + 0.04F, Mat.BLACK);
                for (float z : new float[]{0.62F, -0.40F, -1.40F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, 0.18F, 0.36F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.CHROME, -0.62F, -0.44F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.BLACK, -1.60F, -1.46F, 0.84F, 0.88F);
                b.interior(new float[][]{{0.42F, 0.10F, 0.40F}, {-0.42F, 0.10F, 0.40F}, {0.42F, -0.85F, 0.40F}, {-0.42F, -0.85F, 0.40F}},
                    1.10F, -2.30F, 0.97F, 0.19F, 0.97F);
                return b.build();
            }));

        // ---------------------------------------------------------------- Trail (crossover)
        Cars.add(CarDef.of("tropa", CarClass.STANDARD).bb("vaz_2121").names("Тропа", "Trail").price(2300)
            .colors(0xE07B1A, 0x2E7D32, 0x1D4FA8, 0xE9E9E0, 0x3A3F45, 0xB02A2A).accent(0x2A2C30).seatColor(0x2E3238)
            .seats4(0.42F, 0.10F, -0.85F, 0.50F, 0.50F).hit(1.84F).perf(1.0F, 1.05F, 1.15F, 60F).wheel(0.38F)
            .cockpit(0x1F2A38, 0xE0A020, 0x56606B, CarDef.HUD_STANDARD)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.32F, 0.80F, 0.80F, 0.30F, 0.82F}, {2.16F, 0.95F, 0.95F, 0.26F, 0.88F}, {1.16F, 1.00F, 1.00F, 0.26F, 1.07F},
                    {-1.98F, 1.00F, 1.00F, 0.26F, 1.08F}, {-2.28F, 0.97F, 0.97F, 0.28F, 1.04F}, {-2.40F, 0.90F, 0.90F, 0.32F, 0.96F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.08F, 0.98F, 0.98F, 1.07F, 1.07F}, {0.30F, 0.98F, 0.91F, 1.07F, 1.78F},
                    {-1.45F, 0.98F, 0.91F, 1.07F, 1.78F}, {-2.12F, 0.98F, 0.96F, 1.06F, 1.06F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(-0.40F, 0.14F).pillar(-1.52F, 0.20F));
                b.wheels(tub, 1.50F, -1.45F, 0.38F, 0.38F, 0.28F, 0.28F, 6, 0.60F);
                // plastic cladding: sills and arch rings
                b.sideDecal(tub, Mat.DKGRAY, -1.05F, 1.06F, 0.26F, 0.40F);
                archRing(b, tub, 1.50F, 0.38F, 0.55F);
                archRing(b, tub, -1.45F, 0.38F, 0.55F);
                // front: trapezoid grille, angled lamps, fog lamps, skid plate
                b.box(-0.36F, 0.36F, 0.50F, 0.72F, 2.30F, 2.35F, Mat.BLACK);
                b.box(-0.30F, 0.30F, 0.60F, 0.63F, 2.35F, 2.37F, Mat.CHROME);
                b.boxS(0.40F, 0.78F, 0.62F, 0.74F, 2.30F, 2.36F, Mat.HEAD);
                b.boxS(0.46F, 0.66F, 0.34F, 0.42F, 2.30F, 2.35F, Mat.AMBER);
                b.box(-0.60F, 0.60F, 0.28F, 0.36F, 2.28F, 2.38F, Mat.SILVER);
                b.box(-0.90F, 0.90F, 0.30F, 0.46F, 2.12F, 2.30F, Mat.DKGRAY);
                // rear: wide tail lamps, plate, skid plate
                b.boxS(0.38F, 0.82F, 0.66F, 0.82F, -2.44F, -2.39F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.52F, 0.60F, -2.44F, -2.39F, Mat.PLATE);
                b.box(-0.62F, 0.62F, 0.34F, 0.42F, -2.46F, -2.38F, Mat.SILVER);
                b.box(-0.92F, 0.92F, 0.32F, 0.48F, -2.42F, -2.26F, Mat.DKGRAY);
                b.boxS(0.99F, 1.12F, 1.06F, 1.16F, 0.72F, 0.90F, Mat.BLACK);
                // roof rails
                b.boxS(0.55F, 0.63F, 1.82F, 1.86F, -1.60F, 0.10F, Mat.SILVER);
                for (float z : new float[]{-1.50F, -0.70F, 0.05F}) b.boxS(0.55F, 0.63F, 1.78F, 1.82F, z - 0.04F, z + 0.04F, Mat.BLACK);
                for (float z : new float[]{0.62F, -0.40F, -1.34F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.40F, 1.06F);
                b.sideDecal(tub, Mat.CHROME, 0.18F, 0.36F, 0.94F, 0.98F);
                b.sideDecal(tub, Mat.CHROME, -0.62F, -0.44F, 0.94F, 0.98F);
                b.interior(new float[][]{{0.42F, 0.10F, 0.50F}, {-0.42F, 0.10F, 0.50F}, {0.42F, -0.85F, 0.50F}, {-0.42F, -0.85F, 0.50F}},
                    1.06F, -2.14F, 0.98F, 0.29F, 1.07F);
                return b.build();
            }));

        // ---------------------------------------------------------------- Caravan (minivan)
        Cars.add(CarDef.of("karavan", CarClass.STANDARD).bb("gaz_3110").names("Караван", "Caravan").price(2100)
            .colors(0x2F6F9F, 0xD9D4C7, 0x7B2D3A, 0x3F7F4F, 0xF1F1EC, 0x6D7178).accent(0xCFD4DA).seatColor(0x7A7468)
            .seats4(0.42F, 0.30F, -0.90F, 0.42F, 0.42F).hit(1.86F).perf(0.96F, 0.95F, 1.2F, 65F)
            .cockpit(0x4A3B2A, 0xB08D57, 0xA89A80, CarDef.HUD_STANDARD)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.25F, 0.80F, 0.80F, 0.20F, 0.74F}, {2.10F, 0.95F, 0.95F, 0.17F, 0.84F}, {1.50F, 0.99F, 0.99F, 0.16F, 0.98F},
                    {-2.28F, 0.99F, 0.99F, 0.16F, 0.98F}, {-2.42F, 0.92F, 0.92F, 0.20F, 0.88F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.46F, 0.97F, 0.97F, 0.98F, 0.98F}, {0.52F, 0.97F, 0.93F, 0.98F, 1.82F},
                    {-2.00F, 0.97F, 0.93F, 0.98F, 1.82F}, {-2.34F, 0.97F, 0.96F, 0.98F, 1.10F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.09F, 0.07F, 0.09F).sill(0.14F).pillar(-0.25F, 0.12F).pillar(-1.65F, 0.14F));
                b.wheels(tub, 1.62F, -1.45F, 0.34F, 0.34F, 0.26F, 0.26F, 5, 0.62F);
                // front: short nose, tall swept lamps, wide grille with chrome bar
                b.box(-0.40F, 0.40F, 0.38F, 0.64F, 2.23F, 2.28F, Mat.BLACK);
                b.box(-0.36F, 0.36F, 0.52F, 0.56F, 2.28F, 2.30F, Mat.CHROME);
                b.boxS(0.42F, 0.80F, 0.56F, 0.78F, 2.23F, 2.29F, Mat.HEAD);
                b.box(-0.26F, 0.26F, 0.26F, 0.36F, 2.23F, 2.30F, Mat.PLATE);
                b.box(-0.84F, 0.84F, 0.17F, 0.30F, 2.20F, 2.30F, Mat.BLACK);
                // rear: tall vertical lamps, plate, bumper
                b.boxS(0.80F, 0.94F, 0.45F, 1.12F, -2.46F, -2.40F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.42F, 0.50F, -2.48F, -2.42F, Mat.PLATE);
                b.box(-0.88F, 0.88F, 0.17F, 0.30F, -2.50F, -2.38F, Mat.BLACK);
                b.boxS(0.99F, 1.14F, 1.00F, 1.12F, 0.92F, 1.08F, Mat.BLACK);
                // roof rails and a shark fin aerial
                b.boxS(0.56F, 0.62F, 1.86F, 1.89F, -1.90F, 0.30F, Mat.SILVER);
                for (float z : new float[]{-1.85F, -0.80F, 0.25F}) b.boxS(0.56F, 0.62F, 1.82F, 1.86F, z - 0.04F, z + 0.04F, Mat.BLACK);
                b.box(-0.04F, 0.04F, 1.82F, 1.90F, -1.60F, -1.40F, Mat.BLACK);
                // doors: front, sliding rear with rail and handle
                for (float z : new float[]{1.00F, -0.25F, -1.60F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.97F);
                b.sideDecal(tub, Mat.CHROME, -1.58F, -0.27F, 0.52F, 0.55F);
                b.sideDecal(tub, Mat.BLACK, -1.58F, -0.27F, 0.94F, 0.96F);
                b.sideDecal(tub, Mat.CHROME, 0.55F, 0.72F, 0.84F, 0.88F);
                b.sideDecal(tub, Mat.CHROME, -0.50F, -0.34F, 0.84F, 0.88F);
                b.interior(new float[][]{{0.42F, 0.30F, 0.42F}, {-0.42F, 0.30F, 0.42F}, {0.42F, -0.90F, 0.42F}, {-0.42F, -0.90F, 0.42F}},
                    1.42F, -2.28F, 0.97F, 0.19F, 0.98F);
                return b.build();
            }));

        // ---------------------------------------------------------------- Sprint (hot hatch)
        Cars.add(CarDef.of("sprint", CarClass.STANDARD).bb("lada_priora").names("Спринт", "Sprint").price(2800)
            .colors(0xD71920, 0xF2C200, 0x1D4FA8, 0xF1F1EC, 0x1A1A1D, 0x7FB2D8).accent(0x111111).seatColor(0x2A2A2E)
            .seats4(0.42F, 0.08F, -0.66F, 0.36F, 0.36F).hit(1.64F).perf(1.12F, 1.2F, 1.0F, 45F).wheel(0.33F)
            .cockpit(0x1A1A1A, 0xC62828, 0x2E2E2E, CarDef.HUD_SPORT)
            .mesh(() -> {
                MeshBuilder b = new MeshBuilder();
                Loft tub = b.loft(new float[][]{
                    {2.08F, 0.80F, 0.80F, 0.17F, 0.56F}, {1.94F, 0.94F, 0.94F, 0.14F, 0.64F}, {1.08F, 0.99F, 0.99F, 0.13F, 0.90F},
                    {-1.90F, 0.99F, 0.99F, 0.13F, 0.92F}, {-2.16F, 0.92F, 0.92F, 0.15F, 0.84F}})
                    .topAt(2, Mat.NONE).done();
                b.cabin(new float[][]{
                    {1.02F, 0.97F, 0.97F, 0.90F, 0.90F}, {0.34F, 0.97F, 0.88F, 0.90F, 1.60F},
                    {-0.90F, 0.97F, 0.88F, 0.90F, 1.60F}, {-1.88F, 0.97F, 0.96F, 0.90F, 0.92F}},
                    new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.06F, 0.08F).pillar(-0.60F, 0.40F));
                b.wheels(tub, 1.33F, -1.22F, 0.33F, 0.33F, 0.28F, 0.28F, 10, 0.70F);
                // nose: low grille, slim lamps, splitter, hood vents
                b.box(-0.62F, 0.62F, 0.24F, 0.44F, 2.06F, 2.11F, Mat.BLACK);
                b.boxS(0.40F, 0.80F, 0.46F, 0.56F, 2.06F, 2.11F, Mat.HEAD);
                b.box(-0.30F, 0.30F, 0.46F, 0.52F, 2.07F, 2.11F, Mat.BLACK);
                b.box(-0.86F, 0.86F, 0.13F, 0.19F, 1.98F, 2.14F, Mat.DKGRAY);
                b.box(-0.24F, 0.24F, 0.22F, 0.26F, 2.07F, 2.13F, Mat.PLATE);
                b.topDecal(tub, Mat.BLACK, 1.72F, 1.34F, 0.18F, 0.55F);
                b.topDecal(tub, Mat.BLACK, 1.72F, 1.34F, -0.55F, -0.18F);
                // tail: slim lamps, diffuser, twin pipes
                b.boxS(0.45F, 0.88F, 0.58F, 0.68F, -2.21F, -2.16F, Mat.TAIL);
                b.box(-0.26F, 0.26F, 0.42F, 0.50F, -2.21F, -2.16F, Mat.PLATE);
                b.box(-0.72F, 0.72F, 0.15F, 0.30F, -2.22F, -2.10F, Mat.BLACK);
                b.cylZ(0.50F, 0.22F, -2.30F, -2.14F, 0.06F, 8, Mat.CHROME, Mat.BLACK);
                b.cylZ(-0.50F, 0.22F, -2.30F, -2.14F, 0.06F, 8, Mat.CHROME, Mat.BLACK);
                // roof edge spoiler with end plates, black sills, small mirrors, door lines
                b.box(-0.82F, 0.82F, 1.57F, 1.62F, -1.12F, -0.84F, Mat.ACCENT);
                b.boxS(0.74F, 0.82F, 1.46F, 1.62F, -1.12F, -0.90F, Mat.ACCENT);
                b.sideDecal(tub, Mat.BLACK, -1.00F, 1.00F, 0.13F, 0.22F);
                b.boxS(0.99F, 1.10F, 0.90F, 0.98F, 0.55F, 0.70F, Mat.BLACK);
                b.sideDecal(tub, Mat.BLACK, 0.60F, 0.62F, 0.22F, 0.90F);
                b.sideDecal(tub, Mat.BLACK, -0.42F, -0.40F, 0.22F, 0.90F);
                b.sideDecal(tub, Mat.CHROME, 0.02F, 0.20F, 0.80F, 0.84F);
                b.interior(new float[][]{{0.42F, 0.08F, 0.36F}, {-0.42F, 0.08F, 0.36F}, {0.42F, -0.66F, 0.36F}, {-0.42F, -0.66F, 0.36F}},
                    0.98F, -1.84F, 0.97F, 0.16F, 0.90F);
                return b.build();
            }));
    }

    /** A dark ring around a wheel arch, drawn under the arch disc (plastic wheel arch trim). */
    private static void archRing(MeshBuilder b, Loft tub, float z, float yc, float rad) {
        int sides = 12;
        for (int sg = 1; sg >= -1; sg -= 2) {
            float[][] ring = new float[sides + 1][];
            for (int i = 0; i <= sides; i++) {
                double a = Math.PI * 2 * i / sides;
                float zz = z + (float) Math.cos(a) * rad, yy = yc + (float) Math.sin(a) * rad;
                float top = tub.yTAt(zz) - 0.05F;
                if (yy > top) yy = top;
                if (yy < tub.yBAt(zz)) yy = tub.yBAt(zz);
                ring[i] = MeshBuilder.p(sg * (tub.xAt(zz, yy) + 0.002F), yy, zz);
            }
            b.poly(Mat.DKGRAY, sg, 0, 0, ring);
        }
    }
}
