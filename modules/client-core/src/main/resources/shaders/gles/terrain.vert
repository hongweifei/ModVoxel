#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 aLight;

uniform mat4 uViewProjection;
uniform vec3 uCameraPos;

out vec2 vUv;
out vec4 vLight;
out float vDistance;
out float vGreedy;
out vec2 vTileMin;
out vec2 vTileMax;
out vec3 vWorldPos;
out vec3 vNormal;

void main() {
    gl_Position = uViewProjection * vec4(aPosition, 1.0);
    vUv = aUv;
    vLight = aLight;
    vDistance = distance(aPosition, uCameraPos);
    vGreedy = step(1.5, aNormal.z);
    vTileMin = aNormal.xy;
    vTileMax = aLight.zw;
    vWorldPos = aPosition;
    vNormal = aNormal;
}
