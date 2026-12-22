#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
#ifdef BEHIND_LAND
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

// The depth is exactly 0 where nothing was drawn: only the sky is there.
float skyAt(vec2 offset) {
    vec2 pos = gl_FragCoord.xy + offset;
    float land = max(texture(Sampler1, pos / vec2(textureSize(Sampler1, 0))).r, texture(Sampler2, pos / vec2(textureSize(Sampler2, 0))).r);
    return land <= 0.0 ? 1.0 : 0.0;
}
#endif

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 sung;
layout(location = 2) in vec3 upcoming;
layout(location = 3) in vec3 rim;
layout(location = 4) in vec2 style;
layout(location = 5) in vec3 ray;

layout(location = 0) out vec4 fragColor;

void main() {
#ifdef BEHIND_LAND
    float sky = skyAt(vec2(0.0));
    if (sky == 0.0) {
        discard;
    }
    // a soft edge along the land, without a pixel of text on it
    sky = 0.2 * (sky + skyAt(vec2(1.0, 0.0)) + skyAt(vec2(-1.0, 0.0)) + skyAt(vec2(0.0, 1.0)) + skyAt(vec2(0.0, -1.0)));
#else
    float sky = 1.0;
#endif
    // One distance field spans +/- 4.5 lyric pixels. Derivatives keep the edge a screen pixel wide.
    float d = (texture(Sampler0, uv).r - 0.5) * 9.0;
    float aa = clamp(0.61 * length(vec2(dFdx(d), dFdy(d))), 0.018, 0.65);
    float fill = smoothstep(-aa, aa, d);
    float stroke = smoothstep(-aa, aa, d + style.y);
    float halo = 0.57 * smoothstep(-1.44, 0.12, d + style.y);
    float feather = max(0.018, 1.5 * fwidth(uv.x));
    float sweep = smoothstep(uv.x - feather, uv.x + feather, style.x);
    vec3 ink = mix(upcoming, sung.rgb, sweep);
    float light = smoothstep(0.22, 0.78, uv.y);
    ink = mix(ink, vec3(1.0), (1.0 - light) * 0.13) * (1.0 - 0.09 * light);

    // Nested coverages, composited once. No dark seams on joins, including when the rim is off.
    float shadow = halo * (1.0 - stroke);
    vec3 color = ink * fill + rim * (stroke - fill) + vec3(0.021, 0.015, 0.046) * shadow;
    float horizon = smoothstep(0.0, 0.0174524, normalize(ray).y);
    fragColor = vec4(color, stroke + shadow) * (sung.a * horizon * sky);
}
