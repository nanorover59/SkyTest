#version 330
#extension GL_ARB_separate_shader_objects : require

const float PI = 3.141592653589793;
const vec3 RO = vec3(0.0, 0.0, 1.0);

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec3 vertexPos;
layout(location = 2) in vec3 lightDir;
layout(location = 3) in vec3 spherePos;
layout(location = 4) in float radius;
layout(location = 5) in mat4 matrix;

layout(location = 0) out vec4 fragColor;

/*
* Sphere Intersect
* Returns the length of the ray from the from the origin to the sphere surface
* or -1.0 if the sphere is missed
*/
float sphere(vec3 origin, vec3 dir, vec3 pos, float radius) {
    vec3 oc = origin - pos;
    float b = dot(oc, dir);
    float c = dot(oc, oc) - radius * radius;
    float h = b * b - c;
    if(h < 0.0)
        return -1.0;
    else
        return -b - sqrt(h);
}

void main() {
    vec4 ro4 = matrix * vec4(RO, 0.0);
    vec4 rd4 = matrix * vec4(normalize(vertexPos - RO), 0.0);
    vec3 rayOrigin = ro4.xyz;
    vec3 rayDir = rd4.xyz;

    float rayHit = sphere(rayOrigin, rayDir, spherePos, radius);

    if(rayHit < 0.0)
        discard;

    vec3 pos = rayDir * rayHit + rayOrigin; // Position on the sphere
    vec3 norm = normalize(pos - spherePos); // Surface normal unit vector
    vec3 reflectDir = reflect(lightDir, norm);

    vec3 lightColor = vec3(1.0, 1.0, 1.0);
    float diff = pow(clamp(dot(norm, lightDir), 0.1, 1.0), 2.0);
    vec3 diffuse = diff * lightColor;
    float spec = pow(clamp(dot(rayDir, reflectDir), 0.0, 1.0), 8.0);
    vec3 specular = spec * lightColor * 0.25;

    vec2 uv = vec2(atan(norm.z, norm.x) / (PI * 2.0), acos(-norm.y) / PI);
    vec4 texColor = texture(Sampler0, uv);
    vec3 result = (diffuse + specular) * texColor.rgb;
    fragColor = vec4(result, 1.0);
}