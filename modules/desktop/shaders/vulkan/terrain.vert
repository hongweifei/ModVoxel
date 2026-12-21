#version 450
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 aLight;

layout(push_constant) uniform Push {
    mat4 viewProjection;
    vec4 cameraPos;
    vec4 fog;
    vec4 environment;
    vec4 water;
} push;

layout(location = 0) out vec2 vUv;
layout(location = 1) out vec4 vLight;
layout(location = 2) out float vDistance;
layout(location = 3) out float vGreedy;
layout(location = 4) out vec2 vTileMin;
layout(location = 5) out vec2 vTileMax;
layout(location = 6) out vec3 vWorldPos;
layout(location = 7) out vec3 vNormal;

void main() {
    vec4 clip = push.viewProjection * vec4(aPosition, 1.0);
    clip.y = -clip.y;
    clip.z = (clip.z + clip.w) * 0.5;
    gl_Position = clip;
    vUv = aUv;
    vLight = aLight;
    vDistance = distance(aPosition, push.cameraPos.xyz);
    vGreedy = step(1.5, aNormal.z);
    vTileMin = aNormal.xy;
    vTileMax = aLight.zw;
    vWorldPos = aPosition;
    vNormal = aNormal;
}
