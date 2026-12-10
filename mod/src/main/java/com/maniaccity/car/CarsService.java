package com.maniaccity.car;

import static com.maniaccity.car.MeshBuilder.ROOF;
import static com.maniaccity.car.MeshBuilder.SLOPE;

/** Service vehicles: police interceptor, ambulance van, fire engine. Not for sale. */
final class CarsService {
    private CarsService() {}

    static void register() {
        Cars.add(CarDef.of("police", CarClass.SERVICE).item("police_car").names("Полицейская машина", "Police Car").price(1600)
            .colors(0xF2F2F2).accent(0x1D4FA8).seatColor(0x23252A)
            .seats4(0.42F, 0.10F, -0.72F, 0.40F, 0.40F).hit(1.82F).perf(1.25F, 1.35F, 1.3F, 70F)
            .cockpit(0x14181F, 0x1565C0, 0x2A2F38, CarDef.HUD_POLICE)
            .mesh(CarsService::police));
        Cars.add(CarDef.of("ambulance", CarClass.SERVICE).item("ambulance").names("Скорая помощь", "Ambulance").price(2600)
            .colors(0xF4F4F4).accent(0xC62828).seatColor(0x7C8791)
            .seats4(0.42F, 0.20F, -1.20F, 0.40F, 0.40F).hit(2.12F).perf(1.1F, 1.1F, 1.5F, 80F).wheel(0.38F)
            .cockpit(0xD8DCE0, 0xC62828, 0xEDEFF1, CarDef.HUD_AMBULANCE)
            .mesh(CarsService::ambulance));
        Cars.add(CarDef.of("fire_truck", CarClass.SERVICE).item("fire_truck").names("Пожарная машина", "Fire Truck").price(4500)
            .colors(0xC8281E).accent(0xF4F4F4).seatColor(0x3A3A3A)
            .seats4(0.42F, 1.65F, 0.35F, 0.55F, 0.55F).hit(2.56F).perf(0.9F, 0.95F, 2.0F, 160F).wheel(0.50F)
            .cockpit(0x7A1010, 0xFFD600, 0x4A4A4A, CarDef.HUD_FIRE)
            .mesh(CarsService::fireTruck));
    }

    // ------------------------------------------------------------------ police

    private static CarMesh police() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.40F, 0.80F, 0.80F, 0.20F, 0.64F}, {2.25F, 0.94F, 0.94F, 0.17F, 0.72F}, {1.25F, 0.99F, 0.99F, 0.16F, 0.97F},
            {-1.60F, 0.99F, 0.99F, 0.16F, 0.97F}, {-2.30F, 0.96F, 0.96F, 0.17F, 0.95F}, {-2.42F, 0.88F, 0.88F, 0.20F, 0.86F}})
            .topAt(2, Mat.NONE).done();
        b.cabin(new float[][]{
            {1.18F, 0.97F, 0.97F, 0.97F, 0.97F}, {0.38F, 0.97F, 0.91F, 0.97F, 1.64F},
            {-0.95F, 0.97F, 0.91F, 0.97F, 1.64F}, {-1.62F, 0.97F, 0.97F, 0.97F, 0.97F}},
            new MeshBuilder.Cabin(SLOPE, ROOF, SLOPE).rails(0.08F, 0.07F, 0.08F).pillar(-0.32F, 0.13F));
        b.wheels(tub, 1.55F, -1.40F, 0.34F, 0.34F, 0.26F, 0.26F, 5, 0.62F);
        // livery: blue lower body and doors, blue hood panel
        b.sideDecal(tub, Mat.ACCENT, 2.20F, -2.35F, 0.20F, 0.50F);
        b.topDecal(tub, Mat.ACCENT, 2.20F, 1.30F, -0.55F, 0.55F);
        b.sideDecal(tub, Mat.WHITE, 0.70F, -1.35F, 0.50F, 0.54F);
        // face: slit lamps, black mesh grille, push bar
        b.boxS(0.40F, 0.78F, 0.50F, 0.62F, 2.38F, 2.425F, Mat.HEAD);
        b.box(-0.34F, 0.34F, 0.42F, 0.58F, 2.38F, 2.43F, Mat.BLACK);
        b.box(-0.24F, 0.24F, 0.28F, 0.36F, 2.39F, 2.44F, Mat.PLATE);
        b.box(-0.82F, 0.82F, 0.17F, 0.30F, 2.36F, 2.46F, Mat.BLACK);
        b.boxS(0.50F, 0.58F, 0.30F, 0.74F, 2.46F, 2.52F, Mat.BLACK);
        b.box(-0.58F, 0.58F, 0.62F, 0.74F, 2.46F, 2.52F, Mat.BLACK);
        b.boxS(0.62F, 0.84F, 0.40F, 0.48F, 2.37F, 2.42F, Mat.BAR_BLUE);
        // tail
        b.boxS(0.45F, 0.90F, 0.60F, 0.72F, -2.435F, -2.39F, Mat.TAIL);
        b.box(-0.24F, 0.24F, 0.42F, 0.50F, -2.44F, -2.40F, Mat.PLATE);
        b.box(-0.88F, 0.88F, 0.17F, 0.30F, -2.46F, -2.36F, Mat.BLACK);
        b.boxS(0.99F, 1.12F, 0.98F, 1.08F, 0.70F, 0.88F, Mat.BLACK);
        for (float z : new float[]{0.62F, -0.32F, -1.20F}) b.sideDecal(tub, Mat.BLACK, z - 0.008F, z + 0.008F, 0.26F, 0.96F);
        b.sideDecal(tub, Mat.CHROME, 0.18F, 0.34F, 0.84F, 0.88F);
        b.sideDecal(tub, Mat.CHROME, -0.62F, -0.46F, 0.84F, 0.88F);
        // roof light bar: red on the left, blue on the right, flashing while the engine runs
        b.box(-0.66F, 0.66F, 1.64F, 1.70F, -0.14F, 0.20F, Mat.BLACK);
        b.box(0.04F, 0.62F, 1.70F, 1.80F, -0.12F, 0.18F, Mat.BAR_RED);
        b.box(-0.62F, -0.04F, 1.70F, 1.80F, -0.12F, 0.18F, Mat.BAR_BLUE);
        b.box(-0.02F, 0.02F, 1.70F, 1.80F, -0.12F, 0.18F, Mat.BLACK);
        b.box(-0.03F, 0.03F, 1.64F, 1.96F, -0.80F, -0.74F, Mat.BLACK); // antenna
        b.interior(new float[][]{{0.42F, 0.10F, 0.40F}, {-0.42F, 0.10F, 0.40F}, {0.42F, -0.72F, 0.40F}, {-0.42F, -0.72F, 0.40F}},
            1.15F, -1.62F, 0.97F, 0.19F, 0.97F);
        return b.build();
    }

    // ------------------------------------------------------------------ ambulance

    private static CarMesh ambulance() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {2.35F, 0.82F, 0.82F, 0.22F, 0.70F}, {2.22F, 0.97F, 0.97F, 0.18F, 0.78F}, {1.25F, 0.99F, 0.99F, 0.16F, 0.97F},
            {-0.55F, 0.99F, 0.99F, 0.16F, 0.97F}, {-2.70F, 0.99F, 0.99F, 0.16F, 0.97F}})
            .topAt(2, Mat.NONE).done();
        b.cabin(new float[][]{
            {1.20F, 0.97F, 0.97F, 0.97F, 0.97F}, {0.60F, 0.97F, 0.93F, 0.97F, 2.00F}, {-0.55F, 0.97F, 0.93F, 0.97F, 2.00F}},
            new MeshBuilder.Cabin(SLOPE, ROOF).rails(0.08F).slopeSide(0.09F).pillar(-0.30F, 0.10F));
        Loft box = b.loft(new float[][]{{-0.55F, 0.99F, 0.99F, 0.97F, 2.00F}, {-2.70F, 0.99F, 0.99F, 0.97F, 2.00F}}).done();
        b.wheels(tub, 1.45F, -1.55F, 0.38F, 0.38F, 0.28F, 0.28F, 6, 0.60F);
        // livery
        b.sideDecal(tub, Mat.ACCENT, 2.15F, -2.70F, 0.46F, 0.62F);
        b.sideDecal(box, Mat.ACCENT, -0.58F, -2.70F, 1.04F, 1.22F);
        b.sideDecal(box, Mat.DKGLASS, -0.90F, -1.50F, 1.36F, 1.90F);
        b.sideDecal(box, Mat.DKGLASS, -2.05F, -2.50F, 1.60F, 1.90F);
        b.sideDecal(box, Mat.RED, -1.78F, -1.96F, 1.34F, 1.86F); // the cross: bars on both sides
        b.sideDecal(box, Mat.RED, -1.62F, -2.12F, 1.52F, 1.68F);
        b.sideDecal(box, Mat.BLACK, -0.70F, -0.714F, 1.04F, 1.96F);
        b.sideDecal(box, Mat.BLACK, -2.10F, -2.114F, 1.04F, 1.96F);
        // face
        b.boxS(0.45F, 0.84F, 0.50F, 0.64F, 2.33F, 2.375F, Mat.HEAD);
        b.box(-0.38F, 0.38F, 0.42F, 0.60F, 2.33F, 2.38F, Mat.BLACK);
        b.box(-0.24F, 0.24F, 0.28F, 0.36F, 2.34F, 2.39F, Mat.PLATE);
        b.box(-0.92F, 0.92F, 0.18F, 0.32F, 2.30F, 2.42F, Mat.SILVER);
        b.boxS(0.60F, 0.84F, 0.38F, 0.46F, 2.33F, 2.38F, Mat.AMBER);
        // rear: tall light strips, dark windows in the doors, step bumper
        b.boxS(0.82F, 0.97F, 0.70F, 1.50F, -2.715F, -2.69F, Mat.TAIL);
        b.boxS(0.12F, 0.84F, 1.36F, 1.92F, -2.715F, -2.695F, Mat.DKGLASS);
        b.box(-0.01F, 0.01F, 1.04F, 1.96F, -2.72F, -2.695F, Mat.BLACK);
        b.box(-0.22F, 0.22F, 0.52F, 0.60F, -2.72F, -2.69F, Mat.PLATE);
        b.box(-0.98F, 0.98F, 0.18F, 0.34F, -2.80F, -2.64F, Mat.SILVER);
        b.boxS(0.99F, 1.14F, 1.06F, 1.44F, 0.70F, 0.80F, Mat.BLACK);
        b.sideDecal(tub, Mat.BLACK, 0.80F - 0.008F, 0.80F + 0.008F, 0.26F, 0.96F);
        b.sideDecal(tub, Mat.CHROME, 0.30F, 0.50F, 0.84F, 0.88F);
        // roof: blue and red light blocks, siren
        b.box(-0.72F, 0.72F, 2.00F, 2.04F, 0.45F, 0.90F, Mat.BLACK);
        b.box(0.04F, 0.70F, 2.04F, 2.14F, 0.50F, 0.86F, Mat.BAR_RED);
        b.box(-0.70F, -0.04F, 2.04F, 2.14F, 0.50F, 0.86F, Mat.BAR_BLUE);
        b.boxS(0.74F, 0.92F, 2.00F, 2.10F, -2.64F, -2.50F, Mat.BAR_BLUE);
        b.interior(new float[][]{{0.42F, 0.20F, 0.40F}, {-0.42F, 0.20F, 0.40F}}, 1.15F, -0.50F, 0.97F, 0.19F, 0.97F);
        return b.build();
    }

    // ------------------------------------------------------------------ fire truck

    private static CarMesh fireTruck() {
        MeshBuilder b = new MeshBuilder();
        Loft tub = b.loft(new float[][]{
            {3.05F, 0.90F, 0.90F, 0.34F, 0.95F}, {2.90F, 0.99F, 0.99F, 0.30F, 1.00F}, {-0.30F, 0.99F, 0.99F, 0.30F, 1.00F},
            {-3.10F, 0.99F, 0.99F, 0.30F, 1.00F}})
            .topAt(1, Mat.NONE).done();
        b.cabin(new float[][]{
            {2.85F, 0.97F, 0.97F, 1.00F, 1.00F}, {2.60F, 0.97F, 0.94F, 1.00F, 2.35F}, {-0.30F, 0.97F, 0.94F, 1.00F, 2.35F}},
            new MeshBuilder.Cabin(SLOPE, ROOF).rails(0.09F).slopeSide(0.10F).sill(0.14F).pillar(1.00F, 0.16F));
        Loft body = b.loft(new float[][]{{-0.30F, 0.99F, 0.99F, 1.00F, 2.15F}, {-3.10F, 0.99F, 0.99F, 1.00F, 2.15F}}).done();
        b.wheels(tub, 2.10F, -1.90F, 0.50F, 0.50F, 0.34F, 0.34F, 8, 0.58F);
        // white band, rolling shutters and compartment doors
        b.sideDecal(tub, Mat.ACCENT, 2.90F, -3.10F, 0.92F, 1.00F);
        b.sideDecal(body, Mat.ACCENT, -0.30F, -3.10F, 2.06F, 2.15F);
        for (float z : new float[]{-0.60F, -1.35F, -2.10F, -2.85F}) b.sideDecal(body, Mat.BLACK, z - 0.01F, z + 0.01F, 1.04F, 2.02F);
        for (float z : new float[]{-0.98F, -1.72F, -2.47F}) {
            b.sideDecal(body, Mat.SILVER, z - 0.30F, z + 0.30F, 1.20F, 1.92F);
            for (float y = 1.30F; y < 1.90F; y += 0.14F) b.sideDecal(body, Mat.GRAY, z - 0.30F, z + 0.30F, y, y + 0.03F);
        }
        for (float z : new float[]{-0.90F, -1.90F}) b.sideDecal(tub, Mat.SILVER, z - 0.40F, z + 0.40F, 0.40F, 0.86F);
        // front: grille, lamps, big silver bumper
        b.boxS(0.46F, 0.86F, 0.62F, 0.78F, 3.03F, 3.075F, Mat.HEAD);
        b.box(-0.40F, 0.40F, 0.50F, 0.86F, 3.03F, 3.08F, Mat.BLACK);
        b.boxS(0.62F, 0.90F, 0.44F, 0.52F, 3.03F, 3.08F, Mat.AMBER);
        b.box(-0.96F, 0.96F, 0.34F, 0.50F, 2.96F, 3.18F, Mat.SILVER);
        b.box(-0.24F, 0.24F, 0.52F, 0.60F, 3.08F, 3.13F, Mat.PLATE);
        b.boxS(0.99F, 1.14F, 1.20F, 1.80F, 2.50F, 2.60F, Mat.BLACK);
        // rear
        b.boxS(0.82F, 0.96F, 0.60F, 1.00F, -3.115F, -3.09F, Mat.TAIL);
        b.box(-0.96F, 0.96F, 0.34F, 0.50F, -3.26F, -3.10F, Mat.SILVER);
        b.box(-0.22F, 0.22F, 0.56F, 0.64F, -3.12F, -3.09F, Mat.PLATE);
        // roof: ladder with rungs, light bar
        b.boxS(0.22F, 0.30F, 2.40F, 2.50F, -3.00F, 2.20F, Mat.SILVER);
        for (float z = -2.90F; z < 2.15F; z += 0.34F) b.box(-0.22F, 0.22F, 2.42F, 2.47F, z, z + 0.06F, Mat.SILVER);
        b.box(-0.80F, 0.80F, 2.35F, 2.41F, 2.25F, 2.65F, Mat.BLACK);
        b.box(0.04F, 0.78F, 2.41F, 2.52F, 2.28F, 2.62F, Mat.BAR_RED);
        b.box(-0.78F, -0.04F, 2.41F, 2.52F, 2.28F, 2.62F, Mat.BAR_BLUE);
        b.interior(new float[][]{{0.42F, 1.65F, 0.55F}, {-0.42F, 1.65F, 0.55F}, {0.42F, 0.35F, 0.55F}, {-0.42F, 0.35F, 0.55F}},
            2.82F, -0.25F, 0.97F, 0.34F, 1.00F);
        return b.build();
    }
}
