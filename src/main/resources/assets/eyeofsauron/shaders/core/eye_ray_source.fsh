#version 150

// What the eye "emits" for the light-ray pass: a bright core with slowly turning angular streaks
// (so rays are visible even with nothing in front of the eye) and the dark slit of the pupil
// (which throws a dark shaft through the middle of the rays). Drawn only into the ray mask, where
// it is depth-tested, so anything in front of the eye cuts shadow shafts into the rays.

uniform mat4 ProjMat;
uniform float EyeTime;
uniform vec2 ViewSize;
uniform sampler2D SceneDepth;

in vec2 texCoord;
in vec4 vertexColor; // rgb = eye colour, a = seed

out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float linDepth(float d) {
    return ProjMat[3][2] / (d * 2.0 - 1.0 + ProjMat[2][2]);
}

float softFade(float softness) {
    float scene = linDepth(texture(SceneDepth, gl_FragCoord.xy / ViewSize).r);
    return smoothstep(0.0, softness, scene - linDepth(gl_FragCoord.z));
}

void main() {
    float t = EyeTime;
    float seed = vertexColor.a * 255.0;
    vec3 C = vertexColor.rgb;
    float warm = C.r * (1.0 - C.b);
    vec3 H = mix(C, mix(vec3(0.92, 0.95, 1.0), vec3(1.0, 0.86, 0.42), warm), 0.4);

    vec2 p = (texCoord - 0.5) * 2.0;   // 1 unit = 4.5 blocks ; eye radius ~0.41
    float r = length(p);
    vec2 dir = p / max(r, 1e-4);

    float core = exp(-pow(r / 0.34, 2.0)) + 0.3 * exp(-r * r * 9.0);
    float ang = noise(dir * 4.0 + vec2(t * 0.07, seed)) * 0.6 + noise(dir * 11.0 - vec2(t * 0.11, seed)) * 0.4;
    float streaks = 0.35 + 1.1 * smoothstep(0.3, 0.8, ang);
    float m = core * mix(1.0, streaks, smoothstep(0.08, 0.35, r));

    // Pupil slit (same proportions as the eye: half-height 1.29 blocks, half-width ~0.23).
    float py = p.y / 0.287;
    float w = 0.051 * pow(max(0.0, 1.0 - py * py), 0.6);
    float pupil = step(abs(py), 1.0) * (1.0 - smoothstep(0.8, 1.2, abs(p.x) / max(w, 1e-4)));
    m *= 1.0 - pupil;

    float window = max(0.0, 1.0 - r * r);
    m *= window * window;
    m *= softFade(2.5);
    fragColor = vec4(H, clamp(m, 0.0, 1.0));
}
