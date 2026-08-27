package com.example.ui.render

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.asComposeRenderEffect

class GlitchShader {
    private var runtimeShader: RuntimeShader? = null

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                runtimeShader = RuntimeShader(SRC)
            } catch (e: Exception) {
                runtimeShader = null
            }
        }
    }

    fun isSupported(): Boolean = runtimeShader != null

    fun update(
        time: Float,
        glitchAmount: Float,
        width: Float = 1080f,
        height: Float = 1920f,
        velocity: Float = 0f,
        stealthFocus: Float = 0f,
        willpowerDrain: Float = 0f,
        nanobotSignal: Float = 0f
    ): RuntimeShader? {
        val shader = runtimeShader ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                shader.setFloatUniform("size", width, height)
                shader.setFloatUniform("time", time)
                shader.setFloatUniform("glitchAmount", glitchAmount)
                shader.setFloatUniform("velocity", velocity)
                shader.setFloatUniform("stealthFocus", stealthFocus)
                shader.setFloatUniform("willpowerDrain", willpowerDrain)
                shader.setFloatUniform("nanobotSignal", nanobotSignal)
            } catch (e: Exception) {
                // Ignore uniform errors
            }
        }
        return shader
    }

    companion object {
        const val SRC = """
        uniform shader composable;
        uniform float2 size;
        uniform float time;
        uniform float glitchAmount;
        uniform float velocity;
        uniform float stealthFocus;
        uniform float willpowerDrain;
        uniform float nanobotSignal;

        float rand(float2 co) {
            return fract(sin(dot(co, float2(12.9898, 78.233))) * 43758.5453);
        }

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / size;
            
            // 1. Scanline displacement
            float waveSpeed = 15.0 + velocity * 25.0 + nanobotSignal * 40.0;
            float waveSize = 0.003 * glitchAmount + velocity * 0.0015 + nanobotSignal * 0.005;
            float wave = sin(uv.y * (120.0 + nanobotSignal * 90.0) + time * waveSpeed) * waveSize;
            
            // 2. High frequency horizontal line tearing
            float tearTime = floor(time * (12.0 + nanobotSignal * 28.0));
            float tearNoise = rand(float2(tearTime, 45.67));
            float tearShift = 0.0;
            float effGlitch = max(glitchAmount, nanobotSignal);
            if (effGlitch > 0.08 && tearNoise < (0.45 * glitchAmount + 0.50 * nanobotSignal) && abs(uv.y - fract(tearNoise * 13.0)) < (0.06 + nanobotSignal * 0.06)) {
                tearShift = (rand(float2(tearTime, 89.12)) - 0.5) * (0.04 * glitchAmount + 0.06 * nanobotSignal);
            }

            // Sliced displacement
            float2 displacedUv = float2(uv.x + wave + tearShift, uv.y);
            displacedUv = clamp(displacedUv, 0.0, 1.0);
            
            half4 color = composable.eval(displacedUv * size);
            
            // Chromatic aberration
            float splitAmount = max(glitchAmount, nanobotSignal * 1.25) + velocity * 0.15;
            if (splitAmount > 0.12) {
                float splitDist = 0.008 * splitAmount;
                half4 colorR = composable.eval(clamp(float2(displacedUv.x - splitDist, displacedUv.y), 0.0, 1.0) * size);
                half4 colorB = composable.eval(clamp(float2(displacedUv.x + splitDist, displacedUv.y), 0.0, 1.0) * size);
                color.r = colorR.r;
                color.b = colorB.b;
            }
            
            // Scanlines
            float scanline = sin(fragCoord.y * 1.8 + time * 10.0) * (0.06 * glitchAmount + 0.08 * nanobotSignal);
            color.rgb -= scanline;
            
            // Retro noise
            float noise = (rand(fragCoord + time) - 0.5) * (0.04 * glitchAmount + 0.07 * nanobotSignal);
            color.rgb += float3(noise, noise, noise);

            return color;
        }
        """
    }
}
