#version 330
#extension GL_ARB_separate_shader_objects : require

// No moj_import: the pipeline is compiled at startup too, when resource packs don't exist yet.
// This is a copy of dynamictransforms.glsl and projection.glsl, like in Minecraft's own gui.vsh
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec2 UV3;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec4 sung;
layout(location = 2) out vec3 upcoming;
layout(location = 3) out vec3 rim;
layout(location = 4) out vec2 style;
layout(location = 5) out vec3 ray;

vec3 rgb(ivec2 packedColor) {
    return vec3(packedColor.y, (packedColor.x >> 8) & 255, packedColor.x & 255) / 255.0;
}

void main() {
    vec4 pos = ModelViewMat * vec4(Position, 1.0);
    // For an Iris pack, the inverse tangent plane already gives clip coordinates.
    gl_Position = ColorModulator.a < 0.0 ? vec4(pos.xy, 0.5, 1.0) : ProjMat * pos;
    uv = UV0;
    sung = Color;
    upcoming = rgb(UV1);
    rim = rgb(UV2);
    style = UV3;
    // Sky positions are camera-relative world vectors. The orthographic preview has no horizon.
    ray = ProjMat[3][3] == 0.0 ? Position : vec3(0.0, 1.0, 0.0);
}
