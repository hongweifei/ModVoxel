package dev.modvoxel.client.effect;

import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.render.texture.AtlasSprite;

import java.util.Objects;

/**
 * 桌面和未来客户端共享的确定性固定容量粒子模拟。
 *
 * <p>存储是数组结构的原始数据（没有每粒子对象），种子 SplitMix64，支持最多 {@link #MAX_PARTICLES} 活粒子，类型化图集纹理精灵，旋转，Alpha 淡入淡出，重力/阻力和可选的廉价方块碰撞。所有状态都通过数组结构访问器和类型化 {@link ParticleType} 发射器公开。</p>
 */
public final class ParticleSystem {

    /** 最大活粒子数；超出上限的生成将被确定性地忽略。 */
    public static final int MAX_PARTICLES = 2048;

    private static final ParticleType[] PARTICLE_TYPES = ParticleType.values();

    /** 用于选择后备精灵和发射器行为的类型化粒子类型。 */
    public enum ParticleType {
        BLOCK_DEBRIS,
        PLACE_PUFF,
        SMOKE,
        FLAME,
        SPARK,
        SPLASH,
        DROPLET,
        BUBBLE,
        SNOWFLAKE,
        DUST,
        PICKUP
    }

    /** 用于可选粒子碰撞的廉价世界实体查询。 */
    @FunctionalInterface
    public interface Collider {
        boolean solidAt(double x, double y, double z);
    }

    private final double[] x = new double[MAX_PARTICLES];
    private final double[] y = new double[MAX_PARTICLES];
    private final double[] z = new double[MAX_PARTICLES];
    private final double[] velocityX = new double[MAX_PARTICLES];
    private final double[] velocityY = new double[MAX_PARTICLES];
    private final double[] velocityZ = new double[MAX_PARTICLES];
    private final float[] age = new float[MAX_PARTICLES];
    private final float[] life = new float[MAX_PARTICLES];
    private final float[] size = new float[MAX_PARTICLES];
    private final float[] rotation = new float[MAX_PARTICLES];
    private final float[] spin = new float[MAX_PARTICLES];
    private final float[] gravity = new float[MAX_PARTICLES];
    private final float[] drag = new float[MAX_PARTICLES];
    private final float[] uv0U = new float[MAX_PARTICLES];
    private final float[] uv0V = new float[MAX_PARTICLES];
    private final float[] uv1U = new float[MAX_PARTICLES];
    private final float[] uv1V = new float[MAX_PARTICLES];
    private final float[] alphaScale = new float[MAX_PARTICLES];
    private final int[] colorRgb = new int[MAX_PARTICLES];
    private final byte[] types = new byte[MAX_PARTICLES];
    private final boolean[] hasSprite = new boolean[MAX_PARTICLES];
    private final boolean[] collide = new boolean[MAX_PARTICLES];
    private int count;
    private long rngState;

    public ParticleSystem() {
        this(0x6D6F64766F78656CL);
    }

    public ParticleSystem(long seed) {
        this.rngState = seed ^ 0x9E3779B97F4A7C15L;
    }

    public int count() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    // 用于免分配渲染器/发射器热路径的数组结构访问器。

    public double x(int index) {
        return x[index];
    }

    public double y(int index) {
        return y[index];
    }

    public double z(int index) {
        return z[index];
    }

    public double velocityX(int index) {
        return velocityX[index];
    }

    public double velocityY(int index) {
        return velocityY[index];
    }

    public double velocityZ(int index) {
        return velocityZ[index];
    }

    public float age(int index) {
        return age[index];
    }

    public float life(int index) {
        return life[index];
    }

    public float remaining(int index) {
        return life[index] <= 0.0f
                ? 0.0f
                : Math.max(0.0f, Math.min(1.0f, 1.0f - age[index] / life[index]));
    }

    public float size(int index) {
        return size[index];
    }

    public int colorRgb(int index) {
        return colorRgb[index];
    }

    public ParticleType type(int index) {
        int ordinal = types[index] & 0xFF;
        return ordinal < PARTICLE_TYPES.length ? PARTICLE_TYPES[ordinal] : ParticleType.DUST;
    }

    public boolean hasSprite(int index) {
        return hasSprite[index];
    }

    public float uv0U(int index) {
        return uv0U[index];
    }

    public float uv0V(int index) {
        return uv0V[index];
    }

    public float uv1U(int index) {
        return uv1U[index];
    }

    public float uv1V(int index) {
        return uv1V[index];
    }

    public float rotation(int index) {
        return rotation[index];
    }

    public float spin(int index) {
        return spin[index];
    }

    public boolean collides(int index) {
        return collide[index];
    }

    /** 淡入/淡出 Alpha 乘数为 {@code [0, 1]}。 */
    public float alpha(int index) {
        float lifeSeconds = life[index];
        if (lifeSeconds <= 0.0f) {
            return 0.0f;
        }
        float ageSeconds = age[index];
        float fadeIn = Math.min(1.0f, ageSeconds / Math.max(0.001f, lifeSeconds * 0.08f));
        float fadeOut = Math.min(1.0f, Math.max(0.0f, (lifeSeconds - ageSeconds)
                / Math.max(0.001f, lifeSeconds * 0.35f)));
        return Math.max(0.0f, Math.min(1.0f, alphaScale[index] * fadeIn * fadeOut));
    }

    /**
     * 生成一种类型的粒子。当渲染器应使用该类型的后备粒子精灵时，{@code sprite} 可能是 null；所有粒子仍然通过图集渲染纹理。
     */
    public boolean spawnTyped(
            Vec3 position,
            Vec3 velocity,
            float lifeSeconds,
            float sizeValue,
            int colorValue,
            float gravityValue,
            float dragValue,
            ParticleType type,
            AtlasSprite sprite,
            boolean collideWithWorld,
            float spinRadiansPerSecond,
            float alpha) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(type, "type");
        validateCommon(lifeSeconds, sizeValue, colorValue, gravityValue, dragValue, position, velocity);
        if (!Float.isFinite(spinRadiansPerSecond)) {
            throw new IllegalArgumentException("Particle spin must be finite");
        }
        if (!Float.isFinite(alpha) || alpha < 0.0f || alpha > 1.0f) {
            throw new IllegalArgumentException("Particle alpha must be finite and in [0, 1]");
        }
        return spawnInternal(
                position.x(), position.y(), position.z(),
                velocity.x(), velocity.y(), velocity.z(),
                lifeSeconds, sizeValue, colorValue, gravityValue, dragValue,
                type, sprite, collideWithWorld, spinRadiansPerSecond, alpha);
    }

    private static void validateCommon(
            float lifeSeconds,
            float sizeValue,
            int colorValue,
            float gravityValue,
            float dragValue,
            Vec3 position,
            Vec3 velocity) {
        if (!Float.isFinite(lifeSeconds) || lifeSeconds <= 0.0f) {
            throw new IllegalArgumentException("Particle life must be finite and positive");
        }
        if (!Float.isFinite(sizeValue) || sizeValue <= 0.0f) {
            throw new IllegalArgumentException("Particle size must be finite and positive");
        }
        if ((colorValue & ~0xFFFFFF) != 0) {
            throw new IllegalArgumentException(
                    "Particle colour must be 24-bit 0xRRGGBB, got 0x" + Integer.toHexString(colorValue));
        }
        if (!Float.isFinite(gravityValue) || !Float.isFinite(dragValue) || dragValue < 0.0f) {
            throw new IllegalArgumentException("Particle gravity/drag must be finite and drag non-negative");
        }
        if (!finite(position) || !finite(velocity)) {
            throw new IllegalArgumentException("Particle position and velocity must be finite");
        }
    }

    boolean spawnInternal(
            double px, double py, double pz,
            double vx, double vy, double vz,
            float lifeSeconds, float sizeValue, int colorValue,
            float gravityValue, float dragValue,
            ParticleType type, AtlasSprite sprite, boolean collideWithWorld,
            float spinRadiansPerSecond, float alphaScaleValue) {
        if (count >= MAX_PARTICLES) {
            return false;
        }
        int index = count++;
        x[index] = px;
        y[index] = py;
        z[index] = pz;
        velocityX[index] = vx;
        velocityY[index] = vy;
        velocityZ[index] = vz;
        age[index] = 0.0f;
        life[index] = lifeSeconds;
        size[index] = sizeValue;
        rotation[index] = 0.0f;
        spin[index] = spinRadiansPerSecond;
        gravity[index] = gravityValue;
        drag[index] = dragValue;
        colorRgb[index] = colorValue;
        types[index] = (byte) type.ordinal();
        collide[index] = collideWithWorld;
        alphaScale[index] = alphaScaleValue;
        if (sprite != null) {
            hasSprite[index] = true;
            uv0U[index] = sprite.u0();
            uv0V[index] = sprite.v0();
            uv1U[index] = sprite.u1();
            uv1V[index] = sprite.v1();
        } else {
            hasSprite[index] = false;
            uv0U[index] = 0.0f;
            uv0V[index] = 0.0f;
            uv1U[index] = 0.0f;
            uv1V[index] = 0.0f;
        }
        return true;
    }

    /**
     * 将所有粒子推进 {@code deltaSeconds}，并为碰撞标记类型提供可选的廉价世界碰撞；通过将最后一个活动粒子交换到其槽位中来删除过期粒子。
     */
    public int update(float deltaSeconds, Collider collider) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds < 0.0f) {
            throw new IllegalArgumentException(
                    "deltaSeconds must be finite and non-negative, got " + deltaSeconds);
        }
        if (deltaSeconds == 0.0f) {
            return count;
        }
        int index = 0;
        while (index < count) {
            age[index] += deltaSeconds;
            if (age[index] >= life[index]) {
                removeAt(index);
                continue;
            }
            velocityY[index] -= gravity[index] * deltaSeconds;
            double damping = Math.max(0.0, 1.0 - drag[index] * deltaSeconds);
            velocityX[index] *= damping;
            velocityY[index] *= damping;
            velocityZ[index] *= damping;
            x[index] += velocityX[index] * deltaSeconds;
            y[index] += velocityY[index] * deltaSeconds;
            z[index] += velocityZ[index] * deltaSeconds;
            rotation[index] += spin[index] * deltaSeconds;
            if (collider != null && collide[index]) {
                resolveCollision(index, collider);
            }
            index++;
        }
        return count;
    }

    private void resolveCollision(int index, Collider collider) {
        double half = Math.max(0.02, size[index] * 0.5);
        double sampleY = y[index] - half;
        if (velocityY[index] <= 0.0 && collider.solidAt(x[index], sampleY, z[index])) {
            double surface = Math.floor(sampleY) + 1.0 + half;
            if (y[index] < surface + 0.05) {
                y[index] = surface;
            }
            if (velocityY[index] < -0.35) {
                velocityY[index] = -velocityY[index] * 0.28;
                velocityX[index] *= 0.55;
                velocityZ[index] *= 0.55;
            } else {
                velocityY[index] = 0.0;
                velocityX[index] *= 0.35;
                velocityZ[index] *= 0.35;
            }
        }
    }

    private void removeAt(int index) {
        int last = --count;
        if (index != last) {
            x[index] = x[last];
            y[index] = y[last];
            z[index] = z[last];
            velocityX[index] = velocityX[last];
            velocityY[index] = velocityY[last];
            velocityZ[index] = velocityZ[last];
            age[index] = age[last];
            life[index] = life[last];
            size[index] = size[last];
            rotation[index] = rotation[last];
            spin[index] = spin[last];
            gravity[index] = gravity[last];
            drag[index] = drag[last];
            colorRgb[index] = colorRgb[last];
            types[index] = types[last];
            hasSprite[index] = hasSprite[last];
            collide[index] = collide[last];
            alphaScale[index] = alphaScale[last];
            uv0U[index] = uv0U[last];
            uv0V[index] = uv0V[last];
            uv1U[index] = uv1U[last];
            uv1V[index] = uv1V[last];
        }
    }

    public void clear() {
        count = 0;
    }

    /** 生成一个小的低速放置烟雾（类型烟雾后备）。 */
    public int spawnPlacePuff(Vec3 center, int colorRgbValue) {
        return ParticleEmitters.spawnPlacePuff(this, center, colorRgbValue);
    }

    /** 生成步行或冲刺时玩家脚下有细小的地面灰尘。 */
    public int spawnFootstepDust(Vec3 feet, int colorRgbValue, boolean sprinting) {
        return ParticleEmitters.spawnFootstepDust(this, feet, colorRgbValue, sprinting);
    }

    /** 生成当玩家跌落落地时，灰尘会更宽。 */
    public int spawnLandDust(Vec3 feet, float impact, int colorRgbValue) {
        return ParticleEmitters.spawnLandDust(this, feet, impact, colorRgbValue);
    }

    /** 生成向上闪烁，用于物品拾取。 */
    public int spawnPickupSparkle(Vec3 position, int colorRgbValue) {
        return ParticleEmitters.spawnPickupSparkle(this, position, colorRgbValue);
    }

    /** 发出小火焰并升起烟雾，点燃方块。 */
    public int spawnFlameSmoke(Vec3 position, AtlasSprite flameSprite, AtlasSprite smokeSprite) {
        return ParticleEmitters.spawnFlameSmoke(this, position, flameSprite, smokeSprite);
    }

    /** 进入水中时会喷出水花。 */
    public int spawnWaterSplash(Vec3 position, AtlasSprite splashSprite, AtlasSprite dropletSprite) {
        return ParticleEmitters.spawnWaterSplash(this, position, splashSprite, dropletSprite);
    }

    /** 在相机/播放器附近的水中发出气泡。 */
    public int spawnWaterBubble(Vec3 position, AtlasSprite bubbleSprite) {
        return ParticleEmitters.spawnWaterBubble(this, position, bubbleSprite);
    }

    /** 围绕中心点发射环境飘移雪花。 */
    public int spawnAmbientSnow(Vec3 center, AtlasSprite snowSprite, int countValue) {
        return ParticleEmitters.spawnAmbientSnow(this, center, snowSprite, countValue);
    }

    /** 使用方块精灵和硬度标度计数发射方块破碎碎片/着陆爆发。 */
    public int spawnBlockDebris(Vec3 center, AtlasSprite blockSprite, float hardness) {
        return ParticleEmitters.spawnBlockDebris(this, center, blockSprite, hardness);
    }

    private static boolean finite(Vec3 vector) {
        return Double.isFinite(vector.x()) && Double.isFinite(vector.y()) && Double.isFinite(vector.z());
    }

    double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }

    float nextFloat() {
        return (nextLong() >>> 40) / (float) (1L << 24);
    }

    private long nextLong() {
        rngState += 0x9E3779B97F4A7C15L;
        long z = rngState;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
