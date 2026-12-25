package com.allowance.budget.ui

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Liquid Glass, after the technique in QWEA0/Liquid-Glass-Android (MIT), written for Compose.
 *
 * 1. A backdrop source records what it draws into a GraphicsLayer (a RenderNode) every frame.
 * 2. A glass element draws that layer again, shifted so it lines up with what's really behind it,
 *    with a margin around it so blur and refraction can reach past its edges.
 * 3. On Android 13+ an AGSL shader turns it into glass: a rounded-rectangle distance field gives each
 *    pixel its distance to the edge and the edge normal; inside a band along the rim the backdrop is
 *    sampled further in along that normal (the thick edge of a lens bending light), the red and blue
 *    channels a little more and less than green (dispersion), then tinted and lit with a rim highlight
 *    from the top-left. A blur runs first, so the middle stays frosted while the edge stays sharp.
 * 4. Android 12 gets the blur without the lens; older phones a frosted tint.
 *
 * A glass element must never sample a source it is drawn inside, or the layer would contain itself.
 * The app stacks its sources (background < content < tab bar < sheets) so each level only sees the
 * levels below it.
 */

@Stable
class Backdrop {
    internal var layer: GraphicsLayer? = null
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    val b = remember { Backdrop() }
    b.layer = layer
    return b
}

/**
 * Records this element's drawing so glass above it can show it. Does nothing when [b] is null.
 * With [show] false it is only recorded, and seen nowhere but through that glass.
 */
fun Modifier.backdropSource(b: Backdrop?, show: Boolean = true): Modifier =
    if (b == null) this
    else this
        .onGloballyPositioned { b.origin = it.positionInRoot() }
        .drawWithContent {
            val layer = b.layer
            if (layer == null) {
                if (show) drawContent()
            } else {
                layer.record { this@drawWithContent.drawContent() }
                if (show) drawLayer(layer)
            }
        }

@Immutable
data class GlassSpec(
    val radius: Dp,
    val tint: Color,
    val blur: Dp = 10.dp,
    val refraction: Dp = 16.dp,
    val bezel: Dp = 20.dp,
    val dispersion: Float = 0.35f,
    val rim: Float = 0.55f,
)

/** Which backdrop each level of the app samples. All null in the Material style. */
class Layers(val bg: Backdrop?, val nav: Backdrop?, val sheet: Backdrop?, val top: Backdrop?)

val LocalLayers = staticCompositionLocalOf { Layers(null, null, null, null) }
val LocalGlass = staticCompositionLocalOf { false }
/** What cards in the current part of the screen sample: the background on the main screens, nothing inside sheets. */
val LocalCardBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val LENS_SRC = """
uniform shader content;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float refraction;
uniform float dispersion;
uniform float4 tint;
uniform float rim;
uniform float rimWidth;

float sdRR(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - origin - hs;
    float d = sdRR(p, hs, radius);
    float a = clamp(0.5 - d, 0.0, 1.0);
    if (a <= 0.0) {
        return float4(0.0);
    }
    float2 n = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float nl = length(n);
    n = nl > 0.0001 ? n / nl : float2(0.0);

    // 1 right at the edge, 0 deeper in than the bezel.
    float e = clamp(1.0 + d / bezel, 0.0, 1.0);
    float2 off = -n * refraction * e * e * e;
    float2 c = coord + off;
    float2 dv = off * dispersion;
    float4 g = float4(content.eval(c));
    float cr = float(content.eval(c - dv).r);
    float cb = float(content.eval(c + dv).b);
    float3 col = float3(cr, g.g, cb);

    // A touch more saturation, like real glass over colour, then the tint.
    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    col = mix(float3(lum), col, 1.18);
    col = mix(col, tint.rgb, tint.a);

    // Rim light: bright where the edge faces the light (top-left), a fainter bounce on the far side.
    float2 L = normalize(float2(-0.55, -0.85));
    float f = dot(n, L);
    float rw = clamp(1.0 + d / rimWidth, 0.0, 1.0);
    rw = rw * rw;
    float hl = rim * rw * (0.25 + 0.75 * max(f, 0.0)) + rim * 0.45 * rw * max(-f, 0.0);
    col = clamp(col + float3(hl), 0.0, 1.0);
    return float4(col * a, a);
}
"""

@RequiresApi(33)
private class Lens private constructor(private val shader: RuntimeShader) {
    private var key: List<Any>? = null
    private var cached: RenderEffect? = null

    fun effect(w: Float, h: Float, m: Float, r: Float, bezel: Float, refr: Float, disp: Float, blur: Float, tint: Color, rim: Float, rimW: Float): RenderEffect {
        val k = listOf(w, h, m, r, bezel, refr, disp, blur, tint, rim, rimW)
        cached?.let { if (k == key) return it }
        shader.setFloatUniform("origin", m, m)
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("radius", r)
        shader.setFloatUniform("bezel", bezel)
        shader.setFloatUniform("refraction", refr)
        shader.setFloatUniform("dispersion", disp)
        shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
        shader.setFloatUniform("rim", rim)
        shader.setFloatUniform("rimWidth", rimW)
        val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val e = if (blur > 0.5f) {
            android.graphics.RenderEffect.createChainEffect(lens, android.graphics.RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP))
        } else lens
        return e.asComposeRenderEffect().also { cached = it; key = k }
    }

    companion object {
        private var broken = false
        fun create(): Lens? = if (broken) null else try {
            Lens(RuntimeShader(LENS_SRC))
        } catch (t: Throwable) {
            broken = true // a driver that can't compile it: use the blur path from now on
            null
        }
    }
}

/** Draws [backdrop] behind this element as glass. */
fun Modifier.glass(backdrop: Backdrop, spec: GlassSpec, dark: Boolean): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val lens = remember { if (Build.VERSION.SDK_INT >= 33) Lens.create() else null }
    val pos = remember { PosHolder() }
    this
        .onGloballyPositioned { pos.origin = it.positionInRoot() }
        .drawBehind { drawGlass(backdrop, layer, lens, pos.origin, spec, dark) }
}

@Stable
private class PosHolder { var origin by mutableStateOf(Offset.Zero) }

private fun DrawScope.drawGlass(backdrop: Backdrop, layer: GraphicsLayer, lens: Any?, origin: Offset, spec: GlassSpec, dark: Boolean) {
    val w = size.width
    val h = size.height
    if (w < 2f || h < 2f) return
    val r = min(spec.radius.toPx(), min(w, h) / 2f)
    val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
    val src = backdrop.layer
    val blur = spec.blur.toPx()
    if (src != null && Build.VERSION.SDK_INT >= 31) {
        val m = (blur * 2.5f).roundToInt().coerceIn(6, 96)
        val delta = backdrop.origin - origin
        layer.record(size = IntSize(w.roundToInt() + 2 * m, h.roundToInt() + 2 * m)) {
            translate(delta.x + m, delta.y + m) { drawLayer(src) }
        }
        layer.topLeft = IntOffset(-m, -m)
        if (Build.VERSION.SDK_INT >= 33 && lens is Lens) {
            layer.renderEffect = lens.effect(
                w, h, m.toFloat(), r,
                bezel = min(spec.bezel.toPx(), min(w, h) / 2f),
                refr = spec.refraction.toPx(), disp = spec.dispersion, blur = blur,
                tint = spec.tint, rim = spec.rim, rimW = 1.6.dp.toPx(),
            )
            drawLayer(layer)
            return
        }
        layer.renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Clamp) else null
        clipPath(shape) { drawLayer(layer) }
        drawPath(shape, spec.tint)
    } else {
        // No backdrop to show: a frosted, more solid tint.
        drawPath(shape, spec.tint.copy(alpha = (spec.tint.alpha + 0.35f).coerceAtMost(0.94f)))
    }
    drawRim(shape, w, h, dark)
}

private fun DrawScope.drawRim(shape: Path, w: Float, h: Float, dark: Boolean) {
    val hi = Color.White.copy(alpha = if (dark) 0.30f else 0.85f)
    val mid = Color.White.copy(alpha = if (dark) 0.04f else 0.12f)
    val lo = Color.White.copy(alpha = if (dark) 0.12f else 0.35f)
    drawPath(shape, Brush.linearGradient(listOf(hi, mid, lo), start = Offset.Zero, end = Offset(w, h)), style = Stroke(1.dp.toPx()))
}

/** A surface that is glass in the Liquid Glass style and a plain Material surface otherwise. */
@Composable
fun GlassBox(
    backdrop: Backdrop?,
    radius: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    solid: Color = tint,
    blur: Dp = 10.dp,
    refraction: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalGlass.current
    val dark = LocalDark.current
    val shape = RoundedCornerShape(radius)
    val m = when {
        glass && backdrop != null -> Modifier.glass(backdrop, GlassSpec(radius, tint, blur, refraction), dark)
        glass -> Modifier.drawBehind {
            val r = min(radius.toPx(), min(size.width, size.height) / 2f)
            val p = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
            drawPath(p, tint)
            drawRim(p, size.width, size.height, dark)
        }
        else -> Modifier.background(solid, shape)
    }
    Box(modifier.then(m).clip(shape), content = content)
}

// ---------- magnifier: the tab bar droplet while it's held ----------

private const val MAG_SRC = """
uniform shader content;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float zoom;
uniform float bezel;
uniform float refraction;
uniform float dispersion;
uniform float rim;
uniform float rimWidth;

float sdRR(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

float4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - origin - hs;
    float d = sdRR(p, hs, radius);
    float a = clamp(0.5 - d, 0.0, 1.0);
    if (a <= 0.0) {
        return float4(0.0);
    }
    float2 n = float2(
        sdRR(p + float2(1.0, 0.0), hs, radius) - sdRR(p - float2(1.0, 0.0), hs, radius),
        sdRR(p + float2(0.0, 1.0), hs, radius) - sdRR(p - float2(0.0, 1.0), hs, radius));
    float nl = length(n);
    n = nl > 0.0001 ? n / nl : float2(0.0);

    // Clear in the middle, and bent along a round rim: nearly flat where it starts and steep at the very
    // edge, so what is under the rim swells and folds over. The colours split most towards the corners.
    float e = clamp(1.0 + d / bezel, 0.0, 1.0);
    float2 off = -n * refraction * (1.0 - sqrt(max(1.0 - e * e, 0.0)));
    float2 c = origin + hs + p / zoom + off;
    float2 dv = off * dispersion * abs(p.x * p.y) / (hs.x * hs.y);
    float4 g = float4(content.eval(c));
    float cr = float(content.eval(c - dv).r);
    float cb = float(content.eval(c + dv).b);
    float3 col = float3(cr, g.g, cb);
    float ca = max(g.a, 0.0);

    float2 L = normalize(float2(-0.55, -0.85));
    float f = dot(n, L);
    float rw = clamp(1.0 + d / rimWidth, 0.0, 1.0);
    rw = rw * rw;
    float hl = rim * rw * (0.25 + 0.75 * max(f, 0.0)) + rim * 0.45 * rw * max(-f, 0.0);
    // A faint sheen so the lens reads as glass even over empty space.
    float sheen = 0.06 * e;
    col = clamp(col + float3(hl + sheen), 0.0, 1.0);
    float outA = clamp(ca + hl + sheen, 0.0, 1.0);
    return float4(col * a, outA * a);
}
"""

@RequiresApi(33)
private class Magnifier private constructor(private val shader: RuntimeShader) {
    fun effect(w: Float, h: Float, m: Float, r: Float, zoom: Float, bezel: Float, refr: Float, disp: Float, rim: Float, rimW: Float): RenderEffect {
        shader.setFloatUniform("origin", m, m)
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("radius", r)
        shader.setFloatUniform("zoom", zoom)
        shader.setFloatUniform("bezel", bezel)
        shader.setFloatUniform("refraction", refr)
        shader.setFloatUniform("dispersion", disp)
        shader.setFloatUniform("rim", rim)
        shader.setFloatUniform("rimWidth", rimW)
        return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }

    companion object {
        private var broken = false
        fun create(): Magnifier? = if (broken) null else try {
            Magnifier(RuntimeShader(MAG_SRC))
        } catch (t: Throwable) {
            broken = true
            null
        }
    }
}

/**
 * A clear glass lens over [sources], drawn bottom to top, magnified [zoom] times from the lens's middle.
 * On Android 13+ the rim also bends and splits the light; older phones get the plain magnified view.
 */
fun Modifier.magnifier(sources: List<Backdrop?>, zoom: Float, dark: Boolean): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val mag = remember { if (Build.VERSION.SDK_INT >= 33) Magnifier.create() else null }
    val pos = remember { PosHolder() }
    this
        .onGloballyPositioned { pos.origin = it.positionInRoot() }
        .drawBehind {
            val w = size.width
            val h = size.height
            if (w < 2f || h < 2f) return@drawBehind
            val r = min(w, h) / 2f
            val m = 24.dp.toPx().roundToInt()
            layer.record(size = IntSize(w.roundToInt() + 2 * m, h.roundToInt() + 2 * m)) {
                sources.forEach { b ->
                    b?.layer?.let { src -> translate(b.origin.x - pos.origin.x + m, b.origin.y - pos.origin.y + m) { drawLayer(src) } }
                }
            }
            layer.topLeft = IntOffset(-m, -m)
            val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r))) }
            if (Build.VERSION.SDK_INT >= 33 && mag is Magnifier) {
                layer.renderEffect = mag.effect(
                    w, h, m.toFloat(), r, zoom,
                    bezel = min(14.dp.toPx(), r), refr = 16.dp.toPx(), disp = 0.5f,
                    rim = 0.6f, rimW = 1.6.dp.toPx(),
                )
                drawLayer(layer)
            } else {
                layer.renderEffect = null
                clipPath(shape) {
                    scale(zoom, Offset(w / 2f, h / 2f)) { drawLayer(layer) }
                    drawPath(shape, Color.White.copy(alpha = 0.05f))
                }
            }
            drawRim(shape, w, h, dark)
        }
}
