package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import java.util.IdentityHashMap;
import java.util.Map;

import org.joml.Vector3f;

import net.minecraft.client.model.geom.ModelPart;

// 头部顶点形变：正面（z = -4）完全保持，整个立方体沿 -Z 方向压扁，
// 视觉上就是“脸还在原来的位置，后脑勺被压到脸后面”，与参考姿势一致。
public final class GrimaceShape {
    // 头部立方体半边长（8x8x8）
    private static final float HEAD_HALF = 4.0F;
    private static final float HEAD_LIMIT = 5.0F;
    private static final float EPSILON = 0.01F;
    // 正面绕自身几何中心顺时针旋转 90° 后再缩小的比例
    private static final float FRONT_SCALE = 0.4F;

    private static boolean active;
    // 顶点 -> 它在立方体上的原始角坐标
    private static final Map<ModelPart.Vertex, Vector3f> CORNERS = new IdentityHashMap<>();

    private GrimaceShape() {
    }

    public static void setActive(boolean value) {
        active = value;
    }

    // 在 Cube.compile 的 HEAD 调用
    public static void begin(ModelPart.Cube cube, ModelPart.Polygon[] polygons) {
        if (!active || !isHeadCube(cube)) {
            return;
        }
        for (ModelPart.Polygon polygon : polygons) {
            for (ModelPart.Vertex vertex : polygon.vertices) {
                Vector3f corner = cornerOf(vertex, cube);
                if (corner == null) {
                    continue;
                }
                // 后面（z = +4）完全不动；只处理正面（z = -4）
                if (corner.z >= 0.0F) {
                    continue;
                }
                // 正面中心是 (0, -HEAD_HALF)：先绕它顺时针转 90°，再整体缩到 70%
                float dx = corner.x;
                float dy = corner.y + HEAD_HALF;
                float rotatedX = dy;    // (dx, dy) --顺时针 90°--> (dy, -dx)
                float rotatedY = -dx;
                vertex.pos.set(
                        rotatedX * FRONT_SCALE,
                        rotatedY * FRONT_SCALE - HEAD_HALF,
                        corner.z);
            }
        }
    }

    // 在 Cube.compile 的 RETURN 调用
    public static void end() {
        restore();
    }

    // 把已记录的顶点全部拉回原始角坐标
    public static void restore() {
        CORNERS.forEach((vertex, corner) -> vertex.pos.set(corner));
    }

    private static Vector3f cornerOf(ModelPart.Vertex vertex, ModelPart.Cube cube) {
        Vector3f cached = CORNERS.get(vertex);
        if (cached != null) {
            return cached;
        }
        Vector3f pos = vertex.pos;
        Vector3f corner = new Vector3f(
                snap(pos.x, cube.minX, cube.maxX),
                snap(pos.y, cube.minY, cube.maxY),
                snap(pos.z, cube.minZ, cube.maxZ));
        // 不在任何角上说明已经不是原始状态，别动它
        if (Math.abs(corner.x - pos.x) > EPSILON || Math.abs(corner.y - pos.y) > EPSILON
                || Math.abs(corner.z - pos.z) > EPSILON) {
            return null;
        }
        CORNERS.put(vertex, corner);
        return corner;
    }

    private static float snap(float value, float min, float max) {
        return Math.abs(value - min) <= Math.abs(value - max) ? min : max;
    }

    private static boolean isHeadCube(ModelPart.Cube cube) {
        // 头部立方体：x/z 在 ±4.5 内，y 在 [-8.5, 0.5]（模型原点是脖子，不是头中心）
        return cube.minX >= -HEAD_LIMIT && cube.maxX <= HEAD_LIMIT
                && cube.minZ >= -HEAD_LIMIT && cube.maxZ <= HEAD_LIMIT
                && cube.minY >= -HEAD_LIMIT - HEAD_HALF && cube.maxY <= HEAD_LIMIT - HEAD_HALF;
    }
}
