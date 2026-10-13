#version 330
#extension GL_ARB_separate_shader_objects : require

const float PI = 3.141592653589793;
const float SURFACE = 0.001;
const float MAX_DISTANCE = 100.0;
const int MAX_STEPS = 100;

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec3 vertexPos;
layout(location = 2) in vec3 lightDir;
layout(location = 3) in vec3 spherePos;
layout(location = 4) in float radius;
layout(location = 5) in mat4 matrix;

layout(location = 0) out vec4 fragColor;

/*float dmap(pos) {
    vec3 sphere = vec3(0.0, 0.0, 0.0);
    return length(pos - sphere) - radius;
}

float rayMarch(vec3 ro, vec3 rd) {
    float total = 0.0; // Total Distance

    for (int i = 0; i < MAX_STEPS; i++) {
        vec3 pos = ro + rd * total;
        float d = dmap(pos);

        if (d < SURFACE)
        return total;

        total += d;

        if (total > MAX_DISTANCE)
        return -1.0;
    }

    return -1.0;
}

vec3 normal(vec3 pos) {
    vec2 disp = vec2(0.001, 0.0);
    vec3 n = vec3(
        dmap(pos + disp.xyy) - dmap(pos - disp.xyy),
        dmap(pos + disp.yxy) - dmap(pos - disp.yxy),
        dmap(pos + disp.yyx) - dmap(pos - disp.yyx)
    );
    return normalize(n);
}*/

/*
* Sphere Intersect
* Returns the length of the ray from the from the origin to the sphere surface
* or -1.0 if the sphere is missed
*/
vec2 sphere(vec3 origin, vec3 dir, vec3 pos, float radius) {
    vec3 oc = origin - pos;
    float b = dot(oc, dir);
    float c = dot(oc, oc) - radius * radius;
    float h = b * b - c;
    if(h < 0.0)
        return vec2(-1.0);
    else
        return vec2(-b - sqrt(h), -b + sqrt(h)); // Enter and exit
}

float ring(vec3 origin, vec3 dir, vec3 pos, vec3 rn, float radIn, float radOut) {
    float den = dot(dir, rn);

    if(abs(den) > 1.0e-8) {
        float dist = dot(pos - origin, rn) / den;
        vec3 hit = origin + dir * dist; // Position on the plane
        float ringDist = length(hit - pos);

        if (ringDist < radIn || ringDist > radOut)
            return -1.0;
        else
            return ringDist;
    }

    return -1.0;
}

void main() {
    vec4 ro4 = matrix * vec4(0.0, 0.0, -3.0, 0.0);
    vec4 rd4 = matrix * vec4(normalize(vertexPos - vec3(0.0, 0.0, -3.0)), 0.0);
    vec3 rayOrigin = ro4.xyz;
    vec3 rayDir = rd4.xyz;

    vec2 planetHit = sphere(rayOrigin, rayDir, spherePos, radius);
    vec2 atmosphereHit = sphere(rayOrigin, rayDir, spherePos, radius * 1.2);
    float ringHit = ring(rayOrigin, rayDir, spherePos, vec3(1.0, 0.0, 0.0), 0.8, 1.0);

    if(planetHit.x < 0.0 && atmosphereHit.x < 0.0 && ringHit < 0.0)
        discard;

    vec3 pos = rayOrigin + rayDir * planetHit.x; // Position on the sphere
    vec3 norm = normalize(pos - spherePos); // Surface normal unit vector
    vec3 reflectDir = reflect(lightDir, norm);

    vec3 lightColor = vec3(1.0, 1.0, 1.0);
    float diff = smoothstep(0.0, 0.1, max(dot(norm, lightDir), 0.0));
    vec3 diffuse = diff * lightColor;
    float spec = pow(clamp(dot(rayDir, reflectDir), 0.0, 1.0), 8.0);
    vec3 specular = spec * lightColor * 0.25;

    vec4 result = vec4(0.0);

    if(planetHit.x > 0.0) {
        vec2 uv = vec2(atan(norm.z, norm.x) / (PI * 2.0), acos(-norm.y) / PI);
        vec4 texColor = texture(Sampler0, uv);
        vec4 surface = vec4((diffuse + specular) * texColor.rgb, 1.0);
        result += surface;
    }

    if(ringHit > 0.0 && (planetHit.x < 0.0 || ringHit < planetHit.x)) {
        result = vec4(0.5, 0.0, 0.0, 1.0);
    }

    if(atmosphereHit.x > 0.0 && atmosphereHit.y > 0.0) {
        result += vec4(0.0, 0.0, 0.25, 0.5);
    }

    fragColor = result;
}