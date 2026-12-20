#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform MotionBlurConfig {
    vec2 Velocity;
    float Strength;
    float Blend;
    float Samples;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 current = texture(InSampler, texCoord);

    float speed = length(Velocity);
    int taps = clamp(int(Samples + 0.5), 1, 16);
    if (speed > 0.00015 && taps > 1) {
        vec4 accum = vec4(0.0);
        float weightSum = 0.0;
        float invMax = 1.0 / float(taps - 1);
        for (int i = 0; i < taps; i++) {
            float t = float(i) * invMax - 0.5;
            // Subtle center-weighted tent kernel for cleaner streaks
            float w = 1.0 - abs(t) * 0.6;
            vec2 uv = clamp(texCoord + Velocity * t, vec2(0.001), vec2(0.999));
            accum += texture(InSampler, uv) * w;
            weightSum += w;
        }
        current = accum / weightSum;
    }

    if (Blend > 0.001) {
        vec4 previous = texture(PrevSampler, texCoord);
        current = mix(current, previous, clamp(Blend, 0.0, 0.85));
    }

    fragColor = vec4(current.rgb, 1.0);
}
