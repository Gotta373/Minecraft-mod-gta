package com.maniaccity.world;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;

/** Shared by generated yards and staged construction. u runs along the facade, v runs inwards. */
final class YardHousing {
    static final int COTTAGE = 0, GALLERY = 1, WALKUP = 2, WORKSHOP = 3;
    private final Canvas c;
    private final int x0, z0, w, d, style;
    private final Direction face;
    private final boolean alongX, alternate;

    static int pick(Canvas c, int x, int z, int salt, int choices) {
        return (int)(choices * c.rnd(c.info.ox() + x, c.info.oz() + z, salt));
    }

    static int rowStyle(Canvas c, int x, int z, boolean north) {
        int first=pick(c,x,z,13210,4);
        return north ? first : (first+1+pick(c,x,z,13211,3))%4;
    }

    static YardHousing plot(Canvas c, int side, int x, int z, int xx, int zz) {
        return new YardHousing(c,x,z,xx,zz,PlotBuilder.toRoad(side),pick(c,x,z,13201,4));
    }

    static void row(Canvas c, int x, int z, boolean south, int style) {
        Direction face = south ? Direction.SOUTH : Direction.NORTH;
        if (style == COTTAGE) {
            // Two small houses, an alley between them and unequal front gardens.
            new YardHousing(c,x,z,x+12,z+9,face,style).build();
            new YardHousing(c,x+16,south ? z : z+2,x+27,south ? z+7 : z+9,face,style).build();
        } else new YardHousing(c,x,z,x+27,z+9,face,style).build();
    }

    private YardHousing(Canvas c, int x, int z, int xx, int zz, Direction face, int style) {
        this.c=c; this.face=face; this.style=style;
        alongX=face.getAxis()==Direction.Axis.Z;
        w=alongX ? xx-x+1 : zz-z+1;
        d=alongX ? zz-z+1 : xx-x+1;
        x0=face==Direction.EAST ? xx : x;
        z0=face==Direction.SOUTH ? zz : z;
        alternate=pick(c,x,z,13203,2)==1;
    }

    private int x(int u, int v) { return x0+(alongX ? u : -face.getStepX()*v); }
    private int z(int u, int v) { return z0+(alongX ? -face.getStepZ()*v : u); }
    private void box(int u,int y,int v,int U,int Y,int V,Block b) {
        c.fill(x(u,v),y,z(u,v),x(U,V),Y,z(U,V),b);
    }
    private void put(int u,int y,int v,Block b) { c.set(x(u,v),y,z(u,v),b); }
    private void walls(int u,int y,int v,int U,int Y,int V,Block b) {
        box(u,y,v,U,Y,v,b); box(u,y,V,U,Y,V,b); box(u,y,v,u,Y,V,b); box(U,y,v,U,Y,V,b);
    }
    private void build() { shell(); finish(); }
    private int wing() { return (w-1)/2+1; }
    private int floors() { return style==WALKUP ? 3 : style==COTTAGE ? 1 : 2; }

    void shell() {
        Block wall=switch(style) {
            case COTTAGE -> alternate ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS;
            case GALLERY -> alternate ? Blocks.MUD_BRICKS : Blocks.CRACKED_STONE_BRICKS;
            case WALKUP -> alternate ? Blocks.BRICKS : Blocks.GRANITE;
            default -> alternate ? Blocks.LIGHT_GRAY_TERRACOTTA : Blocks.PACKED_MUD;
        };
        box(0,-1,0,w-1,-1,d-1,Blocks.COBBLESTONE);
        box(0,0,0,w-1,0,d-1,Blocks.AIR); // weeds from the courtyard pass
        for(int n=0;n<floors();n++) {
            int right=n==1 && style==WORKSHOP ? wing() : w-1, y=n*4;
            walls(0,y,0,right,y+3,d-1,n==1 && style==GALLERY ? Blocks.DARK_OAK_PLANKS : wall);
            box(1,y+3,1,right-1,y+3,d-2,Blocks.SPRUCE_PLANKS);
            for(int u:new int[]{0,right}) for(int v:new int[]{0,d-1})
                box(u,y,v,u,y+3,v,style==WALKUP ? Blocks.POLISHED_ANDESITE : Blocks.STRIPPED_SPRUCE_LOG);
        }
        switch(style) {
            case COTTAGE -> {
                Block tile=alternate ? Blocks.DEEPSLATE_TILE_SLAB : Blocks.BRICK_SLAB;
                for(int v=-1;v<=d;v++) {
                    int rise=Math.min(v+1,d-v)/2;
                    if(rise>0 && v>=0 && v<d) {
                        box(0,4,v,0,3+rise,v,wall); box(w-1,4,v,w-1,3+rise,v,wall);
                    }
                    box(-1,4+rise,v,w,4+rise,v,tile);
                }
                box(w-3,4,d/2,w-3,6+d/4,d/2,Blocks.BRICKS);
            }
            case GALLERY -> {
                box(-1,8,-2,w,8,d,Blocks.WEATHERED_CUT_COPPER_SLAB);
                box(1,3,-2,w-2,3,-1,Blocks.SPRUCE_PLANKS);
                box(1,4,-2,w-2,4,-2,Blocks.SPRUCE_FENCE);
                for(int u=1;u<w-1;u+=6) if(u!=(w-1)/2) box(u,0,-2,u,2,-2,Blocks.STRIPPED_OAK_LOG);
            }
            case WALKUP -> {
                box(-1,12,-1,w,12,d,Blocks.STONE_BRICK_SLAB);
                walls(0,12,0,w-1,12,d-1,Blocks.CRACKED_STONE_BRICKS);
                box(w-6,12,d-5,w-3,13,d-3,Blocks.POLISHED_ANDESITE);
                box(w-6,14,d-5,w-3,14,d-3,Blocks.IRON_TRAPDOOR);
            }
            case WORKSHOP -> {
                box(-1,8,-1,wing()+1,8,d,Blocks.OXIDIZED_CUT_COPPER_SLAB);
                box(wing()+1,4,-1,w,4,d,Blocks.EXPOSED_CUT_COPPER_SLAB);
                box(w-4,4,d-3,w-4,7,d-3,Blocks.BRICKS);
                put(w-4,8,d-3,Blocks.FLOWER_POT);
            }
        }
    }

    void finish() {
        int mid=(w-1)/2, last=floors()-1;
        for(int n=0;n<=last;n++) {
            int y=4*n, right=n==1 && style==WORKSHOP ? wing() : w-1;
            for(int u=2;u<right-1;u+=4) {
                if(Math.abs(u-mid)>2) box(u,y+1,0,u+1,y+2,0,alternate && u%8==6 && n==0 ? Blocks.IRON_BARS : Blocks.GLASS_PANE);
            }
            if(n>0) {
                int step=style==WALKUP ? 4 : 5, span=style==GALLERY ? 0 : 1;
                for(int u=2;u+span<right;u+=step) box(u,y+1,d-1,u+span,y+2,d-1,Blocks.GLASS_PANE);
            } else if(w>=20) {
                // Keep the central ground-floor panels solid for the two street murals.
                for(int u:new int[]{1,right-2}) box(u,1,d-1,u+1,2,d-1,Blocks.GLASS_PANE);
            }
            for(int u:new int[]{0,right}) box(u,y+1,d/2-1,u,y+2,d/2+1,Blocks.GLASS_PANE);
            int split=right/3+1;
            box(split,y,2,split,y+2,d-2,Blocks.SPRUCE_PLANKS);
            box(split,y,d/2,split,y+1,d/2,Blocks.AIR);
            c.bed(x(2,d-3),y,z(2,d-3),face.getOpposite(),alternate ? Blocks.BROWN_BED : Blocks.GRAY_BED);
            put(right-2,y,d-2,style==WORKSHOP ? Blocks.CRAFTING_TABLE : Blocks.BARREL);
            put(right-2,y+1,d-2,Blocks.LANTERN);
        }
        // A continuous inside ladder also cuts the floor opening on each upper storey.
        for(int y=0;y<4*last;y++) c.set(x(1,d-2),y,z(1,d-2),Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,face));
        c.door(x(mid,0),0,z(mid,0),face,style==WALKUP ? Blocks.DARK_OAK_DOOR : Blocks.SPRUCE_DOOR,false);
        if(style==GALLERY) {
            c.door(x(mid,0),4,z(mid,0),face,Blocks.SPRUCE_DOOR,false);
            c.door(x(3,0),0,z(3,0),face,Blocks.SPRUCE_DOOR,false);
        } else if(style==WALKUP) {
            box(mid-2,3,-2,mid+2,3,-1,Blocks.SMOOTH_STONE_SLAB);
            box(mid-2,0,-2,mid-2,2,-2,Blocks.IRON_BARS);
        } else if(style==WORKSHOP) {
            box(w-6,0,0,w-3,2,0,Blocks.POLISHED_ANDESITE);
            box(w-6,2,0,w-3,2,0,Blocks.IRON_BARS);
            put(w-3,0,-1,Blocks.ANVIL);
        } else {
            box(mid-1,2,-1,mid+1,2,-1,Blocks.SPRUCE_SLAB);
            put(mid+2,0,-1,Blocks.COMPOSTER);
        }
        box(mid,-1,-2,mid,-1,-1,Blocks.GRAVEL);
    }
}
