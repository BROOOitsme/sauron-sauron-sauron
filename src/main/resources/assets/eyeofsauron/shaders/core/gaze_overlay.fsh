#version 150

// Full-screen "the Eye sees you" effect. Output is premultiplied alpha.
//  - a colour wash in the eye's colour that throbs with a heartbeat
//  - darkness closing in from the edges (tunnel vision), with a ragged burning border
//  - fiery veins crawling along that border
//  - film grain

uniform float Intensity; // 0..~1.5
uniform float Time;      // seconds
uniform float Aspect;    // width / height
uniform vec3 EyeColor;

in vec2 texCoord;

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

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = p * 2.03 + vec2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

vec4 over(vec4 top, vec4 bottom) { return top + bottom * (1.0 - top.a); }

void main() {
    float I = clamp(Intensity, 0.0, 1.5);
    if (I <= 0.001) discard;
    float Ic = min(I, 1.0);
    vec3 C = EyeColor;

    vec2 c = (texCoord - 0.5) * vec2(Aspect, 1.0);
    float r = length(c);
    vec2 dir = c / max(r, 1e-4);

    // Heartbeat: a double "lub-dub" that quickens with intensity.
    float bpm = mix(60.0, 140.0, Ic);
    float ph = fract(Time * bpm / 60.0);
    float beat = exp(-pow((ph - 0.05) * 18.0, 2.0)) + 0.6 * exp(-pow((ph - 0.22) * 18.0, 2.0));

    // Ragged burning border of the closing darkness.
    float n = fbm(dir * 3.0 + vec2(r * 2.0 - Time * 0.6, Time * 0.15));
    float clearR = mix(1.05, 0.26, Ic) - 0.05 * beat * Ic - 0.1 * max(I - 1.0, 0.0);
    float rr = r + (n - 0.5) * 0.35;
    float vig = smoothstep(clearR, clearR + 0.4, rr);

    // Veins of fire along the border.
    float band = 1.0 - smoothstep(0.0, 0.22, abs(rr - clearR - 0.05));
    float veins = smoothstep(0.5, 0.78, fbm(c * 6.0 + dir * Time * 0.4));
    float burn = band * veins * Ic;

    float grain = hash(texCoord * 731.0 + fract(Time * 17.0));

    // Layer 1: colour wash.
    float wa = Ic * (0.16 + 0.12 * beat);
    vec4 res = vec4(C * 0.55 * wa, wa);
    // Layer 2: darkness.
    float da = vig * mix(0.55, 0.97, Ic) * (0.94 + 0.06 * grain);
    vec3 dark = mix(vec3(0.0), C * 0.08, 0.5 + 0.5 * n);
    res = over(vec4(dark * da, da), res);
    // Layer 3: burning veins.
    float ba = clamp(burn * (0.8 + 0.4 * beat), 0.0, 1.0);
    vec3 hot = mix(C, vec3(1.0, 0.9, 0.7), 0.35);
    res = over(vec4(hot * ba, ba), res);
    // Grain everywhere, scaled by intensity.
    float ga = (grain - 0.5) * 0.06 * Ic;
    res.rgb = max(res.rgb + vec3(ga), vec3(0.0));

    fragColor = res;
}
