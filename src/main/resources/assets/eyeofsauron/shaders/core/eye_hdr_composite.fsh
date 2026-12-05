#version 150

// Final step: tone-map the eye's HDR light + bloom with the ACES filmic curve (Narkowicz fit) and
// add it to the scene in linear space. Bright parts roll off smoothly to white instead of
// clipping, so the eye is blindingly bright yet every flame keeps its contrast. Pixels the eye
// doesn't touch are discarded, leaving the frame exactly as it was.

uniform sampler2D SceneColor;
uniform sampler2D EyeHDR;
uniform sampler2D Bloom;
uniform float BloomStrength;
uniform float EyeTime;

in vec2 texCoord;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 aces(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec4 eye = texture(EyeHDR, texCoord);
    float coverage = clamp(eye.a, 0.0, 1.0);
    vec3 bloom = max(texture(Bloom, texCoord).rgb, vec3(0.0));
    // Bloom is mostly kept off the eye itself so the pupil stays black and the flames stay crisp.
    vec3 light = max(eye.rgb, vec3(0.0)) + bloom * BloomStrength * (1.0 - 0.8 * coverage);

    if (coverage < 0.0005 && max(light.r, max(light.g, light.b)) < 0.0005) discard;

    vec3 scene = texture(SceneColor, texCoord).rgb;
    vec3 linear = pow(scene, vec3(2.2)) * (1.0 - coverage) + aces(light);
    vec3 display = pow(clamp(linear, 0.0, 1.0), vec3(1.0 / 2.2));
    display += (hash12(gl_FragCoord.xy + fract(EyeTime) * 61.0) - 0.5) / 255.0; // anti-banding
    fragColor = vec4(clamp(display, 0.0, 1.0), 1.0);
}
