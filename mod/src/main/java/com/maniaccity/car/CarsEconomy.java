package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;

/** Economy class: cheap, slow and thirsty-free. Five different shapes: old box, micro car, hatchback, notchback, pickup. */
final class CarsEconomy {
    private CarsEconomy() {}

    static void registerScrap() {
        Cars.add(CarDef.of(Cars.SCRAP, CarClass.ECONOMY).bb("realistic_junker").names("Дедова развалюха", "Grandpa's Scrap Buggy").price(45)
            .colors(0x875438, 0x707756, 0x826C56).accent(0x697981).seatColor(0x554636)
            .seats2(.41F, .08F, .28F).hit(1.86F).perf(.56F, .71F, 1.1F, 23F).limit(90).wheel(.325F)
            .cockpit(0x373632, 0xCE9968, 0x766852, CarDef.HUD_CLASSIC).mesh(CarsEconomy::junkerHull));
    }

    /** Collision and passenger-fit proxy. The visible body and wheels come from the authored asset. */
    private static CarMesh junkerHull() {
        MeshBuilder b = new MeshBuilder();
        b.loft(new float[][]{{2.18F,.84F,.84F,.22F,.81F},{.77F,.88F,.86F,.22F,.90F},
            {-1.4F,.87F,.85F,.22F,.90F},{-2.18F,.86F,.84F,.27F,.81F}}).done();
        b.loft(new float[][]{{.78F,.85F,.74F,.49F,.92F},{.43F,.86F,.75F,.48F,1.47F},
            {-1.04F,.85F,.74F,.48F,1.47F},{-1.39F,.83F,.73F,.49F,.94F}}).done();
        return b.build();
    }

    static void register() {
        Cars.add(CarDef.of("tarantas", CarClass.ECONOMY).bb("zaz_968m").names("Тарантас", "Tarantas").price(420)
            .colors(0xD2C6A0, 0x9DB89A, 0x8FA9C4, 0xE8E6DC, 0x7A5A3C, 0xC9A63A).accent(0x2A2C30).seatColor(0x6B5B3E)
            .seats4(0.42F, 0.12F, -0.80F, 0.40F, 0.40F).hit(1.62F).perf(0.80F, 0.85F, 0.9F, 38F).wheel(0.31F)
            .cockpit(0x4A3B2A, 0xB08D57, 0xA89A80, CarDef.HUD_CLASSIC)
            .mesh(CarsEconomy::tarantas));
        Cars.add(CarDef.of("pchelka", CarClass.ECONOMY).bb("vaz_1111").names("Пчёлка", "Bee").price(350)
            .colors(0xF2C200, 0xEE7A10, 0x7DC83A, 0x3FA9F5, 0xFF5FA2, 0xE03030).accent(0xF4F4F4).seatColor(0x8A8F96)
            .seats2(0.40F, 0.05F, 0.42F).hit(1.68F).perf(0.72F, 0.75F, 0.6F, 28F).wheel(0.30F)
            .cockpit(0x3A3A40, 0xF2C200, 0xCFCFCF, CarDef.HUD_STANDARD)
            .mesh(CarsEconomy::pchelka));
        Cars.add(CarDef.of("rassvet", CarClass.ECONOMY).bb("vaz_2101").names("Рассвет", "Dawn").price(680)
            .colors(0xD9462B, 0xB5BBC2, 0xEFEFEF, 0x3A3D42, 0x4A78B0, 0x6E7F4A).accent(0x2A2C30).seatColor(0x303036)
            .seats4(0.42F, 0.10F, -0.88F, 0.40F, 0.40F).hit(1.66F).perf(0.88F, 0.92F, 0.8F, 42F).wheel(0.32F)
            .cockpit(0x1F2A38, 0x1565C0, 0x56606B, CarDef.HUD_STANDARD)
            .mesh(CarsEconomy::rassvet));
        Cars.add(CarDef.of("skif", CarClass.ECONOMY).bb("vaz_2107").names("Скиф", "Skiff").price(820)
            .colors(0x8E1B24, 0xC9B48A, 0x9FB2C8, 0x1E1F22, 0x2F5A3A, 0xE8E8E8).accent(0x1A1C1F).seatColor(0x8A7A5F)
            .seats4(0.42F, 0.10F, -0.75F, 0.40F, 0.40F).hit(1.64F).perf(0.90F, 0.95F, 0.85F, 45F).wheel(0.33F)
            .cockpit(0x2F3238, 0xCFCFCF, 0x7A7F86, CarDef.HUD_STANDARD)
            .mesh(CarsEconomy::skif));
        Cars.add(CarDef.of("rabotyaga", CarClass.ECONOMY).bb("vaz_2121").names("Работяга", "Workhorse").price(950)
            .colors(0xE2B007, 0xE06A10, 0xE8E8E8, 0x5B6B3A, 0x6FA0C8, 0xB3261E).accent(0x2A2C30).seatColor(0x4A4A4A)
            .seats2(0.42F, 0.05F, 0.42F).hit(1.66F).perf(0.84F, 0.90F, 1.0F, 55F).wheel(0.36F)
            .cockpit(0x2A2A2A, 0xFFC107, 0x6B6B6B, CarDef.HUD_TRUCK)
            .mesh(CarsEconomy::rabotyaga));
    }

    private static void doorLines(MeshBuilder b, Loft tub, float lo, float hi, float... zs) {
        for (float z : zs) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, lo, hi);
    }

    // ------------------------------------------------------------------ tarantas: the old box

    private static CarMesh tarantas() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.22F, 0.88F, 0.88F, 0.20F, 0.74F}, {2.12F, 0.95F, 0.95F, 0.17F, 0.78F}, {1.02F, 0.95F, 0.95F, 0.16F, 0.93F},
            {-1.36F, 0.95F, 0.95F, 0.16F, 0.94F}, {-2.12F, 0.95F, 0.95F, 0.17F, 0.90F}, {-2.22F, 0.88F, 0.88F, 0.20F, 0.80F}})
            .topAt(2, Mat.NONE).done();
        b.cabin(new float[][]{
            {1.00F, 0.95F, 0.95F, 0.94F, 0.94F}, {0.42F, 0.95F, 0.90F, 0.94F, 1.62F},
            {-1.12F, 0.95F, 0.90F, 0.94F, 1.62F}, {-1.36F, 0.95F, 0.95F, 0.94F, 0.94F}},
            new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.06F).slopeSide(0.06F).sill(0.10F).pillar(-0.36F, 0.09F));
        b.wheels(tub, 1.38F, -1.30F, 0.31F, 0.31F, 0.24F, 0.24F, 4, 0.60F);
        // face: flat grille between two rectangular lamps, small dark bumper
        b.boxS(0.46F, 0.84F, 0.54F, 0.70F, 2.20F, 2.255F, Mat.HEAD);
        b.box(-0.42F, 0.42F, 0.52F, 0.70F, 2.20F, 2.26F, Mat.BLACK);
        b.box(-0.44F, 0.44F, 0.70F, 0.725F, 2.20F, 2.265F, Mat.CHROME);
        b.boxS(0.50F, 0.84F, 0.44F, 0.50F, 2.20F, 2.25F, Mat.AMBER);
        b.box(-0.90F, 0.90F, 0.20F, 0.31F, 2.16F, 2.28F, Mat.DKGRAY);
        b.box(-0.24F, 0.24F, 0.33F, 0.41F, 2.22F, 2.27F, Mat.PLATE);
        b.boxS(0.50F, 0.86F, 0.62F, 0.76F, -2.265F, -2.215F, Mat.TAIL);
        b.box(-0.24F, 0.24F, 0.40F, 0.48F, -2.27F, -2.22F, Mat.PLATE);
        b.box(-0.90F, 0.90F, 0.20F, 0.31F, -2.28F, -2.16F, Mat.DKGRAY);
        b.boxS(0.95F, 1.07F, 0.96F, 1.04F, 0.62F, 0.78F, Mat.BLACK);
        doorLines(b, tub, 0.26F, 0.93F, 0.74F, -0.36F, -1.24F);
        b.sideDecal(tub, Mat.CHROME, 0.10F, 0.28F, 0.82F, 0.86F);
        b.sideDecal(tub, Mat.CHROME, -0.62F, -0.44F, 0.82F, 0.86F);
        b.sideDecal(tub, Mat.ACCENT, -1.00F, 1.00F, 0.17F, 0.26F);
        b.box(0.84F, 0.88F, 0.94F, 1.20F, 0.82F, 0.86F, Mat.BLACK); // antenna on the front wing
        b.interior(new float[][]{{0.42F, 0.12F, 0.40F}, {-0.42F, 0.12F, 0.40F}, {0.42F, -0.80F, 0.40F}, {-0.42F, -0.80F, 0.40F}},
            1.00F, -1.36F, 0.95F, 0.19F, 0.94F);
        return b.build();
    }

    // ------------------------------------------------------------------ pchelka: the egg

    private static CarMesh pchelka() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {1.75F, 0.80F, 0.80F, 0.20F, 0.62F}, {1.62F, 0.93F, 0.93F, 0.17F, 0.70F}, {1.02F, 0.96F, 0.96F, 0.16F, 0.90F},
            {-1.38F, 0.96F, 0.96F, 0.16F, 0.90F}, {-1.62F, 0.93F, 0.93F, 0.17F, 0.80F}, {-1.75F, 0.84F, 0.84F, 0.20F, 0.72F}})
            .topAt(2, Mat.NONE).done();
        Loft cab = b.cabin(new float[][]{
            {1.02F, 0.96F, 0.96F, 0.90F, 0.90F}, {0.62F, 0.96F, 0.88F, 0.90F, 1.46F}, {0.22F, 0.96F, 0.84F, 0.90F, 1.68F},
            {-0.50F, 0.96F, 0.84F, 0.90F, 1.68F}, {-1.00F, 0.96F, 0.88F, 0.90F, 1.46F}, {-1.38F, 0.96F, 0.96F, 0.90F, 0.90F}},
            new MeshBuilder.Cabin(SLOPE, SLOPE, ROOF, SLOPE, SLOPE).rails(0.07F).slopeSide(0.10F).sill(0.10F).pillar(-0.62F, 0.14F));
        b.topDecal(cab, Mat.ACCENT, -0.47F, 0.19F, -0.80F, 0.80F);
        b.wheels(tub, 1.15F, -1.12F, 0.30F, 0.30F, 0.22F, 0.22F, 6, 0.58F);
        b.discZ(0.56F, 0.46F, 1.757F, 0.17F, 10, Mat.BLACK, 1);
        b.discZ(-0.56F, 0.46F, 1.757F, 0.17F, 10, Mat.BLACK, 1);
        b.discZ(0.56F, 0.46F, 1.763F, 0.14F, 10, Mat.HEAD, 1);
        b.discZ(-0.56F, 0.46F, 1.763F, 0.14F, 10, Mat.HEAD, 1);
        b.box(-0.22F, 0.22F, 0.42F, 0.54F, 1.745F, 1.775F, Mat.BLACK);
        b.box(-0.20F, 0.20F, 0.28F, 0.37F, 1.745F, 1.78F, Mat.PLATE);
        b.box(-0.86F, 0.86F, 0.18F, 0.27F, 1.68F, 1.80F, Mat.ACCENT);
        b.discZ(0.62F, 0.58F, -1.763F, 0.11F, 10, Mat.TAIL, -1);
        b.discZ(-0.62F, 0.58F, -1.763F, 0.11F, 10, Mat.TAIL, -1);
        b.box(-0.20F, 0.20F, 0.34F, 0.42F, -1.78F, -1.74F, Mat.PLATE);
        b.box(-0.86F, 0.86F, 0.18F, 0.27F, -1.80F, -1.70F, Mat.ACCENT);
        b.boxS(0.96F, 1.08F, 0.88F, 0.97F, 0.64F, 0.76F, Mat.ACCENT);
        doorLines(b, tub, 0.26F, 0.89F, 0.80F, -0.56F);
        b.sideDecal(tub, Mat.CHROME, 0.14F, 0.32F, 0.80F, 0.84F);
        b.interior(new float[][]{{0.40F, 0.05F, 0.42F}, {-0.40F, 0.05F, 0.42F}}, 1.02F, -1.38F, 0.96F, 0.19F, 0.90F);
        return b.build();
    }

    // ------------------------------------------------------------------ rassvet: the hatchback

    private static CarMesh rassvet() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.05F, 0.80F, 0.80F, 0.22F, 0.62F}, {1.92F, 0.92F, 0.92F, 0.17F, 0.72F}, {1.10F, 0.97F, 0.97F, 0.16F, 0.94F},
            {-1.94F, 0.97F, 0.97F, 0.16F, 0.95F}, {-2.04F, 0.90F, 0.90F, 0.22F, 0.88F}})
            .topAt(2, Mat.NONE).done();
        b.cabin(new float[][]{
            {1.06F, 0.97F, 0.97F, 0.95F, 0.95F}, {0.38F, 0.97F, 0.91F, 0.95F, 1.66F},
            {-1.62F, 0.97F, 0.90F, 0.95F, 1.60F}, {-1.96F, 0.97F, 0.97F, 0.95F, 0.95F}},
            new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.07F, 0.09F).slopeSide(0.07F).sill(0.11F)
                .pillar(-0.40F, 0.12F).pillar(-1.30F, 0.12F));
        b.wheels(tub, 1.42F, -1.30F, 0.32F, 0.32F, 0.24F, 0.24F, 5, 0.62F);
        b.boxS(0.40F, 0.80F, 0.54F, 0.68F, 2.03F, 2.07F, Mat.HEAD);
        b.boxS(0.40F, 0.80F, 0.46F, 0.52F, 2.03F, 2.07F, Mat.AMBER);
        b.box(-0.38F, 0.38F, 0.38F, 0.52F, 2.035F, 2.075F, Mat.BLACK);
        b.box(-0.40F, 0.40F, 0.62F, 0.68F, 2.03F, 2.08F, Mat.ACCENT);
        b.box(-0.24F, 0.24F, 0.26F, 0.34F, 2.04F, 2.09F, Mat.PLATE);
        b.box(-0.90F, 0.90F, 0.20F, 0.32F, 1.92F, 2.09F, Mat.ACCENT);
        b.boxS(0.62F, 0.89F, 0.52F, 0.86F, -2.07F, -2.04F, Mat.TAIL);
        b.box(-0.24F, 0.24F, 0.36F, 0.44F, -2.07F, -2.04F, Mat.PLATE);
        b.box(-0.92F, 0.92F, 0.20F, 0.34F, -2.10F, -1.94F, Mat.ACCENT);
        b.boxS(0.97F, 1.09F, 0.96F, 1.04F, 0.62F, 0.78F, Mat.ACCENT);
        doorLines(b, tub, 0.26F, 0.94F, 0.70F, -0.40F, -1.30F);
        b.sideDecal(tub, Mat.BLACK, 0.12F, 0.30F, 0.84F, 0.88F);
        b.sideDecal(tub, Mat.BLACK, -0.62F, -0.44F, 0.84F, 0.88F);
        b.box(-0.18F, 0.18F, 1.60F, 1.64F, -1.96F, -1.88F, Mat.BLACK); // wiper at the top of the tailgate glass
        b.interior(new float[][]{{0.42F, 0.10F, 0.40F}, {-0.42F, 0.10F, 0.40F}, {0.42F, -0.88F, 0.40F}, {-0.42F, -0.88F, 0.40F}},
            1.06F, -1.96F, 0.97F, 0.19F, 0.95F);
        return b.build();
    }

    // ------------------------------------------------------------------ skif: the rounded notchback

    private static CarMesh skif() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.36F, 0.70F, 0.70F, 0.24F, 0.56F}, {2.28F, 0.82F, 0.82F, 0.20F, 0.62F}, {2.12F, 0.92F, 0.92F, 0.17F, 0.70F},
            {1.15F, 0.97F, 0.95F, 0.16F, 0.93F}, {-1.70F, 0.97F, 0.95F, 0.16F, 0.95F}, {-2.15F, 0.94F, 0.92F, 0.17F, 0.93F},
            {-2.28F, 0.86F, 0.84F, 0.19F, 0.88F}, {-2.36F, 0.76F, 0.74F, 0.22F, 0.78F}})
            .topAt(3, Mat.NONE).done();
        b.cabin(new float[][]{
            {1.10F, 0.96F, 0.96F, 0.94F, 0.94F}, {0.36F, 0.96F, 0.89F, 0.94F, 1.64F},
            {-1.10F, 0.96F, 0.88F, 0.94F, 1.60F}, {-1.72F, 0.96F, 0.96F, 0.94F, 0.94F}},
            new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.06F, 0.08F).slopeSide(0.075F).sill(0.11F).pillar(-0.38F, 0.12F));
        b.wheels(tub, 1.52F, -1.38F, 0.33F, 0.33F, 0.25F, 0.25F, 5, 0.60F);
        for (int s = 1; s >= -1; s -= 2) {
            b.discZ(s * 0.50F, 0.42F, 2.366F, 0.16F, 10, Mat.BLACK, 1);
            b.discZ(s * 0.50F, 0.42F, 2.372F, 0.13F, 10, Mat.HEAD, 1);
        }
        b.box(-0.27F, 0.27F, 0.32F, 0.50F, 2.35F, 2.375F, Mat.BLACK);
        b.box(-0.29F, 0.29F, 0.50F, 0.53F, 2.35F, 2.38F, Mat.CHROME);
        b.box(-0.22F, 0.22F, 0.25F, 0.31F, 2.35F, 2.385F, Mat.PLATE);
        b.box(-0.78F, 0.78F, 0.20F, 0.26F, 2.30F, 2.385F, Mat.ACCENT);
        b.boxS(0.40F, 0.74F, 0.58F, 0.72F, -2.385F, -2.355F, Mat.TAIL);
        b.box(-0.22F, 0.22F, 0.34F, 0.42F, -2.385F, -2.355F, Mat.PLATE);
        b.box(-0.80F, 0.80F, 0.20F, 0.28F, -2.385F, -2.30F, Mat.ACCENT);
        b.boxS(0.96F, 1.08F, 0.96F, 1.04F, 0.64F, 0.78F, Mat.BLACK);
        doorLines(b, tub, 0.26F, 0.94F, 0.66F, -0.38F, -1.34F);
        b.sideDecal(tub, Mat.BLACK, 0.08F, 0.26F, 0.84F, 0.88F);
        b.sideDecal(tub, Mat.BLACK, -0.60F, -0.42F, 0.84F, 0.88F);
        b.box(-0.30F, 0.30F, 0.955F, 0.985F, -2.18F, -1.98F, Mat.ACCENT); // boot lid spoiler lip
        b.interior(new float[][]{{0.42F, 0.10F, 0.40F}, {-0.42F, 0.10F, 0.40F}, {0.42F, -0.75F, 0.40F}, {-0.42F, -0.75F, 0.40F}},
            1.10F, -1.72F, 0.96F, 0.19F, 0.94F);
        return b.build();
    }

    // ------------------------------------------------------------------ rabotyaga: the small pickup

    private static CarMesh rabotyaga() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.18F, 0.86F, 0.86F, 0.22F, 0.72F}, {2.08F, 0.95F, 0.95F, 0.18F, 0.76F}, {0.95F, 0.97F, 0.97F, 0.16F, 0.95F},
            {-0.62F, 0.97F, 0.97F, 0.16F, 0.95F}, {-0.66F, 0.97F, 0.97F, 0.16F, 0.54F}, {-2.32F, 0.97F, 0.97F, 0.16F, 0.54F}})
            .topAt(2, Mat.NONE).topAt(4, Mat.DKGRAY).done();
        b.cabin(new float[][]{
            {0.95F, 0.96F, 0.96F, 0.95F, 0.95F}, {0.36F, 0.96F, 0.90F, 0.95F, 1.66F},
            {-0.42F, 0.96F, 0.90F, 0.95F, 1.66F}, {-0.62F, 0.96F, 0.94F, 0.95F, 1.10F}},
            new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.07F, 0.06F, 0.12F).slopeSide(0.12F).sill(0.10F));
        b.wheels(tub, 1.45F, -1.40F, 0.36F, 0.36F, 0.26F, 0.26F, 6, 0.60F);
        // open bed: side walls, headboard, tailgate, wheel boxes
        b.boxS(0.88F, 0.98F, 0.54F, 0.96F, -2.32F, -0.66F, Mat.PAINT);
        b.box(-0.90F, 0.90F, 0.54F, 1.02F, -0.76F, -0.66F, Mat.PAINT);
        b.box(-0.98F, 0.98F, 0.54F, 0.96F, -2.33F, -2.25F, Mat.PAINT);
        b.boxS(0.60F, 0.88F, 0.54F, 0.78F, -1.82F, -0.98F, Mat.PAINT);
        b.boxS(0.76F, 0.84F, 0.96F, 1.52F, -0.80F, -0.74F, Mat.DKGRAY); // headache rack behind the cab
        b.box(-0.84F, 0.84F, 1.46F, 1.52F, -0.80F, -0.74F, Mat.DKGRAY);
        // face
        b.boxS(0.45F, 0.82F, 0.50F, 0.66F, 2.16F, 2.205F, Mat.HEAD);
        b.box(-0.40F, 0.40F, 0.40F, 0.64F, 2.16F, 2.20F, Mat.BLACK);
        b.box(-0.42F, 0.42F, 0.64F, 0.67F, 2.16F, 2.205F, Mat.ACCENT);
        b.box(-0.92F, 0.92F, 0.20F, 0.34F, 2.08F, 2.24F, Mat.DKGRAY);
        b.box(-0.24F, 0.24F, 0.34F, 0.40F, 2.17F, 2.22F, Mat.PLATE);
        b.boxS(0.80F, 0.95F, 0.58F, 0.82F, -2.35F, -2.325F, Mat.TAIL);
        b.box(-0.98F, 0.98F, 0.20F, 0.32F, -2.44F, -2.30F, Mat.DKGRAY);
        b.box(-0.20F, 0.20F, 0.36F, 0.44F, -2.34F, -2.31F, Mat.PLATE);
        b.boxS(0.96F, 1.12F, 0.98F, 1.16F, 0.62F, 0.70F, Mat.BLACK);
        b.sideDecal(tub, Mat.BLACK, 0.58F - 0.008F, 0.58F + 0.008F, 0.26F, 0.93F);
        b.sideDecal(tub, Mat.BLACK, -0.58F - 0.008F, -0.58F + 0.008F, 0.26F, 0.93F);
        b.sideDecal(tub, Mat.DKGRAY, 0.10F, 0.28F, 0.82F, 0.86F);
        b.interior(new float[][]{{0.42F, 0.05F, 0.42F}, {-0.42F, 0.05F, 0.42F}}, 0.95F, -0.62F, 0.96F, 0.19F, 0.95F);
        return b.build();
    }
}
