package com.maniaccity.world;

import com.maniaccity.data.CityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing surface for one chunk of a city. Coordinates are relative to the city: x/z from the city origin,
 * y from the first air block above the ground (so y = -1 is the ground surface). Writes outside the chunk clip are dropped,
 * which lets every chunk run the same deterministic build code.
 */
public final class Canvas {
    // A construction plan writes both halves of plants, doors, beds and furniture itself.
    // Updating neighbours between those writes breaks unsupported blocks into item entities.
    public static final int WRITE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    public final WorldGenLevel level;
    public final BoundingBox clip;
    public final CityInfo info;
    private final int ox, oy, oz;
    private final BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
    /** Era and wealth of the city; null = plain modern. A plot outside the core sets its own wealth. */
    public CityProfile profile;
    public int wealthOverride = -1;
    public record BlockEdit(BlockPos pos, BlockState state) {}

    /** When true, set()/fill() record edits instead of writing directly to the level (for block-by-block building). */
    public boolean recordMode;
    private final java.util.Map<BlockPos, BlockState> recorded = new java.util.LinkedHashMap<>();
    BlockState planned(BlockPos p) { return recorded.getOrDefault(p, air()); }

    public List<BlockEdit> recordedEdits() {
        List<BlockEdit> out = new ArrayList<>(recorded.size());
        recorded.forEach((p, s) -> out.add(new BlockEdit(p, s)));
        out.sort((a, b) -> {
            int dy = Integer.compare(a.pos().getY(), b.pos().getY());
            if (dy != 0) return dy;
            boolean sa = a.state().isSolidRender(level, a.pos());
            boolean sb = b.state().isSolidRender(level, b.pos());
            if (sa != sb) return sa ? -1 : 1;
            int dx = Integer.compare(a.pos().getX(), b.pos().getX());
            return dx != 0 ? dx : Integer.compare(a.pos().getZ(), b.pos().getZ());
        });
        return out;
    }

    /** Panes, bars, fences and walls placed so far: their connections are fixed in flush(). */
    private final List<BlockPos> pending = new ArrayList<>();
    private final List<BlockPos> plants = new ArrayList<>();

    private static boolean connectable(BlockState s) {
        Block b = s.getBlock();
        return b instanceof IronBarsBlock || b instanceof FenceBlock || b instanceof WallBlock;
    }

    private void track(BlockState s, BlockPos p) {
        if (connectable(s)) pending.add(p.immutable());
        else if (s.getBlock() instanceof net.minecraft.world.level.block.BushBlock) plants.add(p.immutable());
    }

    /**
     * Blocks written without neighbour updates keep their default shape: glass panes stand as lonely sticks. Like vanilla
     * structures, recompute the connections of every pane, bar, fence and wall once the drawing is done.
     */
    public void flush() {
        for (BlockPos p : plants) {
            BlockState s=level.getBlockState(p);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BushBlock && !s.canSurvive(level,p))
                level.setBlock(p,air(),WRITE_FLAGS);
        }
        plants.clear();
        for (BlockPos p : pending) {
            BlockState st = level.getBlockState(p);
            if (!connectable(st)) continue;
            BlockState n = Block.updateFromNeighbourShapes(st, level, p);
            if (n != st) level.setBlock(p, n, WRITE_FLAGS);
        }
        pending.clear();
        // connections across the chunk border: a pane of the neighbouring chunk, drawn earlier, has to learn about ours
        // (only for the one-chunk slices of the city generator; plots and roads draw into one big clip)
        if (clip.getXSpan() > 17 || clip.getZSpan() > 17) return;
        int y0 = Math.max(clip.minY(), oy - 4), y1 = Math.min(clip.maxY(), oy + 128);
        for (int y = y0; y <= y1; y++) {
            for (int x = clip.minX(); x <= clip.maxX(); x++) {
                edge(x, y, clip.minZ() - 1);
                edge(x, y, clip.maxZ() + 1);
            }
            for (int z = clip.minZ(); z <= clip.maxZ(); z++) {
                edge(clip.minX() - 1, y, z);
                edge(clip.maxX() + 1, y, z);
            }
        }
    }

    private void edge(int x, int y, int z) {
        BlockPos p = new BlockPos(x, y, z);
        BlockState st = level.getBlockState(p);
        if (!connectable(st)) return;
        BlockState n = Block.updateFromNeighbourShapes(st, level, p);
        if (n != st) level.setBlock(p, n, WRITE_FLAGS);
    }

    public Canvas(WorldGenLevel level, BoundingBox clip, CityInfo info) {
        this.level = level;
        this.clip = clip;
        this.info = info;
        this.ox = info.ox();
        this.oy = info.gy();
        this.oz = info.oz();
        this.profile = CityProfile.of(info);
    }

    /** Wealth of the district at a canvas position: 0 slum, 1 ordinary, 2 rich. */
    public int wealthAt(int x, int z) {
        if (wealthOverride >= 0) return wealthOverride;
        if (profile == null) return 1;
        return profile.lotWealth(Math.floorDiv(x, CityLayout.PITCH), Math.floorDiv(z, CityLayout.PITCH));
    }

    public boolean inClip(int x, int y, int z) {
        int ax = ox + x, ay = oy + y, az = oz + z;
        return clip.isInside(ax, ay, az) && ay >= level.getMinBuildHeight() && ay < level.getMaxBuildHeight();
    }

    public void set(int x, int y, int z, BlockState s) {
        if (!inClip(x, y, z)) return;
        BlockState ns = CityPalette.apply(this, x, y, z, s);
        if (recordMode) {
            recorded.put(new BlockPos(ox + x, oy + y, oz + z), ns);
            return;
        }
        level.setBlock(mp.set(ox + x, oy + y, oz + z), ns, WRITE_FLAGS);
        track(ns, mp);
    }

    public void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
    }

    /** Seed only a newly generated drawer. Repeated visits never refill it or change a player's storage. */
    public void cashChest(int x,int y,int z,BlockState chest) {
        if (!inClip(x,y,z)) return;
        boolean fresh=!recordMode && !get(x,y,z).is(chest.getBlock());
        set(x,y,z,chest);
        if (fresh && level.getBlockEntity(new BlockPos(ox+x,oy+y,oz+z))
                instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity box) {
            box.setLootTable(new net.minecraft.resources.ResourceLocation("maniaccity","chests/pocket_money"),
                info.seed() ^ new BlockPos(ox+x,oy+y,oz+z).asLong());
        }
    }

    public BlockState get(int x, int y, int z) {
        return level.getBlockState(mp.set(ox + x, oy + y, oz + z));
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
        int lx = Math.max(Math.min(x1, x2), clip.minX() - ox), hx = Math.min(Math.max(x1, x2), clip.maxX() - ox);
        int ly = Math.max(Math.min(y1, y2), Math.max(clip.minY(), level.getMinBuildHeight()) - oy),
            hy = Math.min(Math.max(y1, y2), Math.min(clip.maxY(), level.getMaxBuildHeight() - 1) - oy);
        int lz = Math.max(Math.min(z1, z2), clip.minZ() - oz), hz = Math.min(Math.max(z1, z2), clip.maxZ() - oz);
        if (lx > hx || ly > hy || lz > hz) return;
        if (!recordMode && s.isAir() && hy - ly >= 16) {
            var height = level instanceof net.minecraft.server.level.ServerLevel
                ? net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE
                : net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG;
            for (int x = lx; x <= hx; x++) for (int z = lz; z <= hz; z++) {
                int top = Math.min(hy, level.getHeight(height, ox + x, oz + z) - oy);
                for (int y = ly; y <= top; y++) {
                    mp.set(ox+x, oy+y, oz+z);
                    if (!level.getBlockState(mp).isAir()) level.setBlock(mp, s, WRITE_FLAGS);
                }
            }
            return;
        }
        for (int x = lx; x <= hx; x++)
            for (int y = ly; y <= hy; y++)
                for (int z = lz; z <= hz; z++) {
                    BlockState ns = CityPalette.apply(this, x, y, z, s);
                    if (recordMode) {
                        recorded.put(new BlockPos(ox + x, oy + y, oz + z), ns);
                        continue;
                    }
                    level.setBlock(mp.set(ox + x, oy + y, oz + z), ns, WRITE_FLAGS);
                    track(ns, mp);
                }
    }

    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        fill(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    /** Solid walls on the four sides, empty inside, no floor/roof. */
    public void walls(int x1, int y1, int z1, int x2, int y2, int z2, BlockState wall) {
        fill(x1, y1, z1, x2, y2, z1, wall);
        fill(x1, y1, z2, x2, y2, z2, wall);
        fill(x1, y1, z1, x1, y2, z2, wall);
        fill(x2, y1, z1, x2, y2, z2, wall);
    }

    public void walls(int x1, int y1, int z1, int x2, int y2, int z2, Block wall) {
        walls(x1, y1, z1, x2, y2, z2, wall.defaultBlockState());
    }

    /** Wooden-style door at (x,y,z) (bottom half). */
    public void door(int x, int y, int z, Direction facing, Block door, boolean open) {
        BlockState low = door.defaultBlockState().setValue(DoorBlock.FACING, facing)
            .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, open)
            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        set(x, y, z, low);
        set(x, y + 1, z, low.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Foot and head can belong to different chunk slices. */
    public void bed(int x, int y, int z, Direction head, Block color) {
        var state = color.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, head);
        var part = net.minecraft.world.level.block.BedBlock.PART;
        set(x, y, z, state.setValue(part, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
        set(x + head.getStepX(), y, z + head.getStepZ(), state.setValue(part, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
    }

    /** A two-block cash machine; its screen faces {@code facing}. */
    public void atm(int x, int y, int z, Direction facing) {
        var low = com.maniaccity.registry.ModBlocks.ATM.get().defaultBlockState()
            .setValue(com.maniaccity.block.DoubleAtmBlock.FACING, facing);
        set(x, y, z, low);
        set(x, y + 1, z, low.setValue(com.maniaccity.block.DoubleAtmBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Deterministic pseudo random 0..1 from a position and salt (independent of chunk order). */
    public double rnd(int x, int z, int salt) {
        long h = info.seed() * 0x9E3779B97F4A7C15L + x * 341873128712L + z * 132897987541L + salt * 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 31);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 29);
        return ((h >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
    }

    public static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }
}
