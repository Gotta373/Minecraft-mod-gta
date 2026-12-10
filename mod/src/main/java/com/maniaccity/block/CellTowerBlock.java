package com.maniaccity.block;

import com.maniaccity.data.PlayerData;
import com.maniaccity.phone.Coverage;
import com.maniaccity.util.Levels;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A steel lattice mast. A player-placed one gives phone signal around it (see {@link Coverage}); the city's own masts
 * on the tower blocks are made of the same blocks but come from the city layout. Climbable like a ladder.
 */
public class CellTowerBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 16.0D, 13.0D);

    public CellTowerBlock() {
        super(BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel sl && !old.is(this)) {
            PlayerData pd = PlayerData.get(sl.getServer());
            if (!Coverage.isRegistered(pd, Levels.dimOf(sl), pos)) Coverage.register(pd, Levels.dimOf(sl), pos, 1);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (level instanceof ServerLevel sl && !now.is(this)) {
            PlayerData pd = PlayerData.get(sl.getServer());
            String plain = Coverage.key(Levels.dimOf(sl), pos);
            boolean gone = pd.towers.remove(plain);
            gone |= pd.towers.remove(plain + "#0");
            gone |= pd.towers.remove(plain + "#2");
            if (gone) pd.setDirty();
        }
        super.onRemove(state, level, pos, now, moved);
    }
}
