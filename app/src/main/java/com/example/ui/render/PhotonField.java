package com.example.ui.render;

/**
 * Photonics is a property of the lattice, not a conventional world-space lamp.
 * Pure JVM math: coherence matches GenesisWorld's horizontal source field.
 * Emission has a separate, three-dimensional falloff. No Android dependencies.
 */
public final class PhotonField {
    private PhotonField() {}

    public static final float DRAW_DISTANCE = 46f;
    public static final int GLOW_BUDGET = 48;
    public static final class Sample {
        public float coherence;
        public float front;
        public float emission;
    }

    public static float clamp(float x) {
        return Math.max(0f, Math.min(1f, x));
    }

    public static float smooth(float x) {
        float t = clamp(x);
        return t * t * (3f - 2f * t);
    }

    public static float coherence(float distance, float radius) {
        return radius <= 0f ? 0f : clamp((radius - distance) / 2f);
    }

    // A soft, narrow band of emission just where the advancing field converts
    // disorder to order. A completed source stops emitting a moving front.
    public static float front(float distance, float radius, float fullRadius) {
        if (radius <= 0f || radius >= fullRadius) return 0f;
        return smooth(1f - Math.abs(distance - radius + 0.7f) / 2.2f);
    }

    public static void sample(float[] horizontal, float[] spatialSquared,
                              float[] radii, float[] limits, Sample out) {
        float coherent = 0f, advancing = 0f, emitted = 0f;
        for (int i = 0; i < radii.length; ++i) {
            final float radius = radii[i];
            coherent = Math.max(coherent, coherence(horizontal[i], radius));
            advancing = Math.max(advancing, front(horizontal[i], radius, limits[i]));
            // Dormant sources retain a dim field; active ones energize nearby
            // wire material, even across walls. This is not ray-traced light.
            final float intensity = radius > 0f ? 0.95f : 0.12f;
            emitted = Math.max(emitted, intensity / (1f + spatialSquared[i] / 32f));
        }
        // An already settled overlapping source suppresses a false conversion
        // band. Emission is bounded rather than summed over sources.
        out.coherence = coherent;
        out.front = advancing * (1f - smooth((coherent - 0.65f) / 0.35f));
        out.emission = clamp(emitted);
    }

    public static float warpAmplitude(float coherence) {
        return 1f - clamp(coherence);
    }

    public static float lifeVisibility(float coherence) {
        return smooth((coherence - 0.90f) / 0.10f);
    }

    public static float depthFactor(float depth) {
        return clamp(1f - depth / DRAW_DISTANCE) * 0.90f + 0.10f;
    }

    private static int channel(int a, int b, float t) {
        return Math.round(a + (b - a) * clamp(t));
    }

    private static int mix(int a, int b, float t) {
        return (channel((a >> 16) & 255, (b >> 16) & 255, t) << 16)
            | (channel((a >> 8) & 255, (b >> 8) & 255, t) << 8)
            | channel(a & 255, b & 255, t);
    }

    /** One material-dependent spectral transfer, with distance exposure. */
    public static int color(int material, float coherence, float front, float emission,
                            float depth, float carrier) {
        float s = clamp(coherence), f = clamp(front), e = clamp(emission);
        // Subdued amethyst ruins; ordered structures are mineral turquoise.
        // Source/landing guides remain readable warm amber when dormant.
        int dark = material == 1 ? 0xE5A95F : material == 3 ? 0xB49BBF : 0x8999B4;
        int ordered = material == 1 ? 0xD1F5EC : material == 3 ? 0xC5E9E2 : 0x83CEC7;
        int rgb = mix(dark, ordered, s);
        rgb = mix(rgb, 0xF3C481, f * 0.85f);
        // Restored lattice carries a subtle slow energy modulation.
        rgb = mix(rgb, 0xECFFF7, e * (0.20f + s * 0.48f));
        float exposure = 0.67f + 0.17f * s + 0.12f * e + 0.16f * f;
        exposure += 0.065f * s * e * clamp(carrier);
        if (material == 4) {
            // Organic geometry retains its own spectrum, instead of appearing
            // as just another teal machine. Fade it in only at full coherence.
            rgb = mix(0x4ACB79, 0xB8FFB0, e);
            exposure = (0.84f + 0.16f * e) * lifeVisibility(s);
        }
        int alpha = Math.round(255f * clamp(exposure) * depthFactor(depth));
        return (alpha << 24) | rgb;
    }
}
