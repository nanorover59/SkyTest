#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform SphereInfo {
    vec3 ViewPos;
    vec3 LightDir;
    vec4 Sphere;
};

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec3 vertexPos;
layout(location = 2) out vec3 rayOrigin;
layout(location = 3) out vec3 lightDir;
layout(location = 4) out vec3 spherePos;
layout(location = 5) out float radius;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    vec4 pos = vec4(uv * vec2(2, 2) + vec2(-1, -1), 0, 1);
    gl_Position = pos;
    texCoord0 = uv;
    vertexPos = pos.xyz;
    rayOrigin = ViewPos;
    lightDir = LightDir;
    spherePos = Sphere.xyz;
    radius = Sphere.w;
}