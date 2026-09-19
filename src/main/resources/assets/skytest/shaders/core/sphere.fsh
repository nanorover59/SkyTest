#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec3 vertexPos;
layout(location = 2) in vec3 lightPos;
layout(location = 3) in vec3 rayOrigin;
layout(location = 4) in vec3 spherePos;
layout(location = 5) in float radius;

layout(location = 0) out vec4 fragColor;

/*
* Sphere Intersect
* Returns the length of the ray from the from the origin to the sphere surface
* or -1.0 if the sphere is missed
*/
float sphere(vec3 origin, vec3 dir, vec3 pos, float radius) {
    vec3 oc = rayOrigin - pos;
    float b = dot(oc, dir);
    float c = dot(oc, oc) - radius * radius;
    float h = b * b - c;
    if(h < 0.0)
        return -1.0;
    else
        return -b - sqrt(h);
}

void main() {
    vec3 materialColor = vec3(1.0, 1.0, 1.0);
    vec3 lightColor = vec3(1.0, 1.0, 1.0);

    vec3 rayDir = normalize(vertexPos - rayOrigin);

    float rayHit = sphere(rayOrigin, rayDir, spherePos, radius);

    if(rayHit < 0.0)
        discard;

    vec3 pos = rayDir * rayHit + rayOrigin; // Position on the sphere
    vec3 norm = normalize(pos - spherePos); // Surface normal unit vector
    vec3 lightDir = normalize(lightPos);
    vec3 reflectDir = reflect(lightDir, norm);

    float diff = max(dot(norm, lightDir), 0.1);
    vec3 diffuse = diff * lightColor;

    float spec = pow(max(dot(rayDir, reflectDir), 0.0), 32);
    vec3 specular = spec * lightColor * 0.25;

    vec3 result = (diffuse + specular) * materialColor;
    fragColor = vec4(result, 1.0);
}