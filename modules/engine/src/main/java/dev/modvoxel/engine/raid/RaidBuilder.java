package dev.modvoxel.engine.raid;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.event.Event;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 模组填充袭击波次的构建器。由 {@link RaidCreateEvent} 提供；内容模组声明每波的灾厄村民类型、
 * 受保护防守方类型与村庄半径。引擎不硬编码具体生物或方块路径。
 */
public final class RaidBuilder {

    public static final int MAX_WAVES = 16;
    public static final int MAX_RAIDERS_PER_WAVE = 64;
    public static final int MAX_TOTAL_RAIDERS = 512;
    public static final int MAX_DEFENDER_TYPES = 8;
    public static final double MIN_RADIUS = 8.0;
    public static final double MAX_RADIUS = 256.0;

    private final List<List<ResourceLocation>> waves = new ArrayList<>();
    private final List<ResourceLocation> defenderTypes = new ArrayList<>();
    private double radius = 48.0;

    public RaidBuilder addWave(List<ResourceLocation> raiderTypes) {
        Objects.requireNonNull(raiderTypes, "raiderTypes");
        if (waves.size() >= MAX_WAVES) {
            throw new IllegalStateException("Raid cannot contain more than " + MAX_WAVES + " waves");
        }
        if (raiderTypes.isEmpty() || raiderTypes.size() > MAX_RAIDERS_PER_WAVE) {
            throw new IllegalArgumentException(
                    "Raid wave size must be in [1, " + MAX_RAIDERS_PER_WAVE
                            + "], got " + raiderTypes.size());
        }
        List<ResourceLocation> copy = new ArrayList<>(raiderTypes.size());
        long total = copy.size();
        for (List<ResourceLocation> existing : waves) {
            total += existing.size();
        }
        if (total > MAX_TOTAL_RAIDERS) {
            throw new IllegalArgumentException(
                    "Raid would exceed " + MAX_TOTAL_RAIDERS + " total raiders");
        }
        for (ResourceLocation id : raiderTypes) {
            if (id == null) {
                throw new IllegalArgumentException("Raider type ids must not contain null");
            }
            copy.add(id);
        }
        waves.add(List.copyOf(copy));
        return this;
    }

    public RaidBuilder addWave(ResourceLocation... raiderTypes) {
        Objects.requireNonNull(raiderTypes, "raiderTypes");
        return addWave(List.of(raiderTypes));
    }

    public RaidBuilder addDefenderType(ResourceLocation defenderType) {
        Objects.requireNonNull(defenderType, "defenderType");
        if (!defenderTypes.contains(defenderType)) {
            if (defenderTypes.size() >= MAX_DEFENDER_TYPES) {
                throw new IllegalStateException(
                        "Raid cannot contain more than " + MAX_DEFENDER_TYPES + " defender types");
            }
            defenderTypes.add(defenderType);
        }
        return this;
    }

    public RaidBuilder radius(double radius) {
        if (!Double.isFinite(radius) || radius < MIN_RADIUS || radius > MAX_RADIUS) {
            throw new IllegalArgumentException(
                    "Raid radius must be finite and in [" + MIN_RADIUS + ", " + MAX_RADIUS
                            + "], got " + radius);
        }
        this.radius = radius;
        return this;
    }

    public double radius() {
        return radius;
    }

    public List<List<ResourceLocation>> waves() {
        List<List<ResourceLocation>> copy = new ArrayList<>(waves.size());
        for (List<ResourceLocation> wave : waves) {
            copy.add(List.copyOf(wave));
        }
        return List.copyOf(copy);
    }

    public List<ResourceLocation> defenderTypes() {
        return List.copyOf(defenderTypes);
    }

    /** 内部快照，供引擎在事件结束后冻结构建器。 */
    RaidBuilder copy() {
        RaidBuilder copy = new RaidBuilder();
        copy.radius = radius;
        for (List<ResourceLocation> wave : waves) {
            copy.addWave(wave);
        }
        for (ResourceLocation defender : defenderTypes) {
            copy.addDefenderType(defender);
        }
        return copy;
    }
}
