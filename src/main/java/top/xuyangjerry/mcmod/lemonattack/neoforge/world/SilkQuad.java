package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The same diagonal is used for contact and outline intersections. */
record SilkQuad(Vec3 a,Vec3 b,Vec3 c,Vec3 d) {
    static SilkQuad face(BlockPos pos,AABB box,Direction face) {
        double x=pos.getX()+box.minX, y=pos.getY()+box.minY, z=pos.getZ()+box.minZ;
        double X=pos.getX()+box.maxX, Y=pos.getY()+box.maxY, Z=pos.getZ()+box.maxZ;
        switch (face) {
            case EAST -> x=X;
            case WEST -> X=x;
            case UP -> y=Y;
            case DOWN -> Y=y;
            case SOUTH -> z=Z;
            case NORTH -> Z=z;
        }
        Vec3 b=face.getAxis()==Direction.Axis.X ? new Vec3(x,Y,z) : new Vec3(X,y,z);
        Vec3 d=face.getAxis()==Direction.Axis.Z ? new Vec3(x,Y,z) : new Vec3(x,y,Z);
        return new SilkQuad(new Vec3(x,y,z),b,new Vec3(X,Y,Z),d);
    }

    SilkQuad mapped(double time) {
        return new SilkQuad(SilkSurface.world(a,time),SilkSurface.world(b,time),
                SilkSurface.world(c,time),SilkSurface.world(d,time));
    }
}
