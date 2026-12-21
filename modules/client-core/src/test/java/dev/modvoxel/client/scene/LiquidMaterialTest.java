package dev.modvoxel.client.scene;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockSettings;
import dev.modvoxel.api.content.Fluid;
import dev.modvoxel.api.content.FluidSettings;
import dev.modvoxel.api.registry.GameRegistry;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.world.LiquidAppearance;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.render.texture.AtlasSprite;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 数据驱动的液体材质描述符，打包的着色器表格和自定义流体渲染。 */
class LiquidMaterialTest {

    private static final ResourceLocation WATER_ID = ResourceLocation.of("test", "water");
    private static final ResourceLocation LAVA_ID = ResourceLocation.of("test", "lava");
    private static final ResourceLocation SLIME_ID = ResourceLocation.of("test", "slime");
    private static final ResourceLocation PLASMA_ID = ResourceLocation.of("test", "plasma");

    private static Block liquidBlock(int lightEmission) {
        return new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).liquid(true).breakable(false)
                .lightEmission(lightEmission).build());
    }

    @Test
    void materialDescriptorsTablesAndClockDeriveFromFluidMetadata() {
        materialDescriptorDerivesFlowAndFeatureFlagsFromFluidSettings();
        materialTablePacksStripOrderAndEnforcesLimit();
        animationClockIsDeterministicAndValidated();
    }

    @Test
    void atlasLimitsAndCustomFluidRenderingFollowMetadata() {
        atlasRejectsMoreLiquidGroupsThanShaderTableSupports();
        customFluidRendersFromFluidMetadataWithoutEngineEdits();
    }

    private void materialDescriptorDerivesFlowAndFeatureFlagsFromFluidSettings() {
        Block waterBlock = liquidBlock(0);
        Block lavaBlock = liquidBlock(15);
        Fluid waterFluid = new Fluid(WATER_ID, FluidSettings.builder()
                .fogColor(0x1F4F9A).fogDensity(0.15).tint(0x3F76E4).translucent(true)
                .viscosity(1.0).lightEmission(0).build());
        Fluid lavaFluid = new Fluid(LAVA_ID, FluidSettings.builder()
                .fogColor(0xD45A12).fogDensity(0.55).tint(0xD45A12).translucent(false)
                .viscosity(3.0).lightEmission(15).build());
        LiquidAppearance water = LiquidAppearance.forBlock(waterBlock, waterFluid, WATER_ID);
        LiquidAppearance lava = LiquidAppearance.forBlock(lavaBlock, lavaFluid, LAVA_ID);
        LiquidMaterial waterMaterial = LiquidMaterial.from(water, waterFluid);
        LiquidMaterial lavaMaterial = LiquidMaterial.from(lava, lavaFluid);

        assertEquals(LiquidAppearance.WATER_GROUP, waterMaterial.groupId());
        assertEquals(0.62f, waterMaterial.opacity(), 1.0e-6f);
        assertEquals(0.0f, waterMaterial.emission(), 1.0e-6f);
        assertTrue(waterMaterial.translucent());
        assertTrue(waterMaterial.hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));
        assertTrue(waterMaterial.shimmerEnabled());
        assertTrue(waterMaterial.hasFeature(LiquidMaterial.FEATURE_SHIMMER));
        assertTrue(waterMaterial.causticsEnabled());
        assertTrue(waterMaterial.hasFeature(LiquidMaterial.FEATURE_CAUSTICS));
        assertTrue(waterMaterial.hasFeature(LiquidMaterial.FEATURE_DISTANCE_FADE));
        assertFalse(waterMaterial.hasFeature(LiquidMaterial.FEATURE_EMISSIVE));
        assertFalse(waterMaterial.hasFeature(LiquidMaterial.FEATURE_HEAT_HAZE));
        assertTrue(waterMaterial.flowScale() > 0.0f && waterMaterial.flowSpeed() > 0.0f);
        assertTrue(waterMaterial.flowScale() <= 0.20f,
                "water tiles must span several blocks to avoid dense repeated scan-line patterns");
        float worldDrift = waterMaterial.flowSpeed() / waterMaterial.flowScale();
        assertTrue(worldDrift > 0.0f && worldDrift <= 0.12f,
                "world-space water drift must stay gentle and continuous");

        assertEquals(LiquidAppearance.LAVA_GROUP, lavaMaterial.groupId());
        assertEquals(1.0f, lavaMaterial.opacity(), 1.0e-6f);
        assertEquals(1.0f, lavaMaterial.emission(), 1.0e-6f);
        assertTrue(lavaMaterial.emissive());
        assertTrue(lavaMaterial.hasFeature(LiquidMaterial.FEATURE_EMISSIVE));
        assertTrue(lavaMaterial.heatHazeEnabled());
        assertTrue(lavaMaterial.hasFeature(LiquidMaterial.FEATURE_HEAT_HAZE));
        assertFalse(lavaMaterial.hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));
        assertFalse(lavaMaterial.hasFeature(LiquidMaterial.FEATURE_SHIMMER));
        assertFalse(lavaMaterial.hasFeature(LiquidMaterial.FEATURE_CAUSTICS));
        assertTrue(lavaMaterial.pulseStrength() > 0.0f && lavaMaterial.pulseSpeed() > 0.0f);
        assertTrue(lavaMaterial.heatHazeStrength() > 0.0f);

        // 粘度由数据驱动：越稠流体流动越慢。
        Fluid thin = new Fluid(SLIME_ID, FluidSettings.builder()
                .fogColor(0x224422).fogDensity(0.2).tint(0x33CC77).translucent(true)
                .viscosity(0.5).lightEmission(0).build());
        Fluid thick = new Fluid(SLIME_ID, FluidSettings.builder()
                .fogColor(0x224422).fogDensity(0.2).tint(0x33CC77).translucent(true)
                .viscosity(6.0).lightEmission(0).build());
        LiquidMaterial thinMaterial = LiquidMaterial.from(
                LiquidAppearance.forBlock(liquidBlock(0), thin, SLIME_ID), thin);
        LiquidMaterial thickMaterial = LiquidMaterial.from(
                LiquidAppearance.forBlock(liquidBlock(0), thick, SLIME_ID), thick);
        assertEquals(SLIME_ID, thinMaterial.groupId());
        assertTrue(thinMaterial.flowScale() > thickMaterial.flowScale());
        assertTrue(thinMaterial.flowSpeed() > thickMaterial.flowSpeed());
        assertTrue(thinMaterial.hasFeature(LiquidMaterial.FEATURE_CAUSTICS));

        // 发射不透明度来自流体元数据，不依赖硬编码的流体 id。
        Fluid plasmaFluid = new Fluid(PLASMA_ID, FluidSettings.builder()
                .fogColor(0xAA2200).fogDensity(0.7).tint(0xCC6600).translucent(false)
                .viscosity(2.0).lightEmission(15).build());
        LiquidMaterial plasma = LiquidMaterial.from(
                LiquidAppearance.forBlock(liquidBlock(0), plasmaFluid, PLASMA_ID), plasmaFluid);
        assertEquals(PLASMA_ID, plasma.groupId());
        assertEquals(1.0f, plasma.opacity(), 1.0e-6f);
        assertEquals(1.0f, plasma.emission(), 1.0e-6f);
        assertTrue(plasma.hasFeature(LiquidMaterial.FEATURE_EMISSIVE));
        assertTrue(plasma.hasFeature(LiquidMaterial.FEATURE_HEAT_HAZE));
        assertFalse(plasma.hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));
    }

    private void materialTablePacksStripOrderAndEnforcesLimit() {
        LiquidMaterial water = LiquidMaterial.from(
                LiquidAppearance.forBlockId(WATER_ID), null);
        LiquidMaterial lava = LiquidMaterial.from(
                LiquidAppearance.forBlockId(LAVA_ID), null);
        LiquidMaterial custom = LiquidMaterial.from(
                LiquidAppearance.forBlockId(SLIME_ID), null);
        LiquidMaterialTable table = new LiquidMaterialTable(List.of(water, lava, custom));
        assertEquals(3, table.size());
        assertEquals(water, table.material(0));
        assertEquals(lava, table.find(LiquidAppearance.LAVA_GROUP).orElseThrow());
        assertEquals(custom, table.find(SLIME_ID).orElseThrow());
        assertTrue(table.find(ResourceLocation.of("test", "absent")).isEmpty());
        assertEquals(LiquidMaterialTable.VECTOR_FLOATS, table.uniformA().length);
        assertEquals(LiquidMaterialTable.VECTOR_FLOATS, table.uniformB().length);
        assertEquals(LiquidMaterialTable.VECTOR_FLOATS, table.uniformC().length);
        assertEquals(LiquidMaterialTable.UNIFORM_FLOATS, table.uniformData().length);

        int offset = 0;
        assertEquals(water.flowScale(), table.uniformA()[offset], 1.0e-6f);
        assertEquals(water.flowSpeed(), table.uniformA()[offset + 1], 1.0e-6f);
        assertEquals(water.opacity(), table.uniformA()[offset + 2], 1.0e-6f);
        assertEquals(water.emission(), table.uniformA()[offset + 3], 1.0e-6f);
        assertEquals(water.pulseStrength(), table.uniformB()[offset], 1.0e-6f);
        assertEquals(water.pulseSpeed(), table.uniformB()[offset + 1], 1.0e-6f);
        assertEquals(water.shimmerStrength(), table.uniformB()[offset + 2], 1.0e-6f);
        assertEquals(water.causticStrength(), table.uniformB()[offset + 3], 1.0e-6f);
        assertEquals(water.heatHazeStrength(), table.uniformC()[offset], 1.0e-6f);
        assertEquals(water.animationFps(), table.uniformC()[offset + 1], 1.0e-6f);
        assertEquals((float) water.featureFlags(), table.uniformC()[offset + 2], 1.0e-6f);

        float[] packed = table.uniformData();
        assertEquals(3.0f, packed[0], 0.0f);
        assertEquals(water.flowScale(), packed[LiquidMaterialTable.OFFSET_A], 1.0e-6f);
        assertEquals(water.pulseStrength(), packed[LiquidMaterialTable.OFFSET_B], 1.0e-6f);
        assertEquals(water.heatHazeStrength(), packed[LiquidMaterialTable.OFFSET_C], 1.0e-6f);
        assertEquals(lava.flowScale(), table.uniformA()[4], 1.0e-6f);

        LiquidMaterialTable empty = LiquidMaterialTable.empty();
        assertEquals(0, empty.size());
        assertEquals(0.0f, empty.uniformData()[0], 0.0f);
        assertTrue(empty.find(WATER_ID).isEmpty());

        List<LiquidMaterial> max = new ArrayList<>();
        for (int index = 0; index < LiquidMaterialTable.MAX_MATERIALS; index++) {
            max.add(LiquidMaterial.from(
                    LiquidAppearance.forBlockId(ResourceLocation.of("test", "fluid" + index)), null));
        }
        assertEquals(LiquidMaterialTable.MAX_MATERIALS, new LiquidMaterialTable(max).size());
        max.add(LiquidMaterial.from(
                LiquidAppearance.forBlockId(ResourceLocation.of("test", "too_many")), null));
        assertThrows(IllegalArgumentException.class, () -> new LiquidMaterialTable(max));
    }

    private void animationClockIsDeterministicAndValidated() {
        assertEquals(0.0f, LiquidAnimationClock.timeSeconds(0), 0.0f);
        assertEquals(1.0f, LiquidAnimationClock.timeSeconds(60), 1.0e-6f);
        assertEquals(1.25f, LiquidAnimationClock.timeSeconds(75), 1.0e-6f);
        assertEquals(4.0f, LiquidAnimationClock.timeSeconds(120, 30.0f), 1.0e-6f);
        assertEquals(6.0f, LiquidAnimationClock.phase(1.0f, 6.0f, 8), 1.0e-6f);
        assertEquals(1.0f, LiquidAnimationClock.phase(1.5f, 6.0f, 8), 1.0e-6f);
        assertThrows(IllegalArgumentException.class, () -> LiquidAnimationClock.timeSeconds(-1));
        assertThrows(IllegalArgumentException.class,
                () -> LiquidAnimationClock.timeSeconds(1, 0.0f));
        assertThrows(IllegalArgumentException.class,
                () -> LiquidAnimationClock.phase(1.0f, 6.0f, 1));
    }

    private void atlasRejectsMoreLiquidGroupsThanShaderTableSupports() {
        GameRegistry registry = new GameRegistry();
        for (int index = 0; index <= LiquidMaterialTable.MAX_MATERIALS; index++) {
            registry.register(Registries.BLOCK,
                    ResourceLocation.of("test", "fluid" + index), liquidBlock(0));
        }
        registry.freeze();
        assertThrows(IllegalStateException.class, () -> ProceduralAtlas.generate(
                registry.registry(Registries.BLOCK), registry.registry(Registries.ENTITY_TYPE),
                registry.registry(Registries.ITEM)));
    }

    private void customFluidRendersFromFluidMetadataWithoutEngineEdits() {
        GameRegistry registry = new GameRegistry();
        ResourceLocation airId = ResourceLocation.of("test", "air");
        ResourceLocation stoneId = ResourceLocation.of("test", "stone");
        ResourceLocation slimeId = ResourceLocation.of("test", "slime");
        ResourceLocation plasmaId = ResourceLocation.of("test", "plasma");
        Block air = new Block(BlockSettings.builder()
                .solid(false).fullCube(false).opaque(false).replaceable(true).breakable(false).build());
        Block stone = new Block(BlockSettings.builder().build());
        Block slimeBlock = liquidBlock(0);
        Block plasmaBlock = liquidBlock(0);
        registry.register(Registries.BLOCK, airId, air);
        registry.register(Registries.BLOCK, stoneId, stone);
        registry.register(Registries.BLOCK, slimeId, slimeBlock);
        registry.register(Registries.BLOCK, plasmaId, plasmaBlock);
        Fluid slime = new Fluid(slimeId, FluidSettings.builder()
                .fogColor(0x1B4A2A).fogDensity(0.3).tint(0x22CC55).translucent(true)
                .viscosity(1.4).lightEmission(0).build());
        Fluid plasma = new Fluid(plasmaId, FluidSettings.builder()
                .fogColor(0xAA2200).fogDensity(0.7).tint(0xCC6600).translucent(false)
                .viscosity(2.0).lightEmission(15).build());
        registry.register(Registries.FLUID, slimeId, slime);
        registry.register(Registries.FLUID, plasmaId, plasma);
        registry.freeze();

        ProceduralAtlas atlas = ProceduralAtlas.generate(
                registry.registry(Registries.BLOCK), registry.registry(Registries.FLUID),
                registry.registry(Registries.ENTITY_TYPE), registry.registry(Registries.ITEM));
        LiquidMaterialTable table = atlas.liquidMaterialTable();
        assertEquals(2, table.size());
        LiquidMaterial slimeMaterial = atlas.liquidMaterialForBlock(slimeId).orElseThrow();
        LiquidMaterial plasmaMaterial = atlas.liquidMaterialForBlock(plasmaId).orElseThrow();
        assertEquals(slimeId, slimeMaterial.groupId());
        assertEquals(plasmaId, plasmaMaterial.groupId());
        assertTrue(slimeMaterial.hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));
        assertTrue(slimeMaterial.hasFeature(LiquidMaterial.FEATURE_CAUSTICS));
        assertTrue(plasmaMaterial.hasFeature(LiquidMaterial.FEATURE_EMISSIVE));
        assertTrue(plasmaMaterial.hasFeature(LiquidMaterial.FEATURE_HEAT_HAZE));
        assertFalse(plasmaMaterial.hasFeature(LiquidMaterial.FEATURE_TRANSLUCENT));

        int slimeAverage = averageColor(atlas, atlas.liquidAnimation(slimeId).orElseThrow().frameSpriteId(0));
        int plasmaAverage = averageColor(atlas, atlas.liquidAnimation(plasmaId).orElseThrow().frameSpriteId(0));
        assertTrue(green(slimeAverage) > red(slimeAverage) && green(slimeAverage) > blue(slimeAverage),
                "custom translucent fluid palette follows FluidSettings.tint");
        assertTrue(red(plasmaAverage) > blue(plasmaAverage) * 2,
                "custom emissive fluid palette follows FluidSettings.tint");
    }

    private static int averageColor(ProceduralAtlas atlas, ResourceLocation spriteId) {
        AtlasSprite sprite = atlas.sprite(spriteId);
        byte[] pixels = atlas.textureData().pixels();
        int originX = Math.round(sprite.u0() * atlas.width());
        int originY = Math.round(sprite.v0() * atlas.height());
        long red = 0;
        long green = 0;
        long blue = 0;
        for (int y = 0; y < ProceduralAtlas.TILE_SIZE; y++) {
            for (int x = 0; x < ProceduralAtlas.TILE_SIZE; x++) {
                int offset = ((originY + y) * atlas.width() + originX + x) * 4;
                red += pixels[offset] & 0xFF;
                green += pixels[offset + 1] & 0xFF;
                blue += pixels[offset + 2] & 0xFF;
            }
        }
        int count = ProceduralAtlas.TILE_SIZE * ProceduralAtlas.TILE_SIZE;
        return ((int) (red / count) << 16) | ((int) (green / count) << 8) | (int) (blue / count);
    }

    private static int red(int rgb) {
        return (rgb >>> 16) & 0xFF;
    }

    private static int green(int rgb) {
        return (rgb >>> 8) & 0xFF;
    }

    private static int blue(int rgb) {
        return rgb & 0xFF;
    }
}
