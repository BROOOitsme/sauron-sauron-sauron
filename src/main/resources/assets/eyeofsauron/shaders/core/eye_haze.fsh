#version 150

// Heat haze: redraws what is behind the eye with a rising, shimmering offset. Strongest in a ring
// just outside the fire and above it (hot air rises), fading to nothing in a circle inside the
// quad and softly where it meets terrain.

uniform mat4 ProjMat;
uniform float EyeTime;
uniform vec2 ViewSize;
uniform sampler2D SceneColor;
uniform sampler2D SceneDepth;

in vec2 texCoord;
in vec4 vertexColor; // a = seed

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
    vec2 p = (texCoord - 0.5) * 2.0;   // 1 unit = 3.4 blocks ; fire radius ~0.55
    float r = length(p);

    float ring = smoothstep(0.3, 0.55, r) * smoothstep(1.0, 0.6, r);
    float above = smoothstep(-0.3, 0.7, p.y);
    float amount = ring * (0.45 + 0.55 * above);
    float window = max(0.0, 1.0 - r * r);
    amount *= window * window;
    amount *= softFade(1.5);
    if (amount < 0.003) discard;

    // Rising turbulence.
    vec2 q = p * 4.5 + vec2(seed, seed * 0.37) + vec2(0.0, -t * 1.4);
    vec2 n = vec2(noise(q) - 0.5, noise(q * 1.7 + vec2(7.1, 3.7) - vec2(0.0, t * 0.9)) - 0.5);

    // Offset of ~0.12 blocks, converted to pixels via the quad's on-screen size.
    vec2 pixelsPerUnit = 1.0 / max(fwidth(texCoord), vec2(1e-6));
    vec2 offset = n * (0.035 * amount) * pixelsPerUnit / ViewSize;
    vec2 suv = gl_FragCoord.xy / ViewSize + offset;
    vec3 col = texture(SceneColor, clamp(suv, vec2(0.0), vec2(1.0))).rgb;

    fragColor = vec4(col, clamp(amount * 1.4, 0.0, 1.0));
}
