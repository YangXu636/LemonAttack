package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Heights are the Y of the player's feet. The solid occupies [top-THICKNESS, top). */
final class SilkTerrain {
    static final int THICKNESS=5;
    static final double HALF=THICKNESS*0.5;
    static final int CORE_DEPTH=(THICKNESS+1)/2;
    // Storage heights identify charts. Their ordering has no meaning in
    // mapped space. Keep enough room on each side for inverse projection.
    static final int BASE=64, STRIDE=80, LAYERS=3;
    static final int MIN_TOP=BASE-3, MAX_TOP=BASE+2;
    static int index(double y) { return Math.clamp((int)Math.floor((y-BASE)/STRIDE+0.5),0,LAYERS-1); }
    static int datum(int layer) { return BASE+STRIDE*layer; }
    static int reference(double y) { return datum(index(y)); }
    static int minY(int layer,int floor) { return layer==0 ? floor : datum(layer)-STRIDE/2; }
    static int maxY(int layer,int ceiling) { return layer==LAYERS-1 ? ceiling-1 : datum(layer)+STRIDE/2-1; }
    static int bottom(int layer) { return MIN_TOP+layer*STRIDE-THICKNESS; }
    static int upper(int layer) { return MAX_TOP+layer*STRIDE; }
    static final int EMPTY = Integer.MIN_VALUE;

    static final Heightmap.Types HEIGHTMAP = Heightmap.Types.MOTION_BLOCKING;

    private SilkTerrain() {}

    static int top(LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z) {
        return top(chunk,pos,x,z,0);
    }

    static int top(LevelChunk chunk,BlockPos.MutableBlockPos pos,int x,int z,int layer) {
        // Only CLIENT heightmaps are sent with chunk data. A server-only
        // heightmap would make the predicted field vanish on the client.
        int high = chunk.getHeight(HEIGHTMAP,x,z);
        // Ignore roofs outside the road band. The heightmap skips empty columns.
        if (high < bottom(layer)) return EMPTY;
        // Follow the connected band from below. A detached ceiling is an
        // obstruction for the landing box, never a replacement landing.
        int top = EMPTY;
        for (int y=bottom(layer); y<=Math.min(high,upper(layer)-1); y++) {
            pos.set(x,y,z);
            var state = chunk.getBlockState(pos);
            if (!state.isAir() && state.isCollisionShapeFullBlock(chunk.getLevel(),pos)) top = y+1;
            else if (top != EMPTY) break;
        }
        return top;
    }
}
