package dev.modvoxel.client.world;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.client.world.BlockVisuals.FaceSprites;
import dev.modvoxel.client.world.BlockVisuals.ShapeBox;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.modvoxel.client.world.BlockFixtureShapes.*;
import static dev.modvoxel.client.world.BlockOpeningShapes.*;
import static dev.modvoxel.client.world.BlockPlantShapes.*;
import static dev.modvoxel.client.world.BlockShapeGeometry.*;

/** 从状态属性和方块设置派生通用多框方块几何体。 */
final class BlockShapeFactory {

    private BlockShapeFactory() {
    }

    static List<ShapeBox> buildBoxes(
            ResourceLocation blockId,
            BlockState state,
            BlockSettings settings,
            boolean empty,
            FaceSprites sprites,
            Fluid fluid) {
        if (empty) {
            return List.of();
        }
        Map<String, Object> values = state.values();
        String path = blockId.path().toLowerCase(Locale.ROOT);

        List<ShapeBox> redstone = BlockRedstoneShapes.build(path, values, sprites);
        if (redstone != null) {
            return redstone;
        }

        // 板：类型=BOTTOM/TOP/DOUBLE。
        Object typeValue = values.get("type");
        if (typeValue != null) {
            String type = String.valueOf(typeValue).toUpperCase(Locale.ROOT);
            if (type.equals("BOTTOM") || type.equals("TOP") || type.equals("DOUBLE")) {
                if (type.equals("BOTTOM")) {
                    return List.of(box(0, 0, 0, 1, 0.5f, 1, sprites));
                }
                if (type.equals("TOP")) {
                    return List.of(box(0, 0.5f, 0, 1, 1, 1, sprites));
                }
                return List.of(box(0, 0, 0, 1, 1, 1, sprites));
            }
        }

        if (isDoor(path, values)) {
            return doorBoxes(values, sprites);
        }
        if (isTrapdoor(path, values)) {
            return trapdoorBoxes(values, sprites);
        }
        if (isFenceGate(path, values)) {
            return fenceGateBoxes(values, sprites);
        }
        if (isStairs(path, values)) {
            return stairBoxes(values, sprites);
        }
        if (isWall(path, values)) {
            return wallBoxes(values, sprites);
        }
        if (isFence(path, values)) {
            return fenceBoxes(values, sprites);
        }
        if (hasToken(path, "sign")) {
            return signBoxes(path, values, sprites);
        }
        if (hasToken(path, "icicle") || values.containsKey("part") && isIciclePart(values.get("part"))) {
            return icicleBoxes(values, sprites);
        }
        if (hasToken(path, "crystal") && values.containsKey("facing") && !settings.fullCube()) {
            return crystalBoxes(values, sprites);
        }
        if (hasToken(path, "carpet")) {
            return List.of(box(0, 0, 0, 1, 0.0625f, 1, sprites));
        }
        if (values.get("layers") instanceof Integer layers) {
            float height = Math.max(1, Math.min(8, layers)) / 8.0f;
            return List.of(box(0, 0, 0, 1, height, 1, sprites));
        }
        if (hasToken(path, "pressure_plate") || path.contains("pressure_plate")) {
            boolean powered = booleanValue(values.get("powered"), false);
            float height = powered ? 0.03125f : 0.0625f;
            return List.of(box(0.0625f, 0, 0.0625f, 0.9375f, height, 0.9375f, sprites));
        }
        if (hasToken(path, "button")) {
            return buttonBoxes(values, sprites);
        }
        if (hasToken(path, "chain")) {
            return chainBoxes(values, sprites);
        }
        if (hasToken(path, "lantern")) {
            return lanternBoxes(values, sprites);
        }
        if (hasToken(path, "bars") || hasToken(path, "pane")) {
            return paneBoxes(values, sprites);
        }
        if (hasToken(path, "candle")) {
            return candleBoxes(values, sprites);
        }
        if (hasToken(path, "bed")) {
            return bedBoxes(values, sprites);
        }
        if (hasToken(path, "chest")) {
            return List.of(box(0.0625f, 0, 0.0625f, 0.9375f, 0.875f, 0.9375f, sprites));
        }
        if (hasToken(path, "barrel")) {
            return List.of(box(0.0625f, 0, 0.0625f, 0.9375f, 1, 0.9375f, sprites));
        }
        if (hasToken(path, "stonecutter")) {
            return List.of(
                    box(0, 0, 0, 1, 0.5f, 1, sprites),
                    box(0.0625f, 0.5f, 0.0625f, 0.9375f, 0.75f, 0.9375f, sprites));
        }
        if (!settings.fullCube() && isPlantPath(path)) {
            return plantBoxes(path, state, values, sprites);
        }

        // 液体：状态高度表面盒（与 engine FluidState 一致的流动/下落高度）。
        if (settings.liquid()) {
            float height = LiquidState.surfaceHeight(state, fluid);
            if (!(height > 0.0f)) {
                height = LiquidState.FULL_HEIGHT;
            }
            return List.of(box(0, 0, 0, 1, height, 1, sprites));
        }
        // 发光非固体方块（火把、灯笼）：小柱子。
        if (!settings.solid() && settings.lightEmission() > 0) {
            return List.of(box(0.375f, 0, 0.375f, 0.625f, 0.75f, 0.625f, sprites));
        }
        return List.of(box(0, 0, 0, 1, 1, 1, sprites));
    }

    static boolean booleanValue(Object value, boolean fallback) {
        return BlockShapeGeometry.booleanValue(value, fallback);
    }
}
