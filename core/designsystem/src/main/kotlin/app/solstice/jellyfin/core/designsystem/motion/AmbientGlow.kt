package app.solstice.jellyfin.core.designsystem.motion

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import kotlin.math.abs
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts lively, chroma-clamped ambient backdrop glow colors using AndroidX [Palette]
 * backed by a 50-entry LRU cache (preventing jank when scrolling rapidly on TV).
 */
object AmbientGlowExtractor {
    private const val CacheMaxEntries = 50
    private val cache = LruCache<String, Int>(CacheMaxEntries)

    fun peekCached(url: String): Color? = cache.get(url)?.let(::Color)

    fun clearCache() {
        cache.evictAll()
    }

    /**
     * Clamps any extracted color into Solstice's vibrant cinema sweet spot:
     * HSL saturation `0.55..0.82` and lightness `0.42..0.58` so glows are never muddy gray
     * and never wash out obsidian surfaces or focus rings.
     */
    fun clampAmbientColor(color: Color): Color {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        val delta = maxC - minC

        val hue = when {
            delta < 1e-4f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val lightness = (maxC + minC) / 2f
        val saturation = if (delta < 1e-4f) {
            0f
        } else {
            delta / (1f - abs(2f * lightness - 1f)).coerceAtLeast(1e-4f)
        }

        val clampedS = saturation.coerceIn(0.55f, 0.82f)
        val clampedL = lightness.coerceIn(0.42f, 0.58f)
        return Color.hsl(hue = hue, saturation = clampedS, lightness = clampedL, alpha = 1f)
    }

    fun extractFromBitmap(bitmap: Bitmap): Color? {
        val palette = Palette.from(bitmap)
            .maximumColorCount(12)
            .generate()
        val swatch = palette.vibrantSwatch
            ?: palette.lightVibrantSwatch
            ?: palette.darkVibrantSwatch
            ?: palette.dominantSwatch
            ?: return null
        return clampAmbientColor(Color(swatch.rgb))
    }

    suspend fun extractFromUrl(
        context: Context,
        imageUrl: String,
    ): Color? {
        if (imageUrl.isBlank()) return null
        peekCached(imageUrl)?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(Size(160, 90))
                    .allowHardware(false)
                    .build()
                val result = SingletonImageLoader.get(context).execute(request)
                val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return@runCatching null
                extractFromBitmap(bitmap)?.also { extracted ->
                    cache.put(imageUrl, extracted.toArgbInt())
                }
            }.getOrNull()
        }
    }

    private fun Color.toArgbInt(): Int {
        val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
        val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * Asynchronously resolves and smoothly animates the ambient glow color for [imageUrl].
 */
@Composable
fun rememberAmbientGlowColor(
    imageUrl: String?,
    fallbackColor: Color = SolsticeTheme.colorScheme.primary,
    enabled: Boolean = true,
): Color {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    var targetColor by remember(fallbackColor) {
        mutableStateOf(
            if (enabled && !imageUrl.isNullOrBlank()) {
                AmbientGlowExtractor.peekCached(imageUrl) ?: fallbackColor
            } else {
                fallbackColor
            },
        )
    }

    LaunchedEffect(imageUrl, enabled, fallbackColor) {
        if (!enabled || imageUrl.isNullOrBlank()) {
            targetColor = fallbackColor
            return@LaunchedEffect
        }
        AmbientGlowExtractor.peekCached(imageUrl)?.let {
            targetColor = it
            return@LaunchedEffect
        }
        targetColor = AmbientGlowExtractor.extractFromUrl(context, imageUrl) ?: fallbackColor
    }

    val animated by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            tween(
                durationMillis = SolsticeMotion.AmbientFadeMs,
                easing = SolsticeMotion.StandardEasing,
            )
        },
        label = "SolsticeDynamicAmbientGlow",
    )
    return animated
}

/**
 * Root Obsidian cinema canvas with an animated radial top-right ambient light wash
 * matching `afterlight.stream`'s `.glow` atmospheric wash.
 */
@Composable
fun SolsticeAmbientCanvas(
    modifier: Modifier = Modifier,
    glowColor: Color = SolsticeTheme.extended.ambientGlow,
    glowAlpha: Float = 0.18f,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val background = SolsticeTheme.colorScheme.background
    val reducedMotion = LocalReducedMotion.current
    val animatedGlow by animateColorAsState(
        targetValue = if (enabled) glowColor else Color.Transparent,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            tween(SolsticeMotion.AmbientFadeMs, easing = SolsticeMotion.StandardEasing)
        },
        label = "SolsticeAmbientCanvasGlow",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
            .drawBehind {
                if (enabled && glowAlpha > 0f && animatedGlow.alpha > 0.005f) {
                    val center = Offset(size.width * 0.68f, size.height * 0.24f)
                    val radius = (maxOf(size.width, size.height) * 0.72f).coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedGlow.copy(alpha = glowAlpha),
                                animatedGlow.copy(alpha = glowAlpha * 0.35f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = radius,
                        ),
                    )
                }
            },
        content = content,
    )
}
