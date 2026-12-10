package com.maniaccity.world;

import com.maniaccity.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** A walk-in diner: street entrance, dining booths, serving counter and a kitchen. */
final class FuelCafe {
    private FuelCafe() {}
    interface Writer { void set(int x, int y, int z, BlockState state); }

    static void build(Writer w, Direction front, int halfWidth, int depth) {
        Direction right = front.getClockWise();
        for (int x = -halfWidth; x <= halfWidth; x++) for (int z = 0; z <= depth; z++) {
            put(w,x,-1,z,((x+z) & 1) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_DEEPSLATE);
            boolean outer=x==-halfWidth || x==halfWidth || z==0 || z==depth;
            for (int y=0;y<4;y++) {
                Block material = !outer ? Blocks.AIR : y==3 || y==0 ? Blocks.STRIPPED_SPRUCE_WOOD
                    : (z==0 || x==-halfWidth) && x%4!=0 ? Blocks.YELLOW_STAINED_GLASS : Blocks.TERRACOTTA;
                put(w,x,y,z,material);
            }
            put(w,x,4,z,outer ? Blocks.RED_TERRACOTTA : Blocks.SMOOTH_QUARTZ);
            if (z==0) put(w,x,3,-1,(x&1)==0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE);
        }
        var door=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,front);
        w.set(0,0,0,door); w.set(0,1,0,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        put(w,0,2,0,Blocks.OCHRE_FROGLIGHT);
        for (int z=1;z<depth;z+=2) {
            w.set(-halfWidth+1,0,z,Interiors.stairs(Blocks.DARK_OAK_STAIRS,right.getOpposite()));
            put(w,-halfWidth+2,0,z,Blocks.OAK_FENCE);
            put(w,-halfWidth+2,1,z,Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE);
            w.set(-halfWidth+3,0,z,Interiors.stairs(Blocks.DARK_OAK_STAIRS,right));
            put(w,-halfWidth+2,4,z,Blocks.OCHRE_FROGLIGHT);
        }
        for(int z=1;z<depth-1;z++) put(w,2,0,z,Blocks.SMOOTH_QUARTZ);
        put(w,2,0,2,ModBlocks.CANTEEN_COUNTER.get());
        put(w,2,4,2,Blocks.OCHRE_FROGLIGHT);
        w.set(halfWidth-1,0,1,Blocks.SMOKER.defaultBlockState().setValue(SmokerBlock.FACING,right.getOpposite()));
        put(w,halfWidth-1,0,depth-1,Blocks.BARREL);
        put(w,halfWidth-2,0,1,Blocks.CAULDRON);
        put(w,-1,0,depth-1,Blocks.POTTED_POPPY);
    }
    private static void put(Writer writer, int x,int y,int z,Block block) { writer.set(x,y,z,block.defaultBlockState()); }
}
