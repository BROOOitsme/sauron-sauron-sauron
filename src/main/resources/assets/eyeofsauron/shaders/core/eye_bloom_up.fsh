#version 150

// Bloom upsample: 3x3 tent filter of the smaller level. Blended onto the larger level with a
// constant "radius" weight (GL CONSTANT_ALPHA), which favours the wide, soft levels so the glow
// spreads far without smearing the fine detail of the eye.

uniform sampler2D Source;
uniform vec2 SourceTexel;

in vec2 texCoord;

out vec4 fragColor;

vec3 tap(float x, float y) {
    return texture(Source, texCoord + vec2(x, y) * SourceTexel).rgb;
}

void main() {
    vec3 result = tap(0.0, 0.0) * 4.0
                + (tap(-1.0, 0.0) + tap(1.0, 0.0) + tap(0.0, -1.0) + tap(0.0, 1.0)) * 2.0
                + (tap(-1.0, -1.0) + tap(1.0, -1.0) + tap(-1.0, 1.0) + tap(1.0, 1.0));
    fragColor = vec4(result / 16.0, 1.0);
}
