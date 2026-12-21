package dev.modvoxel.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 保护水样着色器契约防止混叠和图集-帧渗色。 */
class WaterShaderContractTest {

    @Test
    void glesTerrainFragmentFiltersWaterWithBilinearAndFootprintMipAverage() {
        String source = SceneShaders.loadText(SceneShaders.GLES_TERRAIN_FRAGMENT);
        assertTrue(source.contains("sampleLiquidTileLod0"),
                "near water must use tile-local bilinear filtering");
        assertTrue(source.contains("mod(base, tilePixels)"),
                "tile-local wrapping keeps the periodic liquid tile seamless");
        assertTrue(source.contains("textureLod(uAtlas, frameOrigin + (p00 + 0.5) * atlasTexel, 0.0)"),
                "bilinear taps sample exact LOD-0 texel centres");
        assertTrue(source.contains("dFdx(flowUv)") && source.contains("dFdy(flowUv)"),
                "liquid filtering must respond to static screen-space footprint");
        assertFalse(source.contains("dFdx(tiledUv)"),
                "time-moving warp/heat haze must not modulate the LOD blend");
        assertTrue(source.contains("averageLod"),
                "distant water must fade to a tile-aligned mip average");
        assertTrue(source.contains("textureLod(uAtlas, frameAOrigin + tile * 0.5, averageLod)"));
        assertTrue(source.contains("textureLod(uAtlas, frameBOrigin + tile * 0.5, averageLod)"));
        assertTrue(source.contains("warp * 0.09"),
                "low-frequency domain warp must break repeated tile alignment");
        assertFalse(source.contains("textureLod(uAtlas, uvA, 0.0)"),
                "fixed LOD-0 point sampling aliases into scan-line stripes");
        assertTrue(source.contains("vGreedy < 0.5"),
                "greedy opaque tiles must never be routed through animated liquid sampling");
        assertTrue(source.contains("frameBOrigin"));
        assertTrue(source.contains("floor(strip.x / uWaterFrames + 0.0001)"),
                "shader derives the liquid material group from the frame-0 UV strip");
        assertTrue(source.contains("groupOrigin"));
        assertTrue(source.contains("pulse"), "emissive liquids need a subtle glow pulse");
        assertTrue(source.contains("smoothstep(0.18, 0.55"),
                "underwater heat tint must derive from the active fog color");
        assertTrue(source.contains("daylightFactor = mix(daylightFactor, 1.0, glow)"),
                "emissive liquids must stay fullbright at night");
        assertTrue(source.contains("uUnderwater"), "underwater tint must remain intact");
        assertTrue(source.contains("uLiquidMaterialCount"));
        assertTrue(source.contains("uLiquidA[32]"));
        assertTrue(source.contains("uLiquidB[32]"));
        assertTrue(source.contains("uLiquidC[32]"));
        assertTrue(source.contains("vWorldPos"));
        assertTrue(source.contains("flowScale"));
        assertTrue(source.contains("heatHaze"));
        assertTrue(source.contains("liquidShimmer"));
        assertTrue(source.contains("liquidCaustic"));
        assertTrue(source.contains("gl_FrontFacing"),
                "water must cull backfaces above the surface to avoid layered translucency");
        assertTrue(source.contains("!gl_FrontFacing && uUnderwater <= 0.0"),
                "underwater views must retain inner water surfaces");
        assertTrue(source.contains("if (!gl_FrontFacing && uUnderwater <= 0.0) {\n        discard;"),
                "backface rejection must be applied before liquid sampling");
    }
}
