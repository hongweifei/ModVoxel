package dev.modvoxel.client.render;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.client.world.VoxelMesher;
import dev.modvoxel.render.mesh.MeshData;
import dev.modvoxel.render.mesh.PrimitiveTopology;
import dev.modvoxel.render.scene.Camera;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Arrays;
import java.util.Objects;

/**
 * 为所有活动粒子构建一个批量、经过深度测试、图集纹理的广告牌网格。四边形使用地形顶点布局 （{@link VoxelMesher#LAYOUT}）并在不透明/环境几何体之后通过半透明地形管线进行渲染。可重用的临时数组避免了每个帧索引和距离分配；粒子状态通过 SoA 原语访问器读取。
 */
public final class ParticleMeshBuilder {

    private static final int FLOATS = VoxelMesher.LAYOUT.floatsPerVertex();

    private final float[] vertices = new float[FLOATS * ParticleSystem.MAX_PARTICLES * 4];
    private final int[] indices = new int[ParticleSystem.MAX_PARTICLES * 6];
    private final int[] order = new int[ParticleSystem.MAX_PARTICLES];
    private final double[] distances = new double[ParticleSystem.MAX_PARTICLES];
    private final double[] right = new double[3];
    private final double[] up = new double[3];
    private float spriteU0;
    private float spriteV0;
    private float spriteU1;
    private float spriteV1;
    private int vertexCount;
    private int indexCount;

    public MeshData build(Camera camera, ParticleSystem particles, ProceduralAtlas atlas) {
        update(camera, particles, atlas);
        if (indexCount == 0) {
            return new MeshData(
                    VoxelMesher.LAYOUT, new float[0], new int[0], PrimitiveTopology.TRIANGLES);
        }
        return MeshData.owned(
                VoxelMesher.LAYOUT,
                Arrays.copyOf(vertices, vertexCount * FLOATS),
                Arrays.copyOf(indices, indexCount),
                PrimitiveTopology.TRIANGLES);
    }

    /** 将粒子重建到可重复使用的支持阵列中而不进行分配。 */
    public void update(Camera camera, ParticleSystem particles, ProceduralAtlas atlas) {
        Objects.requireNonNull(camera, "camera");
        Objects.requireNonNull(atlas, "atlas");
        vertexCount = 0;
        indexCount = 0;
        int live = particles == null ? 0 : particles.count();
        if (live <= 0) {
            return;
        }
        Vec3 eye = camera.position();
        for (int index = 0; index < live; index++) {
            order[index] = index;
            double dx = particles.x(index) - eye.x();
            double dy = particles.y(index) - eye.y();
            double dz = particles.z(index) - eye.z();
            distances[index] = dx * dx + dy * dy + dz * dz;
        }
        // 从远到近希尔排序；典型的活计数很小并且 MAX_PARTICLES 是有界的。
        for (int gap = live / 2; gap > 0; gap /= 2) {
            for (int i = gap; i < live; i++) {
                int particleIndex = order[i];
                double distance = distances[particleIndex];
                int j = i;
                while (j >= gap && distances[order[j - gap]] < distance) {
                    order[j] = order[j - gap];
                    j -= gap;
                }
                order[j] = particleIndex;
            }
        }
        computeBillboardBasis(camera);
        for (int sorted = 0; sorted < live; sorted++) {
            int index = order[sorted];
            if (!resolveUv(particles, index, atlas)) {
                continue;
            }
            double cx = particles.x(index);
            double cy = particles.y(index);
            double cz = particles.z(index);
            float half = Math.max(0.0125f, particles.size(index));
            float angle = particles.rotation(index);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double rx = right[0] * cos + up[0] * sin;
            double ry = right[1] * cos + up[1] * sin;
            double rz = right[2] * cos + up[2] * sin;
            double ux = up[0] * cos - right[0] * sin;
            double uy = up[1] * cos - right[1] * sin;
            double uz = up[2] * cos - right[2] * sin;

            float alpha = particles.alpha(index) * 0.95f;
            if (alpha <= 0.005f) {
                continue;
            }
            float emission = emissionFor(particles.type(index));
            float u0 = spriteU0;
            float v0 = spriteV0;
            float u1 = spriteU1;
            float v1 = spriteV1;
            int base = vertexCount;
            // 左下、右下、右上、左上
            addVertex(vertexCount++, cx - rx * half - ux * half, cy - ry * half - uy * half,
                    cz - rz * half - uz * half, u0, v1, emission, alpha);
            addVertex(vertexCount++, cx + rx * half - ux * half, cy + ry * half - uy * half,
                    cz + rz * half - uz * half, u1, v1, emission, alpha);
            addVertex(vertexCount++, cx + rx * half + ux * half, cy + ry * half + uy * half,
                    cz + rz * half + uz * half, u1, v0, emission, alpha);
            addVertex(vertexCount++, cx - rx * half + ux * half, cy - ry * half + uy * half,
                    cz - rz * half + uz * half, u0, v0, emission, alpha);
            indices[indexCount++] = base;
            indices[indexCount++] = base + 1;
            indices[indexCount++] = base + 2;
            indices[indexCount++] = base;
            indices[indexCount++] = base + 2;
            indices[indexCount++] = base + 3;
        }
    }

    public int vertexCount() {
        return vertexCount;
    }

    public int indexCount() {
        return indexCount;
    }

    public float[] vertexDataUnsafe() {
        return vertices;
    }

    public int[] indexDataUnsafe() {
        return indices;
    }

    private boolean resolveUv(ParticleSystem particles, int index, ProceduralAtlas atlas) {
        if (particles.hasSprite(index)) {
            spriteU0 = particles.uv0U(index);
            spriteV0 = particles.uv0V(index);
            spriteU1 = particles.uv1U(index);
            spriteV1 = particles.uv1V(index);
            return true;
        }
        AtlasSprite sprite = atlas.particleSpriteOrNull(fallbackName(particles.type(index)));
        if (sprite == null) {
            return false;
        }
        spriteU0 = sprite.u0();
        spriteV0 = sprite.v0();
        spriteU1 = sprite.u1();
        spriteV1 = sprite.v1();
        return true;
    }

    private static String fallbackName(ParticleSystem.ParticleType type) {
        return switch (type) {
            case BLOCK_DEBRIS, DUST -> "dust";
            case PLACE_PUFF, SMOKE -> "smoke";
            case FLAME -> "flame";
            case SPARK -> "spark";
            case SPLASH, DROPLET -> "splash";
            case BUBBLE -> "bubble";
            case SNOWFLAKE -> "snow";
            case PICKUP -> "sparkle";
        };
    }

    private static float emissionFor(ParticleSystem.ParticleType type) {
        return switch (type) {
            case FLAME, SPARK, PICKUP -> 0.95f;
            case BUBBLE, SPLASH, DROPLET, SNOWFLAKE -> 0.35f;
            case BLOCK_DEBRIS, PLACE_PUFF, SMOKE, DUST -> 0.0f;
        };
    }

    private void computeBillboardBasis(Camera camera) {
        double yaw = Math.toRadians(camera.yawDegrees());
        double pitch = Math.toRadians(camera.pitchDegrees());
        double fx = -Math.sin(yaw) * Math.cos(pitch);
        double fy = Math.sin(pitch);
        double fz = -Math.cos(yaw) * Math.cos(pitch);
        // 右 = normalize(forward x worldUp)
        double rx = fy * 1.0 - fz * 0.0;
        double ry = fz * 0.0 - fx * 1.0;
        double rz = fx * 0.0 - fy * 0.0;
        double rightLength = Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rightLength < 1.0e-6) {
            rx = 1.0;
            ry = 0.0;
            rz = 0.0;
        } else {
            rx /= rightLength;
            ry /= rightLength;
            rz /= rightLength;
        }
        // 向上 = 右 x 向前
        double ux = ry * fz - rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy - ry * fx;
        right[0] = rx;
        right[1] = ry;
        right[2] = rz;
        up[0] = ux;
        up[1] = uy;
        up[2] = uz;
    }

    private void addVertex(
            int vertex,
            double px, double py, double pz,
            float u, float v,
            float emission,
            float alpha) {
        int offset = vertex * FLOATS;
        vertices[offset] = (float) px;
        vertices[offset + 1] = (float) py;
        vertices[offset + 2] = (float) pz;
        // 正常标记 z=0 避免贪婪解码（标准纹理地形顶点）。
        vertices[offset + 3] = 0.0f;
        vertices[offset + 4] = 0.0f;
        vertices[offset + 5] = 0.0f;
        vertices[offset + 6] = u;
        vertices[offset + 7] = v;
        vertices[offset + 8] = 1.0f;
        vertices[offset + 9] = 1.0f;
        vertices[offset + 10] = emission;
        vertices[offset + 11] = alpha;
    }
}
