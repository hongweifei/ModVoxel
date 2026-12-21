#version 450
layout(location = 0) in vec2 vUv;
layout(location = 1) in vec4 vLight;
layout(location = 2) in float vDistance;
layout(location = 3) in float vGreedy;
layout(location = 4) in vec2 vTileMin;
layout(location = 5) in vec2 vTileMax;
layout(location = 6) in vec3 vWorldPos;
layout(location = 7) in vec3 vNormal;

layout(set = 0, binding = 0) uniform sampler2D uAtlas;
layout(set = 0, binding = 2) uniform LiquidMaterials {
    vec4 header;
    vec4 a[32];
    vec4 b[32];
    vec4 c[32];
} liquid;

layout(push_constant) uniform Push {
    mat4 viewProjection;
    vec4 cameraPos;
    vec4 fog;
    vec4 environment;
    vec4 water;
} push;

layout(location = 0) out vec4 fragColor;

// 对程序化液体图块进行双线性采样。
// 环绕处理基于图块局部纹理像素坐标，因此周期性图块能够无缝衔接，无需采样相邻的图集精灵。
vec4 sampleLiquidTileLod0(
        vec2 frameOrigin,
        vec2 atlasTexel,
        vec2 tilePixels,
        vec2 local) {
    vec2 coord = local * tilePixels - 0.5;
    vec2 base = floor(coord);
    vec2 f = coord - base;
    vec2 p00 = mod(base, tilePixels);
    vec2 p10 = mod(base + vec2(1.0, 0.0), tilePixels);
    vec2 p01 = mod(base + vec2(0.0, 1.0), tilePixels);
    vec2 p11 = mod(base + vec2(1.0, 1.0), tilePixels);
    vec4 c00 = textureLod(uAtlas, frameOrigin + (p00 + 0.5) * atlasTexel, 0.0);
    vec4 c10 = textureLod(uAtlas, frameOrigin + (p10 + 0.5) * atlasTexel, 0.0);
    vec4 c01 = textureLod(uAtlas, frameOrigin + (p01 + 0.5) * atlasTexel, 0.0);
    vec4 c11 = textureLod(uAtlas, frameOrigin + (p11 + 0.5) * atlasTexel, 0.0);
    return mix(mix(c00, c10, f.x), mix(c01, c11, f.x), f.y);
}

void main() {
    // 水面以上只绘制朝向相机的外表面，水下保留内表面以观察水面与水体边界。
    if (!gl_FrontFacing && push.water.w <= 0.0) {
        discard;
    }
    vec2 uv = vUv;
    float emission = vLight.z;
    float alpha = vLight.w;
    if (vGreedy > 0.5) {
        uv = vTileMin + fract(vUv) * (vTileMax - vTileMin);
        emission = 0.0;
        alpha = 1.0;
    }
    float time = push.cameraPos.w;
    bool liquidSample = false;
    vec4 texel;
    int liquidFlags = 0;
    float liquidPulseStrength = 0.08;
    float liquidPulseSpeed = 4.0;
    float liquidShimmer = 0.0;
    float liquidCaustic = 0.0;
    vec2 liquidFlowUv = vec2(0.0);
    if (push.water.z > 0.5 && push.water.x > 0.0 && vGreedy < 0.5) {
        vec2 origin = push.fog.zw;
        vec2 tile = push.water.xy;
        vec2 strip = (uv - origin) / tile;
        // 各液体组共享一条由第 0 帧图块组成的水平条带：组 g 从列 g * frameCount 开始。
        // UV 选择材质组，动画随后保持在该组范围内。
        float frames = push.water.z;
        float group = floor(strip.x / frames + 0.0001);
        float localStrip = strip.x - group * frames;
        if (group >= 0.0 && localStrip >= -0.001 && localStrip <= 1.001
                && strip.y >= -0.001 && strip.y <= 1.001) {
            int materialIndex = clamp(int(group + 0.5), 0, 31);
            bool hasMaterial = liquid.header.x > 0.5 && group >= 0.0 && group < liquid.header.x;
            vec4 matA = hasMaterial ? liquid.a[materialIndex] : vec4(0.5, 0.09, alpha, emission);
            vec4 matB = hasMaterial ? liquid.b[materialIndex] : vec4(0.0, 0.0, 0.0, 0.0);
            vec4 matC = hasMaterial ? liquid.c[materialIndex] : vec4(0.0, 6.0, emission >= 0.5 ? 1.0 : 0.0, 0.0);
            liquidFlags = int(matC.z + 0.5);
            float flowScale = matA.x > 0.0 ? matA.x : 0.5;
            float flowSpeed = matA.y;
            float materialAlpha = matA.z;
            float materialEmission = matA.w;
            float animationRate = matC.y > 0.0 ? matC.y : 6.0;
            float phase = mod(time * animationRate, frames);
            float frameA = floor(phase);
            float frameB = mod(frameA + 1.0, frames);
            float blend = fract(phase);
            vec3 normal = length(vNormal) > 0.001 ? normalize(vNormal) : vec3(0.0, 1.0, 0.0);
            vec2 surfaceCoord;
            vec2 flowOffset;
            if (abs(normal.y) > 0.5) {
                surfaceCoord = vWorldPos.xz;
                flowOffset = vec2(flowSpeed * time * 0.35, -flowSpeed * time * 0.55);
            } else {
                float horizontal = abs(normal.x) > 0.5 ? vWorldPos.z : vWorldPos.x;
                surfaceCoord = vec2(horizontal, vWorldPos.y);
                flowOffset = vec2(flowSpeed * time * 0.20, -flowSpeed * time);
            }
            vec2 flowUv = surfaceCoord * flowScale + flowOffset;
            // 低频域扭曲打破了大表面上重复的平铺对齐，
            // 同时在方块和区块边界上保持连续。
            vec2 warp = vec2(
                    sin(surfaceCoord.y * 0.37 + time * 0.11)
                            + 0.5 * sin(surfaceCoord.x * 0.23 - time * 0.07),
                    cos(surfaceCoord.x * 0.41 - time * 0.09)
                            + 0.5 * cos(surfaceCoord.y * 0.29 + time * 0.05));
            vec2 tiledUv = flowUv + warp * 0.09;
            vec2 local = fract(tiledUv);
            if (!hasMaterial) {
                local = clamp(vec2(localStrip, strip.y), 0.0, 1.0);
            }
            float heatHaze = ((liquidFlags & 16) != 0) ? matC.x : 0.0;
            if (heatHaze > 0.0) {
                tiledUv += heatHaze * 0.12 * vec2(
                        sin(flowUv.y * 3.0 + time * 1.4),
                        cos(flowUv.x * 3.0 - time * 1.1));
                local = fract(tiledUv);
            }
            vec2 atlasSize = vec2(textureSize(uAtlas, 0));
            vec2 atlasTexel = 1.0 / atlasSize;
            vec2 tilePixels = floor(tile * atlasSize + 0.5);
            // 基于图块纹理像素的采样足迹在近处选择平滑放大过滤，在远处选择精确的每图块 mip 平均值。
            // 静态基础流动 UV 使 LOD 混合在随时间变化的扭曲/热浪下保持稳定，
            // 因此远处的水不会跳变或闪烁。
            float footprint = max(length(dFdx(flowUv) * tilePixels),
                    length(dFdy(flowUv) * tilePixels));
            float detail = 1.0 - smoothstep(0.65, 1.5, footprint);
            vec2 groupOrigin = origin + vec2(group * frames * tile.x, 0.0);
            vec2 frameAOrigin = groupOrigin + vec2(frameA * tile.x, 0.0);
            vec2 frameBOrigin = groupOrigin + vec2(frameB * tile.x, 0.0);
            vec4 nearTexel = vec4(0.0);
            if (detail > 0.0) {
                vec4 nearA = sampleLiquidTileLod0(frameAOrigin, atlasTexel, tilePixels, local);
                vec4 nearB = sampleLiquidTileLod0(frameBOrigin, atlasTexel, tilePixels, local);
                nearTexel = mix(nearA, nearB, blend);
            }
            if (detail >= 1.0) {
                texel = nearTexel;
            } else {
                float averageLod = max(0.0, log2(max(tilePixels.x, tilePixels.y)));
                vec4 averageA = textureLod(uAtlas, frameAOrigin + tile * 0.5, averageLod);
                vec4 averageB = textureLod(uAtlas, frameBOrigin + tile * 0.5, averageLod);
                vec4 farTexel = mix(averageA, averageB, blend);
                texel = mix(farTexel, nearTexel, detail);
            }
            alpha = hasMaterial ? materialAlpha : alpha;
            emission = hasMaterial ? materialEmission : emission;
            liquidPulseStrength = ((liquidFlags & 1) != 0) ? matB.x : 0.0;
            liquidPulseSpeed = ((liquidFlags & 1) != 0) ? matB.y : 0.0;
            liquidShimmer = ((liquidFlags & 4) != 0) ? matB.z : 0.0;
            liquidCaustic = ((liquidFlags & 8) != 0) ? matB.w : 0.0;
            liquidFlowUv = flowUv;
            liquidSample = true;
        }
    }
    if (!liquidSample) {
        texel = texture(uAtlas, uv);
    }
    if (texel.a < 0.05) {
        discard;
    }
    float fogT = clamp((vDistance - push.fog.x) / max(push.fog.y - push.fog.x, 0.001), 0.0, 1.0);
    float distanceFade = ((liquidFlags & 32) != 0) ? (1.0 - smoothstep(0.55, 0.95, fogT)) : 1.0;
    float ambient = mix(0.48, 1.0, clamp(vLight.y, 0.0, 1.0));
    float glow = liquidSample ? clamp(emission, 0.0, 1.0) : 0.0;
    float pulse = 1.0 + liquidPulseStrength * distanceFade * sin(time * liquidPulseSpeed + vDistance * 0.15);
    float light = max(vLight.x * ambient, clamp(emission * mix(1.0, pulse, glow), 0.0, 1.25));
    float daylight = clamp(push.environment.x, 0.0, 1.0);
    float daylightFactor = mix(0.35, 1.0, daylight);
    daylightFactor = mix(daylightFactor, 1.0, glow);
    vec3 color = texel.rgb * light * daylightFactor;
    if (liquidSample && liquidShimmer > 0.0) {
        float shimmerWave = 0.5 + 0.5 * sin(liquidFlowUv.x * 2.2 + time * 1.1)
                * sin(liquidFlowUv.y * 1.9 - time * 0.8);
        color *= 1.0 + liquidShimmer * distanceFade * (shimmerWave - 0.5);
    }
    if (liquidSample && liquidCaustic > 0.0) {
        float causticWave = 0.5 + 0.5 * sin(liquidFlowUv.x * 3.0 + time * 1.3)
                * sin(liquidFlowUv.y * 2.6 - time * 0.9);
        color *= 1.0 + liquidCaustic * distanceFade * (causticWave - 0.5);
    }
    float submerged = clamp(push.water.w, 0.0, 1.0);
    vec3 fogColor = push.environment.yzw;
    vec3 fogNorm = fogColor / max(max(fogColor.r, fogColor.g), max(fogColor.b, 0.001));
    float heat = smoothstep(0.18, 0.55, fogNorm.r - fogNorm.b);
    vec3 submergedTint = mix(vec3(0.72, 0.90, 1.0), vec3(1.18, 0.68, 0.38), heat);
    float submergedDim = mix(0.72, 1.03, heat);
    color *= mix(1.0, submergedDim, submerged);
    color = mix(color, color * submergedTint, submerged);
    color = mix(color, fogColor, fogT);
    fragColor = vec4(color, texel.a * alpha);
}
