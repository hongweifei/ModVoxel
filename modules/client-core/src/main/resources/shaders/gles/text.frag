#version 300 es
precision mediump float;

uniform sampler2D uFont;
in vec2 vUv;
in vec4 vColor;
out vec4 fragColor;

void main() {
    float coverage = texture(uFont, vUv).r;
    fragColor = vec4(vColor.rgb, vColor.a * coverage);
}
