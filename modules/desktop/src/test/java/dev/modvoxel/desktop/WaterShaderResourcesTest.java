package dev.modvoxel.desktop;

import dev.modvoxel.desktop.client.ShaderResources;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证桌面 GL 和 Vulkan 水着色器并承诺 SPIR-V 保持同步。 */
class WaterShaderResourcesTest {

    @Test
    void waterShadersKeepLiquidSamplingContractAcrossGlVulkanAndCommittedSpirv() throws IOException {
        glTerrainFragmentFiltersWaterWithBilinearAndFootprintMipAverage();
        vulkanTerrainSourceCarriesTheSameGeneralLiquidSamplingContract();
        committedVulkanTerrainSpirvHasValidMagicAndSize();
    }

    private void glTerrainFragmentFiltersWaterWithBilinearAndFootprintMipAverage() {
        String source = ShaderResources.loadText("modvoxel:shaders/gl/terrain.frag");
        assertTrue(source.contains("sampleLiquidTileLod0"));
        assertTrue(source.contains("mod(base, tilePixels)"));
        assertTrue(source.contains("textureLod(uAtlas, frameOrigin + (p00 + 0.5) * atlasTexel, 0.0)"));
        assertTrue(source.contains("dFdx(flowUv)") && source.contains("dFdy(flowUv)"));
        assertFalse(source.contains("dFdx(tiledUv)"));
        assertTrue(source.contains("averageLod"));
        assertTrue(source.contains("textureLod(uAtlas, frameAOrigin + tile * 0.5, averageLod)"));
        assertTrue(source.contains("textureLod(uAtlas, frameBOrigin + tile * 0.5, averageLod)"));
        assertTrue(source.contains("warp * 0.09"));
        assertFalse(source.contains("textureLod(uAtlas, uvA, 0.0)"));
        assertTrue(source.contains("vGreedy < 0.5"));
        assertTrue(source.contains("uUnderwater"));
        assertTrue(source.contains("floor(strip.x / uWaterFrames + 0.0001)"));
        assertTrue(source.contains("groupOrigin"));
        assertTrue(source.contains("pulse"));
        assertTrue(source.contains("daylightFactor = mix(daylightFactor, 1.0, glow)"));
        assertTrue(source.contains("uLiquidMaterialCount"));
        assertTrue(source.contains("uLiquidA[32]"));
        assertTrue(source.contains("uLiquidB[32]"));
        assertTrue(source.contains("uLiquidC[32]"));
        assertTrue(source.contains("vWorldPos"));
        assertTrue(source.contains("heatHaze"));
        assertTrue(source.contains("liquidShimmer"));
        assertTrue(source.contains("liquidCaustic"));
        assertTrue(source.contains("gl_FrontFacing"));
        assertTrue(source.contains("!gl_FrontFacing && uUnderwater <= 0.0"));
    }

    private void vulkanTerrainSourceCarriesTheSameGeneralLiquidSamplingContract() throws IOException {
        Path source = Path.of("shaders/vulkan/terrain.frag");
        String text = Files.readString(source);
        assertTrue(text.contains("floor(strip.x / frames + 0.0001)"));
        assertTrue(text.contains("sampleLiquidTileLod0"));
        assertTrue(text.contains("mod(base, tilePixels)"));
        assertTrue(text.contains("textureLod(uAtlas, frameOrigin + (p00 + 0.5) * atlasTexel, 0.0)"));
        assertTrue(text.contains("dFdx(flowUv)") && text.contains("dFdy(flowUv)"));
        assertFalse(text.contains("dFdx(tiledUv)"));
        assertTrue(text.contains("averageLod"));
        assertTrue(text.contains("textureLod(uAtlas, frameAOrigin + tile * 0.5, averageLod)"));
        assertTrue(text.contains("textureLod(uAtlas, frameBOrigin + tile * 0.5, averageLod)"));
        assertTrue(text.contains("warp * 0.09"));
        assertFalse(text.contains("textureLod(uAtlas, uvA, 0.0)"));
        assertTrue(text.contains("vGreedy < 0.5"));
        assertTrue(text.contains("pulse"));
        assertTrue(text.contains("daylightFactor = mix(daylightFactor, 1.0, glow)"));
        assertTrue(text.contains("binding = 2"));
        assertTrue(text.contains("LiquidMaterials"));
        assertTrue(text.contains("liquid.a[materialIndex]"));
        assertTrue(text.contains("vWorldPos"));
        assertTrue(text.contains("heatHaze"));
        assertTrue(text.contains("liquidShimmer"));
        assertTrue(text.contains("liquidCaustic"));
        assertTrue(text.contains("gl_FrontFacing"));
        assertTrue(text.contains("!gl_FrontFacing && push.water.w <= 0.0"));
    }

    private void committedVulkanTerrainSpirvHasValidMagicAndSize() {
        byte[] spirv = ShaderResources.loadBytes("modvoxel:shaders/vulkan/terrain.frag.spv");
        assertTrue(spirv.length > 64 && spirv.length % 4 == 0, "SPIR-V word count must be non-trivial");
        assertEquals((byte) 0x03, spirv[0]);
        assertEquals((byte) 0x02, spirv[1]);
        assertEquals((byte) 0x23, spirv[2]);
        assertEquals((byte) 0x07, spirv[3]);
    }
}
