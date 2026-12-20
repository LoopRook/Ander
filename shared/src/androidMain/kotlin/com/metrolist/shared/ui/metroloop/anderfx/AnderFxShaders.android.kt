// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.background.MistCover
import com.metrolist.shared.ui.metroloop.transition.ANDER_FX_SHADER_MIN_SDK
import android.graphics.RenderEffect as AndroidRenderEffect

private const val TAG = "AnderFx"

private fun channel(value: Float): Int = (value * 255f + 0.5f).toInt().coerceIn(0, 255)

private fun argb(color: Color): Int = (0xFF shl 24) or (channel(color.red) shl 16) or (channel(color.green) shl 8) or channel(color.blue)

private fun argb(
    colors: FloatArray,
    offset: Int,
): Int =
    (0xFF shl 24) or
        (channel(colors[offset]) shl 16) or
        (channel(colors[offset + 1]) shl 8) or
        channel(colors[offset + 2])

// One compiled RuntimeShader per effect for the process (UI thread only); a compile failure is logged once and
// remembered so the effect falls back without retrying every frame.
private val songChangeShaders = HashMap<SongChangeEffect, SongChangeShader?>()

@Composable
internal actual fun rememberSongChangeShader(effect: SongChangeEffect): SongChangeShader? {
    if (Build.VERSION.SDK_INT < ANDER_FX_SHADER_MIN_SDK) return null
    return remember(effect) { sharedSongChangeShader(effect) }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun sharedSongChangeShader(effect: SongChangeEffect): SongChangeShader? {
    if (!songChangeShaders.containsKey(effect)) {
        songChangeShaders[effect] = createSongChangeShader(effect)
    }
    return songChangeShaders[effect]
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createSongChangeShader(effect: SongChangeEffect): SongChangeShader? =
    runCatching { RuntimeShader(effect.shaderSource) }
        .onFailure { Log.w(TAG, "${effect.debugName} shader failed to compile, using crossfade: ${it.message}") }
        .getOrNull()
        ?.let { AndroidSongChangeShader(it) }

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AndroidSongChangeShader(
    private val shader: RuntimeShader,
) : SongChangeShader {
    private val cached = Array(2) { LayerCache() }

    private class LayerCache {
        var paramsSet = false
        var progress = 0f
        var direction = 0
        var width = 0f
        var height = 0f
        var stacked = false
        var effect: RenderEffect? = null
    }

    override fun renderEffect(
        progress: Float,
        direction: Int,
        role: Int,
        widthPx: Float,
        heightPx: Float,
        stacked: Boolean,
    ): RenderEffect {
        val slot = cached[if (role > 0) 1 else 0]
        val dir = if (direction >= 0) 1 else -1
        slot.effect?.let {
            if (
                slot.paramsSet && slot.progress == progress && slot.direction == dir && slot.width == widthPx &&
                slot.height == heightPx && slot.stacked == stacked
            ) {
                return it
            }
        }
        shader.setFloatUniform("uSize", widthPx, heightPx)
        shader.setFloatUniform("uProgress", progress)
        shader.setFloatUniform("uDirection", dir.toFloat())
        shader.setFloatUniform("uRole", if (role > 0) 1f else 0f)
        shader.setFloatUniform("uStacked", if (stacked) 1f else 0f)
        val effect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "uCover").asComposeRenderEffect()
        slot.paramsSet = true
        slot.progress = progress
        slot.direction = dir
        slot.width = widthPx
        slot.height = heightPx
        slot.stacked = stacked
        slot.effect = effect
        return effect
    }
}

private var bloomShaderResolved = false
private var bloomShader: RuntimeShader? = null
private var bloomBrush: ShaderBrush? = null

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun sharedBloomShader(): RuntimeShader? {
    if (!bloomShaderResolved) {
        bloomShader =
            runCatching { RuntimeShader(BloomShaderSource) }
                .onFailure { Log.w(TAG, "Bloom shader failed to compile, overlay disabled: ${it.message}") }
                .getOrNull()
        bloomBrush = bloomShader?.let(::ShaderBrush)
        bloomShaderResolved = true
    }
    return bloomShader
}

@Composable
actual fun Modifier.metroLoopBloomOverlay(
    progress: () -> Float,
    origin: () -> Offset,
    primary: Color,
    accent: Color,
    enabled: Boolean,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < ANDER_FX_SHADER_MIN_SDK) return this
    val shader = remember { sharedBloomShader() } ?: return this
    val brush = remember(shader) { bloomBrush ?: ShaderBrush(shader).also { bloomBrush = it } }
    val runLog = remember(shader) { AnderFxRunLog("Bloom") }
    DisposableEffect(runLog) { onDispose { runLog.finish() } }
    val currentProgress = rememberUpdatedState(progress)
    val currentOrigin = rememberUpdatedState(origin)
    return this.drawWithContent {
        drawContent()
        val p = currentProgress.value()
        if (p > 0f && p < 1f) {
            val o = currentOrigin.value()
            runLog.startIfFinished()
            runLog.recordFrame()
            shader.setFloatUniform("uSize", size.width, size.height)
            shader.setFloatUniform("uOrigin", o.x * size.width, o.y * size.height)
            shader.setFloatUniform("uProgress", p)
            val srgbPrimary = primary.convert(ColorSpaces.Srgb)
            val srgbAccent = accent.convert(ColorSpaces.Srgb)
            shader.setColorUniform("uColorA", argb(srgbPrimary))
            shader.setColorUniform("uColorB", argb(srgbAccent))
            drawRect(brush = brush)
        } else {
            runLog.finish()
        }
    }
}

private val backgroundShaders = HashMap<LiveBackgroundLook, AnderFxBackgroundShader?>()

@Composable
internal actual fun rememberAnderFxBackgroundShader(look: LiveBackgroundLook): AnderFxBackgroundShader? {
    if (Build.VERSION.SDK_INT < ANDER_FX_SHADER_MIN_SDK) return null
    return remember(look) { sharedBackgroundShader(look) }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun sharedBackgroundShader(look: LiveBackgroundLook): AnderFxBackgroundShader? {
    if (!backgroundShaders.containsKey(look)) {
        backgroundShaders[look] =
            look.shaderSource?.let { source ->
                runCatching { RuntimeShader(source) }
                    .onFailure { Log.w(TAG, "${look.debugName} shader failed to compile, using gradient: ${it.message}") }
                    .getOrNull()
                    ?.let { AndroidBackgroundShader(it) }
            }
    }
    return backgroundShaders[look]
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AndroidBackgroundShader(
    private val shader: RuntimeShader,
) : AnderFxBackgroundShader {
    private val brush = ShaderBrush(shader)
    private var lastWidth = -1f
    private var lastHeight = -1f

    override fun draw(
        scope: DrawScope,
        timeSeconds: Float,
        colors: FloatArray,
    ) {
        if (scope.size.width != lastWidth || scope.size.height != lastHeight) {
            lastWidth = scope.size.width
            lastHeight = scope.size.height
            shader.setFloatUniform("uSize", lastWidth, lastHeight)
        }
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setColorUniform("uColor0", argb(colors, 0))
        shader.setColorUniform("uColor1", argb(colors, 3))
        shader.setColorUniform("uColor2", argb(colors, 6))
        shader.setColorUniform("uColor3", argb(colors, 9))
        scope.drawRect(brush)
    }
}

private var mistShaderResolved = false
private var mistShader: MistShader? = null

@Composable
internal actual fun rememberMistShader(): MistShader? {
    if (Build.VERSION.SDK_INT < ANDER_FX_SHADER_MIN_SDK) return null
    return remember { sharedMistShader() }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun sharedMistShader(): MistShader? {
    if (!mistShaderResolved) {
        mistShader =
            runCatching { AndroidMistShader(Array(2) { MistLayer(RuntimeShader(ANDER_FX_MIST_SOURCE)) }) }
                .onFailure { Log.w(TAG, "Mist shader failed to compile, using gradient: ${it.message}") }
                .getOrNull()
        mistShaderResolved = true
    }
    return mistShader
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class MistLayer(
    val shader: RuntimeShader,
) {
    val brush = ShaderBrush(shader)
    var cover: MistCover? = null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AndroidMistShader(
    private val layers: Array<MistLayer>,
) : MistShader {
    override fun draw(
        scope: DrawScope,
        layer: Int,
        cover: MistCover,
        alpha: Float,
        timeSeconds: Float,
        artHeightPx: Float,
        titleTopPx: Float,
        open: Float,
    ) {
        val target = layers[layer]
        val shader = target.shader
        if (target.cover !== cover) {
            target.cover = cover
            cover.blurs.forEachIndexed { i, blur ->
                val input = BitmapShader(blur.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                input.filterMode = BitmapShader.FILTER_MODE_LINEAR
                shader.setInputShader("uBlur$i", input)
            }
            shader.setFloatUniform("uLead", cover.pixels.leadA, cover.pixels.leadB)
            shader.setFloatUniform("uColourful", cover.pixels.colourful)
            shader.setFloatUniform("uTint", cover.pixels.tint)
        }
        val width = scope.size.width
        // The art is cropped to fill its box, so only this share of the cover's width or height is on screen.
        val shape = width / artHeightPx / cover.pixels.aspect
        shader.setFloatUniform("uCrop", minOf(shape, 1f), minOf(1f / shape, 1f))
        shader.setFloatUniform("uSize", width, scope.size.height)
        shader.setFloatUniform("uTime", timeSeconds)
        shader.setFloatUniform("uArtH", artHeightPx)
        shader.setFloatUniform("uTitle", titleTopPx)
        shader.setFloatUniform("uOpen", open)
        shader.setFloatUniform("uAlpha", alpha)
        scope.drawRect(target.brush)
    }
}
