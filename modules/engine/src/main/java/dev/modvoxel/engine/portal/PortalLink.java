package dev.modvoxel.engine.portal;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.registry.RegistryType;

import java.util.Objects;

/**
 * 有向维度传送链接。每条链接声明源维度、目标维度、传送门/框架方块、坐标倍率和冷却。
 *
 * <p>坐标倍率作用于目标坐标：主世界进入下界使用 {@code 1/8}，下界返回主世界使用 {@code 8}。
 * 链接按注册表 id 排序匹配，因此同源维度的下界门与末地门由传送门方块区分。</p>
 */
public record PortalLink(
        ResourceLocation sourceDimension,
        ResourceLocation targetDimension,
        ResourceLocation portalBlock,
        ResourceLocation frameBlock,
        double coordinateMultiplier,
        int cooldownTicks,
        int searchRadius,
        boolean buildReturnPortal) {

    /** 传送链接注册表类型。 */
    public static final RegistryType<PortalLink> REGISTRY_TYPE =
            RegistryType.of("modvoxel", "portal_link");

    public PortalLink {
        Objects.requireNonNull(sourceDimension, "sourceDimension");
        Objects.requireNonNull(targetDimension, "targetDimension");
        Objects.requireNonNull(portalBlock, "portalBlock");
        Objects.requireNonNull(frameBlock, "frameBlock");
        if (!Double.isFinite(coordinateMultiplier) || coordinateMultiplier <= 0.0) {
            throw new IllegalArgumentException(
                    "Portal coordinate multiplier must be positive and finite, got " + coordinateMultiplier);
        }
        if (cooldownTicks < 0 || cooldownTicks > 100_000) {
            throw new IllegalArgumentException("Portal cooldown ticks must be in [0, 100000], got " + cooldownTicks);
        }
        if (searchRadius < 0 || searchRadius > 64) {
            throw new IllegalArgumentException("Portal search radius must be in [0, 64], got " + searchRadius);
        }
        if (sourceDimension.equals(targetDimension)) {
            throw new IllegalArgumentException("Portal link source and target dimensions must differ");
        }
    }
}
