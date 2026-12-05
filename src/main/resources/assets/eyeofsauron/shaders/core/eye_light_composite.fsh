#version 150

// Added (blend ONE, ONE) on top of the finished frame:
//  - coloured point light from each eye on nearby surfaces, using normals rebuilt from depth
//  - crepuscular light rays smeared out of the occlusion-tested ray mask

uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;
uniform sampler2D RayMask;

uniform mat4 InvProj;
uniform mat4 InvView;
uniform vec2 ViewSize;
uniform float LightRadius;
uniform float LightStrength;
uniform float RayStrength;
uniform float EyeTime;

// L = camera-relative position (xyz) + strength (w, 0 = unused)
// C = colour
// S = screen position of the eye for rays (xy), ray fade (z, 0 = no rays)
uniform vec4 L0; uniform vec3 C0; uniform vec4 S0;
uniform vec4 L1; uniform vec3 C1; uniform vec4 S1;
uniform vec4 L2; uniform vec3 C2; uniform vec4 S2;
uniform vec4 L3; uniform vec3 C3; uniform vec4 S3;

in vec2 texCoord;

out vec4 fragColor;

const int RAY_SAMPLES = 40;
const float RAY_DENSITY = 0.92;
const float RAY_DECAY = 0.965;
const float RAY_WEIGHT = 0.04;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Camera-relative world position of the pixel at integer coordinate px.
vec3 worldPos(ivec2 px) {
    ivec2 size = ivec2(ViewSize);
    px = clamp(px, ivec2(0), size - 1);
    float depth = texelFetch(SceneDepth, px, 0).r;
    vec2 uv = (vec2(px) + 0.5) / ViewSize;
    vec4 v = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    v /= v.w;
    return (InvView * vec4(v.xyz, 1.0)).xyz;
}

// Face normal from depth. For each axis, uses whichever neighbour lies on the same surface
// (smaller depth jump), which avoids the bright fringes plain derivatives give at block edges.
vec3 faceNormal(ivec2 px, vec3 P) {
    vec3 r = worldPos(px + ivec2(1, 0)) - P;
    vec3 l = P - worldPos(px - ivec2(1, 0));
    vec3 u = worldPos(px + ivec2(0, 1)) - P;
    vec3 d = P - worldPos(px - ivec2(0, 1));
    vec3 dx = dot(r, r) < dot(l, l) ? r : l;
    vec3 dy = dot(u, u) < dot(d, d) ? u : d;
    vec3 n = normalize(cross(dx, dy));
    return dot(n, P) > 0.0 ? -n : n; // face the camera
}

vec3 pointLight(vec4 L, vec3 C, vec3 P, vec3 N) {
    if (L.w <= 0.0) return vec3(0.0);
    vec3 D = L.xyz - P;
    float dist = length(D);
    float att = clamp(1.0 - dist / LightRadius, 0.0, 1.0);
    att = att * att / (1.0 + dist * 0.08);
    float ndl = clamp(dot(N, D / max(dist, 1e-4)), 0.0, 1.0);
    return C * att * (0.2 + 0.8 * ndl) * L.w;
}

vec3 rays(vec4 S, vec2 uv, float jitter) {
    if (S.z <= 0.0) return vec3(0.0);
    vec2 delta = (uv - S.xy) * (RAY_DENSITY / float(RAY_SAMPLES));
    vec2 c = uv - delta * jitter;
    float decay = 1.0;
    vec3 acc = vec3(0.0);
    for (int i = 0; i < RAY_SAMPLES; i++) {
        c -= delta;
        vec4 s = texture(RayMask, c);
        acc += s.rgb * s.a * decay;
        decay *= RAY_DECAY;
    }
    return acc * RAY_WEIGHT * S.z;
}

void main() {
    vec3 result = vec3(0.0);
    ivec2 px = ivec2(gl_FragCoord.xy);
    float noise = hash12(gl_FragCoord.xy + fract(EyeTime) * 61.0);

    if (LightStrength > 0.0) {
        float depth = texelFetch(SceneDepth, px, 0).r;
        if (depth < 1.0) {
            vec3 P = worldPos(px);
            vec3 N = faceNormal(px, P);
            vec3 lit = pointLight(L0, C0, P, N) + pointLight(L1, C1, P, N)
                     + pointLight(L2, C2, P, N) + pointLight(L3, C3, P, N);
            vec3 scene = texelFetch(SceneColor, px, 0).rgb;
            // Tint what is there in the eye's colour, plus a little light into the darkness.
            result += lit * (scene * 1.8 + 0.05) * LightStrength;
        }
    }

    if (RayStrength > 0.0) {
        vec3 r = rays(S0, texCoord, noise) + rays(S1, texCoord, noise)
               + rays(S2, texCoord, noise) + rays(S3, texCoord, noise);
        result += r * RayStrength;
    }

    // Dither so the soft gradients don't band.
    result += (noise - 0.5) / 255.0 * step(0.0005, dot(result, vec3(1.0)));
    fragColor = vec4(max(result, vec3(0.0)), 1.0);
}
