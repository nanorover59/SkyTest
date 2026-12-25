#version 330
#extension GL_ARB_separate_shader_objects : require

const float PI = 3.141592653589793;
const float SURFACE = 0.001;
const int MAX_STEPS = 100;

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

    if(abs(den) > 1.0e-6) {
        float dist = dot(pos - origin, rn) / den;
        vec3 hit = origin + dir * dist; // Position on the plane
        float radial = length(hit - pos);

        if (radial < radIn || radial > radOut)
            return -1.0;
        else
            return dist;
    }

    return -1.0;
}

float sphereShadow(vec3 pos, vec3 lightDir) {
    vec2 hit = sphere(pos, lightDir, spherePos, radius);

    if(hit.x < 0.0)
        return 1.0;
    else
        return 0.1;
}

/*
* https://www.shadertoy.com/view/lslXDr
* and
* https://www.shadertoy.com/view/XsKfWz
*/
const float OUT_SCATTER = 8;
const float IN_SCATTER = 80;

float density(vec3 pos, float ph) {
    return exp(-max(length(pos) - radius, 0.0) / ph);
}

float optic(vec3 startPos, vec3 exitPos, float ph) {
    vec3 segment = (exitPos - startPos) / float(OUT_SCATTER);
    vec3 pos = startPos + segment * 0.5;
    float sum = 0.0;

    for(int i = 0; i < OUT_SCATTER; i++) {
        sum += density(pos, ph);
        pos += segment;
    }

    return sum * length(segment);
}

float phaseRay(float cc) {
    return (3.0 / (16.0 * PI)) * (cc + 1.0);
}

float phaseMie(float g, float c, float cc) {
    float gg = g * g;
    float a = (1.0 - gg) * (1.0 + cc);
    float b = gg - 2.0 * g * c + 1.0;
    b *= sqrt(b);
    b *= gg + 2.0;
    return (3.0 / (8.0 * PI)) * (a / b);
}

vec3 scatter(vec3 origin, vec3 dir, vec3 light, vec2 sphereHit) {
    float phRay = 0.02;
    float phMie = 0.01;
    float kMieExt = 1.1;
    vec3 kRay = vec3(5.8, 13.5, 33.1);
    vec3 kMie = vec3(1.0);

    vec3 raySum = vec3(0.0);
    vec3 mieSum = vec3(0.0);
    float nRay = 0.0;
    float nMie = 0.0;

    float len = (sphereHit.y - sphereHit.x) / float(IN_SCATTER);
    vec3 segment = dir * len;
    vec3 pos = origin + dir * (sphereHit.x + len * 0.5);

    for(int i = 0; i < IN_SCATTER; i++, pos += segment) {
        float rayDensity = density(pos, phRay) * len;
        float mieDensity = density(pos, phMie) * len;

        nRay += rayDensity;
        nMie += mieDensity;

        vec2 shadowHit = sphere(pos, light, spherePos, radius - 0.05);

        if(shadowHit.x > 0.0)
            continue;

        vec2 atmosphereExit = sphere(pos, light, spherePos, radius + 0.5);
        vec3 exitPos = pos + light * atmosphereExit.y;

        float rayOptic = optic(pos, exitPos, phRay);
        float mieOptic = optic(pos, exitPos, phMie);
        vec3 att = exp(-(nRay + rayOptic) * kRay - (nMie + mieOptic) * kMie * kMieExt);
        raySum += att * rayDensity;
        mieSum += att * mieDensity;
    }

    float c = dot(dir, -light);
    float cc = c * c;
    return (raySum * kRay * phaseRay(cc) + mieSum * kMie * phaseMie(-0.78, c, cc));
}

void main() {
    vec3 cameraPos = vec3(0.0, 0.0, -100.0);
    vec4 ro4 = matrix * vec4(cameraPos, 0.0);
    vec4 rd4 = matrix * vec4(normalize(vertexPos - cameraPos), 0.0);
    vec3 rayOrigin = ro4.xyz;
    vec3 rayDir = rd4.xyz;

    vec3 ringNormal = vec3(0.0, 1.0, 0.0);

    vec2 planetHit = sphere(rayOrigin, rayDir, spherePos, radius);
    vec2 atmosphereHit = sphere(rayOrigin, rayDir, spherePos, radius + 0.5);
    float ringHit = ring(rayOrigin, rayDir, spherePos, ringNormal, 0.8, 1.0);

    if(planetHit.x < 0.0 && atmosphereHit.x < 0.0 && ringHit < 0.0)
        discard;

    vec4 result = vec4(0.0);

    if(planetHit.x > 0.0 && (ringHit < 0.0 || planetHit.x < ringHit)) {
        vec3 pos = rayOrigin + rayDir * planetHit.x; // Position on the sphere
        vec3 norm = normalize(pos - spherePos); // Surface normal unit vector
        vec3 reflectDir = reflect(lightDir, norm);

        vec3 lightColor = vec3(1.0, 1.0, 1.0);
        float diff = smoothstep(0.0, 0.1, max(dot(norm, lightDir), 0.0));
        vec3 diffuse = diff * lightColor;
        float spec = pow(clamp(dot(rayDir, reflectDir), 0.0, 1.0), 8.0);
        vec3 specular = spec * lightColor * 0.25;

        vec2 uv = vec2(atan(norm.z, norm.x) / (PI * 2.0), acos(-norm.y) / PI);
        vec4 texColor = texture(Sampler0, uv);
        vec4 surface = vec4((diffuse + specular) * texColor.rgb, 1.0);
        result = surface;
    }
    else if(ringHit > 0.0) {
        vec3 pos = rayOrigin + rayDir * ringHit; // Position on the ring plane

        vec3 lightColor = vec3(1.0, 1.0, 1.0);
        float diff = smoothstep(0.0, 0.1, max(dot(ringNormal, lightDir), 0.0));
        float shadow = sphereShadow(pos, lightDir);
        vec3 diffuse = lightColor * min(diff, shadow);

        vec3 ringColor = vec3(0.5, 0.0, 0.5);
        result = vec4(ringColor * diffuse, 1.0);
    }

    if(atmosphereHit.x > 0.0 && atmosphereHit.y > 0.0 && (ringHit < 0.0 || atmosphereHit.x < ringHit)) {
        vec3 color = scatter(rayOrigin, rayDir, lightDir, atmosphereHit);
        color *= (result.w == 0.0) ? 4.0 : 1.0;
        color = pow(color, vec3(1.0 / 2.2));
        float alpha = max(result.w, length(color));
        result = vec4(result.xyz + color, alpha);
    }

    fragColor = result;
}