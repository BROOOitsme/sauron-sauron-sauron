#version 150

// Bloom downsample: the 13-tap filter from "Next Generation Post Processing in Call of Duty:
// Advanced Warfare" (Jimenez 2014). On the first level the five 2x2 groups are combined with a
// Karis (1 / (1 + luma)) average so a single very hot pixel cannot make the bloom flicker.

uniform sampler2D Source;
uniform vec2 SourceTexel;
uniform float FirstPass;

in vec2 texCoord;

out vec4 fragColor;

vec3 tap(float x, float y) {
    return max(texture(Source, texCoord + vec2(x, y) * SourceTexel).rgb, vec3(0.0));
}

float karis(vec3 c) {
    return 1.0 / (1.0 + dot(c, vec3(0.2126, 0.7152, 0.0722)));
}

void main() {
    vec3 a = tap(-2.0, 2.0), b = tap(0.0, 2.0), c = tap(2.0, 2.0);
    vec3 d = tap(-2.0, 0.0), e = tap(0.0, 0.0), f = tap(2.0, 0.0);
    vec3 g = tap(-2.0, -2.0), h = tap(0.0, -2.0), i = tap(2.0, -2.0);
    vec3 j = tap(-1.0, 1.0), k = tap(1.0, 1.0);
    vec3 l = tap(-1.0, -1.0), m = tap(1.0, -1.0);

    vec3 result;
    if (FirstPass > 0.5) {
        vec3 g0 = (j + k + l + m) * 0.25;
        vec3 g1 = (a + b + d + e) * 0.25;
        vec3 g2 = (b + c + e + f) * 0.25;
        vec3 g3 = (d + e + g + h) * 0.25;
        vec3 g4 = (e + f + h + i) * 0.25;
        float w0 = 0.5 * karis(g0), w1 = 0.125 * karis(g1), w2 = 0.125 * karis(g2);
        float w3 = 0.125 * karis(g3), w4 = 0.125 * karis(g4);
        result = (g0 * w0 + g1 * w1 + g2 * w2 + g3 * w3 + g4 * w4) / (w0 + w1 + w2 + w3 + w4);
    } else {
        result = e * 0.125
               + (a + c + g + i) * 0.03125
               + (b + d + f + h) * 0.0625
               + (j + k + l + m) * 0.125;
    }
    fragColor = vec4(result, 1.0);
}
