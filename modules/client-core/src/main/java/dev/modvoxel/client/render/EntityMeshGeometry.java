package dev.modvoxel.client.render;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityCategory;
import dev.modvoxel.api.content.EntitySettings;
import dev.modvoxel.api.math.Direction;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.client.world.BlockFaceGeometry;
import dev.modvoxel.client.world.TerrainVertexSink;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.ArrayList;
import java.util.List;

/** 将单个实体的确定性盒子/姿势几何体构建到可重复使用的地形 - 顶点水槽中。 */
final class EntityMeshGeometry {

    private static final Direction[] DIRECTIONS = BlockFaceGeometry.DIRECTIONS;
    private static final float[] FACE_SHADE = BlockFaceGeometry.FACE_SHADE;
    private static final int[][] CORNER_XYZ = BlockFaceGeometry.CORNER_XYZ;
    private static final float[][] CORNER_UV = BlockFaceGeometry.CORNER_UV;

    private record BoxSpec(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, boolean head) {
    }

    private final List<BoxSpec> scratchBoxes = new ArrayList<>(8);

    void emitEntity(
            TerrainVertexSink opaque,
            TerrainVertexSink translucent,
            Entity entity,
            String path,
            AtlasSprite sprite,
            boolean itemEntity,
            long tick) {
        EntitySettings settings = entity.type().settings();
        float w = (float) settings.width();
        float h = (float) settings.height();
        boolean baby = hasFlag(entity, "baby");
        if (baby) {
            w *= 0.5f;
            h *= 0.5f;
        }
        EntityCategory category = settings.category();
        boolean dead = entity.isDead();
        boolean flashing = entity.invulnerabilityTicks() > 0 || dead;
        boolean freezing = hasFlag(entity, "freezing") || hasFlag(entity, "shaking");
        boolean fusing = hasFlag(entity, "creeper_fuse");
        float baseEmission = path.contains("ice_ball") || path.contains("ball") ? 0.45f : 0.0f;
        if (fusing) {
            baseEmission = Math.max(baseEmission, 0.45f + 0.2f * (float) Math.sin((tick + entity.id()) * 2.1));
        }
        if (itemEntity) {
            baseEmission = 0.08f;
        }
        float emission = flashing
                ? Math.max(baseEmission, 0.55f + 0.15f * (float) Math.sin((tick + entity.id()) * 1.3))
                : baseEmission;
        emission = Math.max(0.0f, Math.min(1.0f, emission));
        float alpha = dead ? 0.35f : 1.0f;

        float yawRad = (float) Math.toRadians(-entity.yaw());
        float cosYaw = (float) Math.cos(yawRad);
        float sinYaw = (float) Math.sin(yawRad);
        float pitch = Math.max(-30.0f, Math.min(30.0f, entity.pitch()));
        float pitchRad = (float) Math.toRadians(-pitch);
        float cosPitch = (float) Math.cos(pitchRad);
        float sinPitch = (float) Math.sin(pitchRad);

        Vec3 velocity = entity.velocity();
        float horizontalSpeed = (float) Math.sqrt(velocity.x() * velocity.x() + velocity.z() * velocity.z());
        float walk = Math.max(0.0f, Math.min(1.0f, horizontalSpeed * 5.0f));
        float phase = (entity.id() * 0.73f + tick * 0.42f + (float) entity.position().x() * 0.7f
                + (float) entity.position().z() * 0.7f);
        float swing = (float) Math.sin(phase) * walk * Math.min(w * 0.06f, 0.04f);
        float bob = Math.abs((float) Math.sin(phase)) * walk * Math.min(0.02f, h * 0.015f);
        boolean attacking = entity.targetEntityId() >= 0;
        float shakeX = 0.0f;
        float shakeZ = 0.0f;
        if (freezing) {
            float shiver = (float) Math.sin((tick + entity.id() * 3L) * 1.9f);
            shakeX = shiver * Math.min(0.012f, w * 0.02f);
            shakeZ = (float) Math.cos((tick + entity.id() * 5L) * 1.7f) * Math.min(0.012f, w * 0.02f);
        }

        scratchBoxes.clear();
        if (itemEntity) {
            float halfW = w * 0.32f;
            float height = h * 0.72f;
            scratchBoxes.add(new BoxSpec(-halfW, h * 0.12f, -halfW, halfW, h * 0.12f + height, halfW, false));
        } else {
            switch (path) {
                case "cod", "salmon", "tropical_fish", "pufferfish" -> buildFish(w, h, swing, scratchBoxes);
                case "squid" -> buildSquid(w, h, swing, scratchBoxes);
                case "bat" -> buildBat(w, h, swing, scratchBoxes);
                case "spider" -> buildSpider(w, h, swing, scratchBoxes);
                case "creeper" -> buildCreeper(w, h, swing, scratchBoxes);
                case "oak_boat", "spruce_boat", "birch_boat", "jungle_boat", "acacia_boat",
                        "dark_oak_boat", "mangrove_boat", "cherry_boat", "pale_oak_boat",
                        "bamboo_raft", "oak_chest_boat", "spruce_chest_boat",
                        "birch_chest_boat", "jungle_chest_boat", "acacia_chest_boat",
                        "dark_oak_chest_boat", "mangrove_chest_boat", "cherry_chest_boat",
                        "pale_oak_chest_boat", "bamboo_chest_raft" ->
                        buildBoat(w, h, path.contains("chest"), scratchBoxes);
                case "minecart", "chest_minecart", "hopper_minecart", "furnace_minecart",
                        "tnt_minecart", "spawner_minecart", "command_block_minecart" ->
                        buildMinecart(w, h, path, scratchBoxes);
                case "villager", "wandering_trader", "pillager", "vindicator", "evoker",
                        "vex", "ravager" -> buildHumanoid(w, h, swing, bob, attacking, scratchBoxes);
                default -> {
                    if (category == EntityCategory.HOSTILE || h >= 1.2f || path.contains("frostbite")) {
                        buildHumanoid(w, h, swing, bob, attacking, scratchBoxes);
                    } else if (w <= 0.45f && h <= 0.45f) {
                        float halfW = w * 0.35f;
                        scratchBoxes.add(new BoxSpec(-halfW, h * 0.15f, -halfW, halfW, h * 0.85f, halfW, false));
                    } else {
                        buildQuadruped(w, h, swing, bob, scratchBoxes);
                        if (path.equals("horse") || path.equals("donkey") || path.equals("mule")
                                || path.equals("llama") || path.equals("trader_llama")
                                || path.equals("skeleton_horse") || path.equals("zombie_horse")) {
                            if (hasFlag(entity, "saddled")) {
                                scratchBoxes.add(new BoxSpec(-w * 0.22f, h * 0.80f, -w * 0.12f,
                                        w * 0.22f, h * 0.90f, w * 0.18f, false));
                            }
                            if (hasFlag(entity, "chested")) {
                                scratchBoxes.add(new BoxSpec(-w * 0.30f, h * 0.48f, -w * 0.34f,
                                        w * 0.30f, h * 0.74f, -w * 0.16f, false));
                            }
                        }
                    }
                }
            }
        }

        TerrainVertexSink sink = dead ? translucent : opaque;
        Vec3 position = entity.position();
        float originX = (float) position.x() + shakeX;
        float originY = (float) position.y();
        float originZ = (float) position.z() + shakeZ;
        float headPivotY = h * 0.80f;
        for (BoxSpec box : scratchBoxes) {
            for (Direction direction : DIRECTIONS) {
                emitFace(
                        sink, originX, originY, originZ,
                        box, direction, sprite, emission, alpha,
                        cosYaw, sinYaw,
                        box.head, pitch, cosPitch, sinPitch, headPivotY);
            }
        }
    }

    private static boolean hasFlag(Entity entity, String token) {
        for (ResourceLocation flag : entity.visualFlags()) {
            if (containsIgnoreCase(flag.path(), token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsIgnoreCase(String text, String lowerToken) {
        int limit = text.length() - lowerToken.length();
        for (int start = 0; start <= limit; start++) {
            int index = 0;
            while (index < lowerToken.length()) {
                char source = text.charAt(start + index);
                if (source >= 'A' && source <= 'Z') {
                    source = (char) (source + ('a' - 'A'));
                }
                if (source != lowerToken.charAt(index)) {
                    break;
                }
                index++;
            }
            if (index == lowerToken.length()) {
                return true;
            }
        }
        return false;
    }

    private static void buildHumanoid(
            float w, float h,
            float swing, float bob, boolean attacking,
            List<BoxSpec> boxes) {
        float bodyBob = bob;
        float armZ = attacking ? w * 0.02f : 0.0f;
        boxes.add(new BoxSpec(-w * 0.30f, 0.0f, -w * 0.16f + swing, -w * 0.10f, h * 0.44f, w * 0.16f + swing, false));
        boxes.add(new BoxSpec(w * 0.10f, 0.0f, -w * 0.16f - swing, w * 0.30f, h * 0.44f, w * 0.16f - swing, false));
        boxes.add(new BoxSpec(-w * 0.32f, h * 0.44f + bodyBob, -w * 0.20f, w * 0.32f, h * 0.78f + bodyBob, w * 0.20f, false));
        boxes.add(new BoxSpec(-w * 0.42f, h * 0.46f + bodyBob, -w * 0.13f - swing + armZ, -w * 0.32f,
                h * 0.76f + bodyBob, w * 0.13f - swing + armZ, false));
        boxes.add(new BoxSpec(w * 0.32f, h * 0.46f + bodyBob, -w * 0.13f + swing + armZ, w * 0.42f,
                h * 0.76f + bodyBob, w * 0.13f + swing + armZ, false));
        boxes.add(new BoxSpec(-w * 0.25f, h * 0.78f + bodyBob, -w * 0.18f, w * 0.25f, h * 0.95f + bodyBob, w * 0.18f, true));
    }

    private static void buildQuadruped(float w, float h, float swing, float bob, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.30f, h * 0.35f + bob, -w * 0.28f, w * 0.30f, h * 0.80f + bob, w * 0.28f, false));
        boxes.add(new BoxSpec(-w * 0.22f, h * 0.52f + bob, w * 0.26f, w * 0.22f, h * 0.95f + bob, w * 0.42f, false));
        boxes.add(new BoxSpec(-w * 0.26f, 0.0f, w * 0.08f + swing, -w * 0.10f, h * 0.38f, w * 0.24f + swing, false));
        boxes.add(new BoxSpec(w * 0.10f, 0.0f, w * 0.08f - swing, w * 0.26f, h * 0.38f, w * 0.24f - swing, false));
        boxes.add(new BoxSpec(-w * 0.26f, 0.0f, -w * 0.24f - swing, -w * 0.10f, h * 0.38f, w * 0.08f - swing, false));
        boxes.add(new BoxSpec(w * 0.10f, 0.0f, -w * 0.24f + swing, w * 0.26f, h * 0.38f, -w * 0.08f + swing, false));
    }

    private static void buildBoat(float w, float h, boolean chest, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.42f, h * 0.10f, -w * 0.60f,
                w * 0.42f, h * 0.25f, w * 0.60f, false));
        boxes.add(new BoxSpec(-w * 0.46f, h * 0.18f, -w * 0.62f,
                -w * 0.36f, h * 0.55f, w * 0.62f, false));
        boxes.add(new BoxSpec(w * 0.36f, h * 0.18f, -w * 0.62f,
                w * 0.46f, h * 0.55f, w * 0.62f, false));
        boxes.add(new BoxSpec(-w * 0.34f, h * 0.18f, -w * 0.64f,
                w * 0.34f, h * 0.48f, -w * 0.52f, false));
        boxes.add(new BoxSpec(-w * 0.34f, h * 0.18f, w * 0.52f,
                w * 0.34f, h * 0.48f, w * 0.64f, false));
        if (chest) {
            boxes.add(new BoxSpec(-w * 0.22f, h * 0.25f, -w * 0.18f,
                    w * 0.22f, h * 0.58f, w * 0.18f, false));
        }
    }

    private static void buildMinecart(float w, float h, String path, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.42f, h * 0.10f, -w * 0.58f,
                w * 0.42f, h * 0.26f, w * 0.58f, false));
        boxes.add(new BoxSpec(-w * 0.46f, h * 0.22f, -w * 0.60f,
                -w * 0.34f, h * 0.62f, w * 0.60f, false));
        boxes.add(new BoxSpec(w * 0.34f, h * 0.22f, -w * 0.60f,
                w * 0.46f, h * 0.62f, w * 0.60f, false));
        if (path.equals("chest_minecart")) {
            boxes.add(new BoxSpec(-w * 0.24f, h * 0.26f, -w * 0.20f,
                    w * 0.24f, h * 0.60f, w * 0.20f, false));
        } else if (path.equals("hopper_minecart")) {
            boxes.add(new BoxSpec(-w * 0.26f, h * 0.22f, -w * 0.22f,
                    w * 0.26f, h * 0.42f, w * 0.22f, false));
        } else if (path.equals("furnace_minecart")) {
            boxes.add(new BoxSpec(-w * 0.20f, h * 0.26f, -w * 0.18f,
                    w * 0.20f, h * 0.52f, w * 0.18f, false));
        }
    }

    private static void buildFish(float w, float h, float swing, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.20f, h * 0.30f, -w * 0.38f, w * 0.20f, h * 0.66f, w * 0.28f, false));
        boxes.add(new BoxSpec(-w * 0.10f, h * 0.38f, w * 0.28f + swing, w * 0.10f, h * 0.62f, w * 0.48f + swing, false));
    }

    private static void buildSquid(float w, float h, float swing, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.24f, h * 0.35f, -w * 0.20f, w * 0.24f, h * 0.85f, w * 0.20f, false));
        boxes.add(new BoxSpec(-w * 0.28f, h * 0.05f, -w * 0.20f + swing, w * 0.28f, h * 0.38f, w * 0.20f - swing, false));
    }

    private static void buildBat(float w, float h, float swing, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.18f, h * 0.35f, -w * 0.22f, w * 0.18f, h * 0.72f, w * 0.22f, false));
        boxes.add(new BoxSpec(-w * 0.48f, h * 0.42f, -w * 0.08f + swing, -w * 0.18f, h * 0.62f, w * 0.08f + swing, false));
        boxes.add(new BoxSpec(w * 0.18f, h * 0.42f, -w * 0.08f - swing, w * 0.48f, h * 0.62f, w * 0.08f - swing, false));
    }

    private static void buildSpider(float w, float h, float swing, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.28f, h * 0.22f, -w * 0.30f, w * 0.28f, h * 0.56f, w * 0.18f, false));
        boxes.add(new BoxSpec(-w * 0.20f, h * 0.20f, w * 0.22f, w * 0.20f, h * 0.52f, w * 0.44f, true));
        boxes.add(new BoxSpec(-w * 0.46f, 0.0f, -w * 0.18f + swing, -w * 0.26f, h * 0.34f, w * 0.04f + swing, false));
        boxes.add(new BoxSpec(w * 0.26f, 0.0f, -w * 0.18f - swing, w * 0.46f, h * 0.34f, w * 0.04f - swing, false));
        boxes.add(new BoxSpec(-w * 0.46f, 0.0f, -w * 0.40f - swing, -w * 0.26f, h * 0.34f, -w * 0.18f - swing, false));
        boxes.add(new BoxSpec(w * 0.26f, 0.0f, -w * 0.40f + swing, w * 0.46f, h * 0.34f, -w * 0.18f + swing, false));
    }

    private static void buildCreeper(float w, float h, float swing, List<BoxSpec> boxes) {
        boxes.add(new BoxSpec(-w * 0.26f, h * 0.22f, -w * 0.18f, w * 0.26f, h * 0.72f, w * 0.18f, false));
        boxes.add(new BoxSpec(-w * 0.22f, h * 0.72f, -w * 0.18f, w * 0.22f, h * 0.96f, w * 0.18f, true));
        boxes.add(new BoxSpec(-w * 0.24f, 0.0f, -w * 0.16f + swing, -w * 0.06f, h * 0.26f, w * 0.16f + swing, false));
        boxes.add(new BoxSpec(w * 0.06f, 0.0f, -w * 0.16f - swing, w * 0.24f, h * 0.26f, w * 0.16f - swing, false));
    }

    private static void emitFace(
            TerrainVertexSink sink,
            float originX, float originY, float originZ,
            BoxSpec box,
            Direction direction,
            AtlasSprite sprite,
            float emission,
            float alpha,
            float cosYaw, float sinYaw,
            boolean rotateHead,
            float pitch,
            float cosPitch, float sinPitch,
            float headPivotY) {
        int face = direction.ordinal();
        int[] corners = CORNER_XYZ[face];
        float[] uvCorners = CORNER_UV[face];
        float sizeX = box.maxX() - box.minX();
        float sizeY = box.maxY() - box.minY();
        float sizeZ = box.maxZ() - box.minZ();
        float nx = direction.stepX();
        float ny = direction.stepY();
        float nz = direction.stepZ();
        if (rotateHead && pitch != 0.0f) {
            float rotatedNy = ny * cosPitch - nz * sinPitch;
            float rotatedNz = ny * sinPitch + nz * cosPitch;
            ny = rotatedNy;
            nz = rotatedNz;
        }
        float rotatedNx = nx * cosYaw - nz * sinYaw;
        float rotatedNz = nx * sinYaw + nz * cosYaw;
        nx = rotatedNx;
        nz = rotatedNz;
        float u0 = sprite.u0();
        float v0 = sprite.v0();
        float u1 = sprite.u1();
        float v1 = sprite.v1();
        float shade = FACE_SHADE[face];
        int firstVertex = sink.vertexCount();
        for (int corner = 0; corner < 4; corner++) {
            float lx = box.minX() + corners[corner * 3] * sizeX;
            float ly = box.minY() + corners[corner * 3 + 1] * sizeY;
            float lz = box.minZ() + corners[corner * 3 + 2] * sizeZ;
            if (rotateHead && pitch != 0.0f) {
                float dy = ly - headPivotY;
                float dz = lz;
                ly = headPivotY + dy * cosPitch - dz * sinPitch;
                lz = dy * sinPitch + dz * cosPitch;
            }
            float wx = lx * cosYaw - lz * sinYaw + originX;
            float wz = lx * sinYaw + lz * cosYaw + originZ;
            float wy = ly + originY;
            float u = uvCorners[corner * 2] == 0.0f ? u0 : u1;
            float v = uvCorners[corner * 2 + 1] == 0.0f ? v0 : v1;
            sink.addVertex(wx, wy, wz, nx, ny, nz, u, v, shade, 1.0f, emission, alpha);
        }
        sink.addQuadIndices(firstVertex);
    }
}
