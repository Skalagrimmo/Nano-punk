// voxel_render.wgsl
// Fragment shader for post-processing and blitting the raymarching results.
// Implements vintage CRT scanlines, subtle chromatic aberration, and noise grain.

struct VertexOutput {
    @builtin(position) position: vec4<f32>,
    @location(0) uv: vec2<f32>,
};

@group(0) @binding(0) var screen_texture: texture_2d<f32>;
@group(0) @binding(1) var texture_sampler: sampler;

struct PostProcessUniforms {
    time: f32,
    chromatic_aberration_strength: f32,
    scanline_intensity: f32,
    noise_grain_intensity: f32,
};
@group(0) @binding(2) var<uniform> effects: PostProcessUniforms;

// Hash generator for animated grain overlay
fn hash(p: vec2<f32>) -> f32 {
    return fract(sin(dot(p, vec2<f32>(127.1, 311.7))) * 43758.5453123);
}

@fragment
fn fs_main(in: VertexOutput) -> @location(0) vec4<f32> {
    let uv = in.uv;
    let strength = effects.chromatic_aberration_strength * 0.007;

    // 1. Chromatic Aberration: Shift channel textures radially
    let r_uv = uv + vec2<f32>(strength, 0.0);
    let g_uv = uv;
    let b_uv = uv - vec2<f32>(strength, 0.0);

    let r = textureSample(screen_texture, texture_sampler, r_uv).r;
    let g = textureSample(screen_texture, texture_sampler, g_uv).g;
    let b = textureSample(screen_texture, texture_sampler, b_uv).b;
    var color = vec3<f32>(r, g, b);

    // 2. Animated Noise Grain
    let grain_seed = uv + vec2<f32>(effects.time, effects.time * 0.95);
    let grain = (hash(grain_seed) - 0.5) * effects.noise_grain_intensity;
    color = color + vec3<f32>(grain);

    // 3. Vintage CRT Horizontal Scanlines
    let scanline = sin(uv.y * 800.0) * effects.scanline_intensity;
    color = color - color * scanline * 0.15;

    // 4. Matrix-themed Green Vignette glow
    let d = distance(uv, vec2<f32>(0.5, 0.5));
    let vignette = smoothstep(0.4, 0.95, d);
    let neon_green_glow = vec3<f32>(0.0, 0.12, 0.04);
    color = mix(color, neon_green_glow, vignette * 0.5);

    // 5. Mild phosphor persistence bleeding
    let glow_sample = textureSample(screen_texture, texture_sampler, uv + vec2<f32>(0.001, 0.001)).rgb;
    color = color + glow_sample * 0.08;

    return vec4<f32>(color, 1.0);
}
