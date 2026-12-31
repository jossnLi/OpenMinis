/*
   Copyright 2025 Kyant

   Licensed under the Apache License, Version 2.0 (the "License");
   you may not use this file except in compliance with the License.
   You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.

   Derived from backdrop/src/commonMain/kotlin/com/kyant/backdrop/internal/Shaders.kt
   in https://github.com/Kyant0/AndroidLiquidGlass at 65ab177.

   Modified by the OpenMinis authors: supports both pure refraction and
   6-channel spectral dispersion + radial depthEffect modelled on Kyant's
   RoundedRectRefractionWithDispersionShaderString, and dual-pole crescent
   highlights in the rim shader.
 */

package com.openminis.app.ui.chat

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.openminis.app.logging.AppLogger

private const val ROUNDED_RECT_SDF = """
float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0001));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

/**
 * Samples further in as it nears the edge, with optional radial depth tilt and
 * 6-channel RGB spectral dispersion matching Kyant0/AndroidLiquidGlass.
 */
internal const val GLASS_REFRACTION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 layerSize;
uniform float2 offset;
uniform float cornerRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticIntensity;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

float2 clampCoord(float2 p) {
    return clamp(p, float2(1.0, 1.0), max(layerSize - float2(1.0, 1.0), float2(1.0, 1.0)));
}

half4 sampleDispersion(float2 refracted, float2 offsetVec) {
    half4 red    = content.eval(clampCoord(refracted + offsetVec));
    half4 orange = content.eval(clampCoord(refracted + offsetVec * 0.667));
    half4 yellow = content.eval(clampCoord(refracted + offsetVec * 0.333));
    half4 green  = content.eval(clampCoord(refracted));
    half4 cyan   = content.eval(clampCoord(refracted - offsetVec * 0.333));
    half4 blue   = content.eval(clampCoord(refracted - offsetVec * 0.667));
    half4 violet = content.eval(clampCoord(refracted - offsetVec));

    half r = red.r * 0.28 + orange.r * 0.28 + yellow.r * 0.28 + violet.r * 0.16;
    half g = orange.g * 0.16 + yellow.g * 0.28 + green.g * 0.28 + cyan.g * 0.28;
    half b = cyan.b * 0.32 + blue.b * 0.36 + violet.b * 0.32;
    half a = green.a;
    return half4(r, g, b, a);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = (coord + offset) - halfSize;
    float sd = sdRoundedRect(centered, halfSize, cornerRadius);
    if (-sd >= refractionHeight) {
        return content.eval(clampCoord(coord));
    }
    sd = min(sd, 0.0);
    float d = circleMap(1.0 + sd / refractionHeight) * refractionAmount;
    float gradRadius = min(cornerRadius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centered, halfSize, gradRadius);
    if (depthEffect != 0.0) {
        float cLen = max(length(centered), 0.0001);
        grad = normalize(grad + depthEffect * (centered / cLen));
    }
    float2 disp = d * grad;
    float2 refracted = clampCoord(coord + disp);
    if (chromaticIntensity <= 0.0) {
        return content.eval(refracted);
    }
    float normX = centered.x / max(halfSize.x, 1.0);
    float normY = centered.y / max(halfSize.y, 1.0);
    float edgeFactor = abs(0.42 * normX + 0.55 * (normX * normY) + 0.35 * normY);
    float2 dispOffset = disp * (chromaticIntensity * (0.55 + edgeFactor));
    return sampleDispersion(refracted, dispOffset);
}
"""

/**
 * Dual-pole crescent edge highlight: lit along the light axis on opposite
 * corners, with tunable secondary pole strength for authentic dark-surface shine.
 */
internal const val GLASS_RIM_SHADER = """
uniform float2 size;
uniform float cornerRadius;
uniform float2 lightDirection;
uniform float rimWidth;
uniform float rimLight;
uniform float bottomRimBoost;

$ROUNDED_RECT_SDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = coord - halfSize;
    float inner = max(-sdRoundedRect(centered, halfSize, cornerRadius), 0.0);
    float gradRadius = min(cornerRadius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centered, halfSize, gradRadius);
    float d = dot(grad, lightDirection);
    float facing = d >= 0.0 ? (0.30 + 0.70 * d) : (bottomRimBoost * abs(d));
    float rim = 1.0 - smoothstep(0.0, rimWidth, inner);
    float light = rim * rimLight * facing;
    return half4(light, light, light, light);
}
"""

/**
 * One compiled copy of each shader: building a RuntimeShader compiles it. Null
 * when that fails, and the glass then does without, as on API 31-32.
 *
 * Main thread only, like drawing. A shader is shared, so its uniforms are set
 * right before each use: a RenderEffect keeps the values it was created with,
 * and a draw keeps the ones it was recorded with.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object ChatGlassShaders {
    val refraction: RuntimeShader? by lazy(LazyThreadSafetyMode.NONE) { compile(GLASS_REFRACTION_SHADER) }
    val rim: RuntimeShader? by lazy(LazyThreadSafetyMode.NONE) { compile(GLASS_RIM_SHADER) }

    private fun compile(source: String): RuntimeShader? = try {
        RuntimeShader(source)
    } catch (e: IllegalArgumentException) {
        AppLogger.warning("ChatGlass", "Glass shader did not compile: ${e.message}")
        null
    }
}

/**
 * Colour first, then blur, then the bend: bending last keeps the blur from
 * smearing the refracted edge away. [lens] is only honoured where it can run.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun glassRenderEffect(
    blurPx: Float,
    saturation: Float,
    lens: GlassLens?,
    size: Size,
    paddingPx: Float,
    depthEffect: Float = 0.28f,
    chromaticIntensity: Float = 0f,
): androidx.compose.ui.graphics.RenderEffect {
    val colour = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }))
    val baseEffect = if (blurPx > 0.5f) {
        RenderEffect.createBlurEffect(blurPx, blurPx, colour, Shader.TileMode.CLAMP)
    } else {
        colour
    }
    if (lens == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return baseEffect.asComposeRenderEffect()
    return (lensEffect(lens, size, paddingPx, depthEffect, chromaticIntensity)
        ?.let { RenderEffect.createChainEffect(it, baseEffect) } ?: baseEffect)
        .asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun lensEffect(
    lens: GlassLens,
    size: Size,
    paddingPx: Float,
    depthEffect: Float,
    chromaticIntensity: Float,
): RenderEffect? {
    val shader = ChatGlassShaders.refraction ?: return null
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("layerSize", size.width + paddingPx * 2f, size.height + paddingPx * 2f)
    shader.setFloatUniform("offset", -paddingPx, -paddingPx)
    shader.setFloatUniform("cornerRadius", lens.cornerRadius)
    shader.setFloatUniform("refractionHeight", lens.height)
    // Negative: sample inward, so the rim shows what lies further inside.
    shader.setFloatUniform("refractionAmount", -lens.amount)
    shader.setFloatUniform("depthEffect", depthEffect)
    shader.setFloatUniform("chromaticIntensity", chromaticIntensity)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}

/** Blur and colour with no lens: for wide surfaces, where bending would only shake what is on them. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun glassBlurEffect(blurPx: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect =
    glassRenderEffect(blurPx, saturation, lens = null, size = Size.Zero, paddingPx = 0f)

/**
 * [UI-261103-07] Saturation, then contrast pulled toward [toward]: each channel
 * becomes keep * c + (1 - keep) * toward. Through iOS's bar the text behind
 * comes out lighter as well as blurred; Android's kept its full-strength black,
 * which read as a dark smudge under the title. 20 floats, ColorMatrix order.
 */
internal fun glassWashMatrix(saturation: Float, keep: Float, toward: androidx.compose.ui.graphics.Color): FloatArray {
    // ColorMatrix.setSaturation's weights, written out so the rule runs off-device.
    val s = saturation
    val ir = 0.213f * (1f - s)
    val ig = 0.715f * (1f - s)
    val ib = 0.072f * (1f - s)
    val sat = arrayOf(
        floatArrayOf(ir + s, ig, ib),
        floatArrayOf(ir, ig + s, ib),
        floatArrayOf(ir, ig, ib + s),
    )
    val k = keep.coerceIn(0f, 1f)
    val target = floatArrayOf(toward.red, toward.green, toward.blue)
    val out = FloatArray(20)
    for (row in 0..2) {
        for (col in 0..2) out[row * 5 + col] = k * sat[row][col]
        out[row * 5 + 4] = (1f - k) * target[row] * 255f
    }
    out[18] = 1f
    return out
}

/** The top bar's blur: [glassBlurEffect] with the content washed toward the bar's colour first. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun glassWashedBlurEffect(
    blurPx: Float,
    saturation: Float,
    keep: Float,
    toward: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.RenderEffect {
    val colour = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(glassWashMatrix(saturation, keep, toward)))
    return RenderEffect.createBlurEffect(blurPx, blurPx, colour, Shader.TileMode.CLAMP).asComposeRenderEffect()
}
