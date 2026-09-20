#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform SphereInfo {
    mat4 Matrix;
    vec3 LightDir;
    vec4 Sphere;
};

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec3 vertexPos;
layout(location = 2) out vec3 lightDir;
layout(location = 3) out vec3 spherePos;
layout(location = 4) out float radius;
layout(location = 5) out mat4 matrix;

void main() {
    vec2 uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2);
    gl_Position = vec4(uv * vec2(2, 2) + vec2(-1, -1), 0, 1);
    texCoord0 = uv;
    vertexPos = gl_Position.xyz;
    lightDir = LightDir;
    spherePos = Sphere.xyz;
    radius = Sphere.w;
    matrix = Matrix;
}