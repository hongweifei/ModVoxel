package dev.modvoxel.client.effect;

import dev.modvoxel.client.resource.StrictJson;

/**
 * 确定性粒子发射器与玩家粒子参数快照。
 *
 * <p>所有颜色、数量、速度、寿命、尺寸、重力、阻力、旋转和碰撞开关从
 * {@code modvoxel:visual/particles.json} 一次性加载。发射算法、RNG 调用顺序、
 * {@link ParticleSystem} 的存储与模拟契约保持在代码中。</p>
 */
public final class ParticleConfig {

    public static final String RESOURCE = "modvoxel:visual/particles.json";

    private static final ParticleConfig INSTANCE = load();

    /** 颜色循环扰动增量，分别对应索引模 3 的三个分支。 */
    public record Variation(int positive, int negative, int neutral) {
        public int delta(int index) {
            return switch (index % 3) {
                case 0 -> positive;
                case 1 -> negative;
                default -> neutral;
            };
        }
    }

    public record PlacePuff(
            ParticleSystem.ParticleType type,
            int count,
            float speedMin,
            float speedRange,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityYMin,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record FootstepDust(
            ParticleSystem.ParticleType type,
            int countWalk,
            int countSprint,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityXRange,
            float velocityZRange,
            float velocityYMin,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record LandDust(
            ParticleSystem.ParticleType type,
            int countBase,
            float countImpactMultiplier,
            int countMax,
            float speedBase,
            float speedCap,
            float impactSpeedBase,
            float impactSpeedFactor,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityYMin,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record PickupSparkle(
            ParticleSystem.ParticleType type,
            int count,
            float speedMin,
            float speedRange,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityYMin,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record Flame(
            ParticleSystem.ParticleType type,
            float xSpread,
            float yOffset,
            float zSpread,
            float velocityXRange,
            float velocityYMin,
            float velocityYRange,
            float velocityZRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int color,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record Smoke(
            ParticleSystem.ParticleType type,
            float probability,
            float spreadOffset,
            float yOffset,
            float velocityXRange,
            float velocityYMin,
            float velocityYRange,
            float velocityZRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int color,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record FlameSmoke(Flame flame, Smoke smoke) {
    }

    public record WaterSplash(
            ParticleSystem.ParticleType typeEven,
            ParticleSystem.ParticleType typeOdd,
            int count,
            float speedMin,
            float speedRange,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityYMin,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int color,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record WaterBubble(
            ParticleSystem.ParticleType type,
            int count,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityXRange,
            float velocityYMin,
            float velocityYRange,
            float velocityZRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int color,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record AmbientSnow(
            ParticleSystem.ParticleType type,
            float xSpread,
            float yOffset,
            float ySpread,
            float zSpread,
            float velocityXRange,
            float velocityZRange,
            float velocityYBase,
            float velocityYRange,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int color,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record BlockDebris(
            ParticleSystem.ParticleType type,
            int countBase,
            float countHardnessFactor,
            int countMin,
            int countMax,
            float horizontalBase,
            float horizontalRandom,
            float hardnessHorizontalFactor,
            float velocityYMin,
            float velocityYRange,
            float xSpread,
            float ySpread,
            float zSpread,
            float lifeMin,
            float lifeRange,
            float sizeMin,
            float sizeRange,
            int shadeColor,
            float gravity,
            float drag,
            float spinRange,
            float alpha,
            boolean collide) {
    }

    public record Emitters(
            PlacePuff placePuff,
            FootstepDust footstepDust,
            LandDust landDust,
            PickupSparkle pickupSparkle,
            FlameSmoke flameSmoke,
            WaterSplash waterSplash,
            WaterBubble waterBubble,
            AmbientSnow ambientSnow,
            BlockDebris blockDebris) {
    }

    public record Player(
            double footstepDistance,
            float groundSampleOffset,
            float bubbleInterval,
            float splashEyeOffsetY,
            String splashSprite,
            String dropletSprite,
            String bubbleSprite,
            float landingMinFallSpeed,
            float landingImpactMax,
            float landingImpactScale,
            int groundFallbackColor) {
    }

    private final Variation variation;
    private final Emitters emitters;
    private final Player player;

    private ParticleConfig(Variation variation, Emitters emitters, Player player) {
        this.variation = variation;
        this.emitters = emitters;
        this.player = player;
    }

    public static ParticleConfig get() {
        return INSTANCE;
    }

    public Variation variation() {
        return variation;
    }

    public Emitters emitters() {
        return emitters;
    }

    public Player player() {
        return player;
    }

    private static ParticleConfig load() {
        StrictJson.JsonValue root = StrictJson.load(RESOURCE);
        root.requireOnly("variation", "emitters", "player");
        StrictJson.JsonValue variationValue = root.field("variation");
        var values = variationValue.array();
        if (values.size() != 3) {
            throw error(variationValue, "variation must contain exactly 3 increments");
        }
        Variation variation = new Variation(
                values.get(0).integer(), values.get(1).integer(), values.get(2).integer());
        StrictJson.JsonValue emittersValue = root.field("emitters");
        emittersValue.requireOnly(
                "place_puff", "footstep_dust", "land_dust", "pickup_sparkle", "flame_smoke",
                "water_splash", "water_bubble", "ambient_snow", "block_debris");
        Emitters emitters = new Emitters(
                parsePlacePuff(emittersValue.field("place_puff")),
                parseFootstepDust(emittersValue.field("footstep_dust")),
                parseLandDust(emittersValue.field("land_dust")),
                parsePickupSparkle(emittersValue.field("pickup_sparkle")),
                parseFlameSmoke(emittersValue.field("flame_smoke")),
                parseWaterSplash(emittersValue.field("water_splash")),
                parseWaterBubble(emittersValue.field("water_bubble")),
                parseAmbientSnow(emittersValue.field("ambient_snow")),
                parseBlockDebris(emittersValue.field("block_debris")));
        Player player = parsePlayer(root.field("player"));
        return new ParticleConfig(variation, emitters, player);
    }

    private static PlacePuff parsePlacePuff(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "count", "speedMin", "speedRange", "xSpread", "yOffset", "ySpread",
                "zSpread", "velocityYMin", "velocityYRange", "lifeMin", "lifeRange", "sizeMin",
                "sizeRange", "gravity", "drag", "spinRange", "alpha", "collide");
        int count = positiveInt(value.field("count"), "count");
        float speedMin = nonNegative(value.field("speedMin"), "speedMin");
        float speedRange = nonNegative(value.field("speedRange"), "speedRange");
        float xSpread = nonNegative(value.field("xSpread"), "xSpread");
        float yOffset = finite(value.field("yOffset"), "yOffset");
        float ySpread = nonNegative(value.field("ySpread"), "ySpread");
        float zSpread = nonNegative(value.field("zSpread"), "zSpread");
        float velocityYMin = finite(value.field("velocityYMin"), "velocityYMin");
        float velocityYRange = nonNegative(value.field("velocityYRange"), "velocityYRange");
        float lifeMin = positive(value.field("lifeMin"), "lifeMin");
        float lifeRange = nonNegative(value.field("lifeRange"), "lifeRange");
        float sizeMin = positive(value.field("sizeMin"), "sizeMin");
        float sizeRange = nonNegative(value.field("sizeRange"), "sizeRange");
        return new PlacePuff(
                type(value.field("type")), count, speedMin, speedRange, xSpread, yOffset,
                ySpread, zSpread, velocityYMin, velocityYRange, lifeMin, lifeRange, sizeMin,
                sizeRange, finite(value.field("gravity"), "gravity"), nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"), unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static FootstepDust parseFootstepDust(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "countWalk", "countSprint", "xSpread", "yOffset", "ySpread", "zSpread",
                "velocityXRange", "velocityZRange", "velocityYMin", "velocityYRange", "lifeMin",
                "lifeRange", "sizeMin", "sizeRange", "gravity", "drag", "spinRange", "alpha",
                "collide");
        return new FootstepDust(
                type(value.field("type")),
                positiveInt(value.field("countWalk"), "countWalk"),
                positiveInt(value.field("countSprint"), "countSprint"),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                nonNegative(value.field("velocityXRange"), "velocityXRange"),
                nonNegative(value.field("velocityZRange"), "velocityZRange"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static LandDust parseLandDust(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "countBase", "countImpactMultiplier", "countMax", "speedBase", "speedCap",
                "impactSpeedBase", "impactSpeedFactor", "xSpread", "yOffset", "ySpread",
                "zSpread", "velocityYMin", "velocityYRange", "lifeMin", "lifeRange", "sizeMin",
                "sizeRange", "gravity", "drag", "spinRange", "alpha", "collide");
        int countBase = positiveInt(value.field("countBase"), "countBase");
        int countMax = positiveInt(value.field("countMax"), "countMax");
        if (countMax < countBase) {
            throw error(value.field("countMax"), "countMax must be at least countBase");
        }
        return new LandDust(
                type(value.field("type")),
                countBase,
                nonNegative(value.field("countImpactMultiplier"), "countImpactMultiplier"),
                countMax,
                nonNegative(value.field("speedBase"), "speedBase"),
                positive(value.field("speedCap"), "speedCap"),
                nonNegative(value.field("impactSpeedBase"), "impactSpeedBase"),
                nonNegative(value.field("impactSpeedFactor"), "impactSpeedFactor"),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static PickupSparkle parsePickupSparkle(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "count", "speedMin", "speedRange", "xSpread", "yOffset", "ySpread",
                "zSpread", "velocityYMin", "velocityYRange", "lifeMin", "lifeRange", "sizeMin",
                "sizeRange", "gravity", "drag", "spinRange", "alpha", "collide");
        return new PickupSparkle(
                type(value.field("type")),
                positiveInt(value.field("count"), "count"),
                nonNegative(value.field("speedMin"), "speedMin"),
                nonNegative(value.field("speedRange"), "speedRange"),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static FlameSmoke parseFlameSmoke(StrictJson.JsonValue value) {
        value.requireOnly("flame", "smoke");
        StrictJson.JsonValue flameValue = value.field("flame");
        flameValue.requireOnly(
                "type", "xSpread", "yOffset", "zSpread", "velocityXRange", "velocityYMin",
                "velocityYRange", "velocityZRange", "lifeMin", "lifeRange", "sizeMin",
                "sizeRange", "color", "gravity", "drag", "spinRange", "alpha", "collide");
        Flame flame = new Flame(
                type(flameValue.field("type")),
                nonNegative(flameValue.field("xSpread"), "xSpread"),
                finite(flameValue.field("yOffset"), "yOffset"),
                nonNegative(flameValue.field("zSpread"), "zSpread"),
                nonNegative(flameValue.field("velocityXRange"), "velocityXRange"),
                finite(flameValue.field("velocityYMin"), "velocityYMin"),
                nonNegative(flameValue.field("velocityYRange"), "velocityYRange"),
                nonNegative(flameValue.field("velocityZRange"), "velocityZRange"),
                positive(flameValue.field("lifeMin"), "lifeMin"),
                nonNegative(flameValue.field("lifeRange"), "lifeRange"),
                positive(flameValue.field("sizeMin"), "sizeMin"),
                nonNegative(flameValue.field("sizeRange"), "sizeRange"),
                flameValue.field("color").color(),
                finite(flameValue.field("gravity"), "gravity"),
                nonNegative(flameValue.field("drag"), "drag"),
                nonNegative(flameValue.field("spinRange"), "spinRange"),
                unit(flameValue.field("alpha"), "alpha"),
                flameValue.field("collide").bool());
        StrictJson.JsonValue smokeValue = value.field("smoke");
        smokeValue.requireOnly(
                "type", "probability", "spreadOffset", "yOffset", "velocityXRange",
                "velocityYMin", "velocityYRange", "velocityZRange", "lifeMin", "lifeRange",
                "sizeMin", "sizeRange", "color", "gravity", "drag", "spinRange", "alpha",
                "collide");
        Smoke smoke = new Smoke(
                type(smokeValue.field("type")),
                unit(smokeValue.field("probability"), "probability"),
                nonNegative(smokeValue.field("spreadOffset"), "spreadOffset"),
                finite(smokeValue.field("yOffset"), "yOffset"),
                nonNegative(smokeValue.field("velocityXRange"), "velocityXRange"),
                finite(smokeValue.field("velocityYMin"), "velocityYMin"),
                nonNegative(smokeValue.field("velocityYRange"), "velocityYRange"),
                nonNegative(smokeValue.field("velocityZRange"), "velocityZRange"),
                positive(smokeValue.field("lifeMin"), "lifeMin"),
                nonNegative(smokeValue.field("lifeRange"), "lifeRange"),
                positive(smokeValue.field("sizeMin"), "sizeMin"),
                nonNegative(smokeValue.field("sizeRange"), "sizeRange"),
                smokeValue.field("color").color(),
                finite(smokeValue.field("gravity"), "gravity"),
                nonNegative(smokeValue.field("drag"), "drag"),
                nonNegative(smokeValue.field("spinRange"), "spinRange"),
                unit(smokeValue.field("alpha"), "alpha"),
                smokeValue.field("collide").bool());
        return new FlameSmoke(flame, smoke);
    }

    private static WaterSplash parseWaterSplash(StrictJson.JsonValue value) {
        value.requireOnly(
                "typeEven", "typeOdd", "count", "speedMin", "speedRange", "xSpread", "yOffset",
                "ySpread", "zSpread", "velocityYMin", "velocityYRange", "lifeMin", "lifeRange",
                "sizeMin", "sizeRange", "color", "gravity", "drag", "spinRange", "alpha",
                "collide");
        return new WaterSplash(
                type(value.field("typeEven")),
                type(value.field("typeOdd")),
                positiveInt(value.field("count"), "count"),
                nonNegative(value.field("speedMin"), "speedMin"),
                nonNegative(value.field("speedRange"), "speedRange"),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                value.field("color").color(),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static WaterBubble parseWaterBubble(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "count", "xSpread", "yOffset", "ySpread", "zSpread", "velocityXRange",
                "velocityYMin", "velocityYRange", "velocityZRange", "lifeMin", "lifeRange",
                "sizeMin", "sizeRange", "color", "gravity", "drag", "spinRange", "alpha",
                "collide");
        return new WaterBubble(
                type(value.field("type")),
                positiveInt(value.field("count"), "count"),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                nonNegative(value.field("velocityXRange"), "velocityXRange"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                nonNegative(value.field("velocityZRange"), "velocityZRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                value.field("color").color(),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static AmbientSnow parseAmbientSnow(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "xSpread", "yOffset", "ySpread", "zSpread", "velocityXRange",
                "velocityZRange", "velocityYBase", "velocityYRange", "lifeMin", "lifeRange",
                "sizeMin", "sizeRange", "color", "gravity", "drag", "spinRange", "alpha",
                "collide");
        return new AmbientSnow(
                type(value.field("type")),
                nonNegative(value.field("xSpread"), "xSpread"),
                finite(value.field("yOffset"), "yOffset"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                nonNegative(value.field("velocityXRange"), "velocityXRange"),
                nonNegative(value.field("velocityZRange"), "velocityZRange"),
                nonNegative(value.field("velocityYBase"), "velocityYBase"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                value.field("color").color(),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static BlockDebris parseBlockDebris(StrictJson.JsonValue value) {
        value.requireOnly(
                "type", "countBase", "countHardnessFactor", "countMin", "countMax",
                "horizontalBase", "horizontalRandom", "hardnessHorizontalFactor",
                "velocityYMin", "velocityYRange", "xSpread", "ySpread", "zSpread", "lifeMin",
                "lifeRange", "sizeMin", "sizeRange", "shadeColor", "gravity", "drag",
                "spinRange", "alpha", "collide");
        int countBase = positiveInt(value.field("countBase"), "countBase");
        int countMin = positiveInt(value.field("countMin"), "countMin");
        int countMax = positiveInt(value.field("countMax"), "countMax");
        if (countMin > countMax || countBase < countMin || countBase > countMax) {
            throw error(value, "count bounds must satisfy countMin <= countBase <= countMax");
        }
        return new BlockDebris(
                type(value.field("type")),
                countBase,
                nonNegative(value.field("countHardnessFactor"), "countHardnessFactor"),
                countMin,
                countMax,
                nonNegative(value.field("horizontalBase"), "horizontalBase"),
                nonNegative(value.field("horizontalRandom"), "horizontalRandom"),
                nonNegative(value.field("hardnessHorizontalFactor"), "hardnessHorizontalFactor"),
                finite(value.field("velocityYMin"), "velocityYMin"),
                nonNegative(value.field("velocityYRange"), "velocityYRange"),
                nonNegative(value.field("xSpread"), "xSpread"),
                nonNegative(value.field("ySpread"), "ySpread"),
                nonNegative(value.field("zSpread"), "zSpread"),
                positive(value.field("lifeMin"), "lifeMin"),
                nonNegative(value.field("lifeRange"), "lifeRange"),
                positive(value.field("sizeMin"), "sizeMin"),
                nonNegative(value.field("sizeRange"), "sizeRange"),
                value.field("shadeColor").color(),
                finite(value.field("gravity"), "gravity"),
                nonNegative(value.field("drag"), "drag"),
                nonNegative(value.field("spinRange"), "spinRange"),
                unit(value.field("alpha"), "alpha"),
                value.field("collide").bool());
    }

    private static Player parsePlayer(StrictJson.JsonValue value) {
        value.requireOnly(
                "footstepDistance", "groundSampleOffset", "bubbleInterval", "splashEyeOffsetY", "splashSprite",
                "dropletSprite", "bubbleSprite", "landingMinFallSpeed", "landingImpactMax",
                "landingImpactScale", "groundFallbackColor");
        return new Player(
                positive(value.field("footstepDistance"), "footstepDistance"),
                nonNegative(value.field("groundSampleOffset"), "groundSampleOffset"),
                positive(value.field("bubbleInterval"), "bubbleInterval"),
                finite(value.field("splashEyeOffsetY"), "splashEyeOffsetY"),
                nonEmpty(value.field("splashSprite")),
                nonEmpty(value.field("dropletSprite")),
                nonEmpty(value.field("bubbleSprite")),
                nonNegative(value.field("landingMinFallSpeed"), "landingMinFallSpeed"),
                nonNegative(value.field("landingImpactMax"), "landingImpactMax"),
                nonNegative(value.field("landingImpactScale"), "landingImpactScale"),
                value.field("groundFallbackColor").color());
    }

    private static ParticleSystem.ParticleType type(StrictJson.JsonValue value) {
        String name = value.string();
        try {
            return ParticleSystem.ParticleType.valueOf(name);
        } catch (IllegalArgumentException invalid) {
            throw error(value, "unknown particle type '" + name + "'");
        }
    }

    private static String nonEmpty(StrictJson.JsonValue value) {
        String text = value.string();
        if (text.isEmpty()) {
            throw error(value, "value must not be empty");
        }
        return text;
    }

    private static float unit(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result < 0.0f || result > 1.0f) {
            throw error(value, name + " must be finite and in [0, 1]");
        }
        return result;
    }

    private static float positive(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result <= 0.0f) {
            throw error(value, name + " must be finite and positive");
        }
        return result;
    }

    private static float nonNegative(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result) || result < 0.0f) {
            throw error(value, name + " must be finite and non-negative");
        }
        return result;
    }

    private static float finite(StrictJson.JsonValue value, String name) {
        float result = value.decimal();
        if (!Float.isFinite(result)) {
            throw error(value, name + " must be finite");
        }
        return result;
    }

    private static int positiveInt(StrictJson.JsonValue value, String name) {
        int result = value.integer();
        if (result <= 0) {
            throw error(value, name + " must be positive");
        }
        return result;
    }

    private static IllegalStateException error(StrictJson.JsonValue value, String detail) {
        return new IllegalStateException(
                "Invalid resource '" + value.resourceId() + "' at " + value.path() + ": " + detail);
    }
}
