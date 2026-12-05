#version 150

// The flaming eye: a turbulent fireball with outward-flowing flame, radial streaks, horizontal
// flame tongues, dark cracks in the iris, drifting embers and a black slit pupil with a white-hot
// rim. Ignores lighting and fog on purpose: it is always at full brightness.
//
// Output is HDR light (premultiplied radiance, coverage) into a floating-point buffer; bloom and
// ACES tone mapping happen afterwards (EyeHdrPipeline).
//
// Edges: everything fades out in a circle well inside the quad, and softly where the quad meets
// terrain (depth-based soft edges), so the sprite's square outline never shows.

uniform mat4 ProjMat;
uniform float EyeTime;
uniform float Exposure;
uniform vec2 ViewSize;
uniform sampler2D SceneDepth;

in vec2 texCoord;
in vec4 vertexColor; // rgb = fire colour, a = per-block seed

out vec4 fragColor;

const float TAU = 6.28318530718;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(1.6, 1.2, -1.2, 1.6);
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = rot * p;
        a *= 0.5;
    }
    return v;
}

// Distance from the camera, in blocks, for a window-space depth value.
float linDepth(float d) {
    return ProjMat[3][2] / (d * 2.0 - 1.0 + ProjMat[2][2]);
}

// 0 where the sprite touches scene geometry, 1 once it is `softness` blocks in front of it.
float softFade(float softness) {
    float scene = linDepth(texture(SceneDepth, gl_FragCoord.xy / ViewSize).r);
    return smoothstep(0.0, softness, scene - linDepth(gl_FragCoord.z));
}

// Sparks drifting outward from the eye, in a polar grid of cells.
float embers(vec2 p, float r, float t, float seed) {
    float a = atan(p.y, p.x) / TAU + 0.5;
    float acc = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float cells = 30.0 + fi * 11.0;
        float ca = a * cells;
        float ia = floor(ca);
        float rad = r * 7.0 - t * (0.9 + 0.35 * fi) + hash12(vec2(ia, fi + seed)) * 13.0;
        float ir = floor(rad);
        float h = hash12(vec2(ia, ir) + vec2(fi * 7.31, seed));
        if (h < 0.82) continue;
        vec2 jitter = vec2(hash12(vec2(ir, ia) + 3.1), hash12(vec2(ia, ir) + 9.7)) - 0.5;
        vec2 local = vec2((fract(ca) - 0.5 - jitter.x * 0.5) * TAU * r / cells,
                          (fract(rad) - 0.5 - jitter.y * 0.5) / 7.0);
        float size = 0.007 + 0.006 * hash12(vec2(ir, ia));
        acc += smoothstep(size, 0.0, length(local)) * (0.6 + 0.4 * sin(t * 9.0 + h * 50.0));
    }
    return acc * smoothstep(0.45, 0.65, r) * smoothstep(1.0, 0.75, r);
}

void main() {
    float t = EyeTime;
    float seed = vertexColor.a * 255.0;
    vec3 C = vertexColor.rgb;              // main flame colour
    // White-hot colour: warm colours burn toward yellow-white, cool ones toward blue-white.
    float warm = C.r * (1.0 - C.b);
    vec3 H = mix(C, mix(vec3(0.92, 0.95, 1.0), vec3(1.0, 0.86, 0.42), warm), 0.72);

    vec2 p = (texCoord - 0.5) * 2.0;       // -1..1 ; 1 unit = 2.3 blocks
    float r = length(p);
    vec2 dir = p / max(r, 1e-4);

    // Domain-warped turbulence flowing outward from the pupil.
    vec2 q = p * 2.2 + seed;
    vec2 warp = vec2(fbm(q + vec2(0.0, -t * 0.35)), fbm(q + vec2(5.2, 1.3) + vec2(t * 0.3, 0.0)));
    float flow = fbm(p * 3.0 - dir * t * 0.9 + warp * 1.6 + seed);
    float turb = fbm(p * 7.0 - dir * t * 1.6 + warp * 2.5 + seed * 0.7);

    // Radial streaks (sampled through the direction vector so there is no seam).
    float streak = fbm(dir * 5.0 + vec2(r * 1.5 - t * 0.6) + seed * 1.7);
    float fine = fbm(dir * 14.0 + vec2(r * 3.0 - t * 0.8) + seed);

    // Horizontal flame tongues licking out of both sides.
    float flare = fbm(vec2(p.x * 2.0 - sign(p.x) * t * 1.2, p.y * 9.0 + warp.y * 2.0) + seed);
    flare = smoothstep(0.38, 0.7, flare)
          * smoothstep(0.42, 0.0, abs(p.y) * (1.0 + 0.8 * abs(p.x)))
          * smoothstep(0.95, 0.4, abs(p.x));

    // Ragged fireball silhouette (~3.75 blocks across).
    float edge = 0.66 + 0.5 * (flow - 0.5) + 0.35 * (turb - 0.5);
    float body = smoothstep(edge + 0.3, edge - 0.28, r);
    body = max(body, flare);

    // Slit pupil: tall pointed almond, barely wavering.
    float py = p.y / 0.56;
    float w = 0.1 * pow(max(0.0, 1.0 - py * py), 0.6) * (1.0 + 0.08 * (noise(vec2(p.y * 8.0, t * 2.0 + seed)) - 0.5));
    float px = p.x + 0.006 * sin(p.y * 7.0 + t);
    float d = abs(px) / max(w, 1e-4);
    float pupil = step(abs(py), 1.0) * (1.0 - smoothstep(0.8, 1.1, d));
    float slitDist = length(vec2(max(abs(px) - w, 0.0), max(abs(p.y) - 0.56, 0.0) * 0.6));
    float rim = exp(-slitDist * 30.0);

    // Outer corona: bright, turbulent fire with dark cracks.
    float corona = body * (0.66 + (flow - 0.5) + 0.8 * (turb - 0.5) + 0.35 * streak)
                 * (1.15 - 0.6 * smoothstep(0.35, 0.85, r));
    float cracks = smoothstep(0.55, 0.75, fbm(dir * 9.0 + vec2(r * 4.0 - t * 0.4) + seed * 3.1));
    corona -= cracks * 0.3 * body;
    // Inner iris: darker, threaded with glowing streaks.
    float iris = 0.1 + 2.2 * (streak * fine) * (streak * fine) + 0.25 * smoothstep(0.55, 0.8, turb);
    float im = 1.0 - smoothstep(0.1, 0.36, r);

    float heat = mix(corona, iris, im) + rim + flare * 0.7 * (turb + 0.4);
    heat *= 0.92 + 0.08 * sin(t * 3.0 + seed);

    // ---- HDR emission (linear light, can go far above 1.0) ----
    // Hue goes from the flame colour toward its hot colour; brightness rises exponentially with
    // heat, from dim smoke (~0.2) to the hottest flame (~6.5). The tone mapper later rolls the
    // hot parts off to white while keeping their contrast, so the texture stays visible.
    vec3 Cl = pow(C, vec3(2.2));
    vec3 Hl = pow(mix(C, mix(vec3(0.92, 0.95, 1.0), vec3(1.0, 0.86, 0.42), warm), 0.5), vec3(2.2));
    vec3 hue = mix(Cl, Hl, smoothstep(0.55, 1.25, heat));
    float emission = Exposure * exp2(mix(-2.2, 2.7, clamp(heat / 1.45, 0.0, 1.0)));
    vec3 radiance = hue * emission;

    float alpha = clamp(body * 1.6, 0.0, 1.0) * smoothstep(0.0, 0.25, heat);

    // Embers: hot specks drifting out of the fire.
    float sparks = clamp(embers(p, r, t, seed), 0.0, 1.0);
    radiance = mix(radiance, Hl * 6.0 * Exposure, sparks);
    alpha = max(alpha, sparks);

    // The pupil emits nothing and fully covers what is behind it.
    radiance *= 1.0 - pupil;
    alpha = max(alpha, pupil);

    // Round fade well inside the quad + soft contact with terrain + fade when the camera is inside.
    float fragDist = linDepth(gl_FragCoord.z);
    alpha *= smoothstep(1.0, 0.72, r);
    alpha *= softFade(0.7);
    alpha *= smoothstep(0.15, 0.9, fragDist);
    alpha = clamp(alpha, 0.0, 1.0);

    if (alpha < 0.002) discard;
    fragColor = vec4(max(radiance, vec3(0.0)) * alpha, alpha); // premultiplied
}
