#version 450
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec4 aColor;

layout(location = 0) out vec4 vColor;

void main() {
    gl_Position = vec4(aPosition.x, -aPosition.y, aPosition.z * 0.5 + 0.5, 1.0);
    vColor = aColor;
}
