#version 450
layout(set = 0, binding = 1) uniform sampler2D uFont;
layout(location = 0) in vec2 vUv;
layout(location = 1) in vec4 vColor;
layout(location = 0) out vec4 fragColor;

void main() {
    float coverage = texture(uFont, vUv).r;
    fragColor = vec4(vColor.rgb, vColor.a * coverage);
}
