#version 150

// Light scattering in the air around the eye, written as HDR light (additive, alpha 0) into the
// floating-point buffer before the eye itself. A soft wide glow, a longer faint tail and a thin
// horizontal anamorphic streak. The bloom pass then spreads the eye's own light on top of this.
//
// Fades to exactly zero in a circle inside the quad, softly where it meets terrain, and when the
// camera is very close, so neither the quad's edge nor terrain intersections ever show.

uniform mat4 ProjMat;
uniform float EyeTime;
uniform vec2 ViewSize;
uniform float GlowBrightness;
uniform sampler2D SceneDepth;

in vec2 texCoord;
in vec4 vertexColor; // rgb = eye colour, a = seed

out vec4 fragColor;

float hash1(float n) { return fract(sin(n) * 43758.5453); }

float noise1(float x) {
    float i = floor(x);
    float f = fract(x);
    return mix(hash1(i), hash1(i + 1.0), f * f * (3.0 - 2.0 * f));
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
    vec3 H = mix(C, mix(vec3(0.92, 0.95, 1.0), vec3(1.0, 0.86, 0.42), warm), 0.72);
    vec3 tint = pow(mix(C, H, 0.3), vec3(2.2)); // linear light

    vec2 p = (texCoord - 0.5) * 2.0;  // 1 unit = 7 blocks ; fire radius ~0.27
    float r = length(p);
    float window = max(0.0, 1.0 - r * r);
    window *= window; // exactly 0 with zero slope at r = 1

    float flick = 0.9 + 0.07 * noise1(t * 2.3 + seed) + 0.03 * noise1(t * 7.7 + seed * 3.0);

    vec2 e = p * vec2(0.85, 1.0); // a touch wider than tall, like the flames
    float re = length(e);
    float scatter = 0.55 / (1.0 + pow(re / 0.16, 2.0)) + 0.18 / (1.0 + pow(re / 0.42, 2.0));
    float streak = 1.6 * exp(-pow(p.y / 0.014, 2.0)) * exp(-pow(p.x / 0.55, 2.0));

    float intensity = (scatter + streak) * window * flick * GlowBrightness;
    intensity *= softFade(3.0);
    intensity *= smoothstep(0.5, 5.0, linDepth(gl_FragCoord.z)); // don't blind someone standing in it

    fragColor = vec4(tint * intensity, 0.0); // adds light, covers nothing
}
