package dev.modvoxel.render.mesh;

/**
 * 网格缓冲区的原始拓扑。
 */
public enum PrimitiveTopology {
    TRIANGLES,
    TRIANGLE_STRIP,
    LINES;

    /** 如果索引计数在结构上对此拓扑有效（包括零），则返回 true。 */
    public boolean isValidIndexCount(int indexCount) {
        if (indexCount < 0) {
            return false;
        }
        return switch (this) {
            case TRIANGLES -> indexCount % 3 == 0;
            case TRIANGLE_STRIP -> indexCount == 0 || indexCount >= 3;
            case LINES -> indexCount % 2 == 0;
        };
    }
}
