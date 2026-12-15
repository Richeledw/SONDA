package com.ytmrs.android.ui

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.ytmrs.android.model.NavTab
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmFonts
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Constantes centralizadas para la barra de navegación y mini reproductor de vidrio.
 */
object GlassNavDefaults {
    val BarCornerRadius = 34.dp
    val BarHorizontalMargin = 16.dp
    val BarBottomMargin = 12.dp
    val BarHeight = 68.dp

    val MiniPlayerGap = 8.dp
    val MiniPlayerCornerRadius = 32.dp

    val IndicatorCornerRadius = 28.dp
    val IndicatorMargin = 6.dp

    val BlurRadius = 30.dp
    val GlassSurfaceColor = Color(0xFF121014)
    const val GlassFillAlphaBlur = 0.75f
    const val GlassFillAlphaFallback = 0.88f
    const val GlassBorderAlpha = 0.22f
    const val GlassTopHighlightAlpha = 0.16f
    val GlassShadowElevation = 14.dp
    const val SupportScrimBottomAlpha = 0.85f

    val DrawerBlurRadius = 28.dp
    const val DrawerGlassFillAlphaBlur = 0.85f
    const val DrawerGlassFillAlphaFallback = 0.92f
    const val DrawerBorderAlpha = 0.20f
    const val DrawerScrimAlpha = 0.40f
    val DrawerShadowElevation = 18.dp

    const val IndicatorAccentAlpha = 0.33f
    const val IndicatorBorderAlpha = 0.58f
    const val NeutralIndicatorFillAlpha = 0.18f
    const val NeutralIndicatorBorderAlpha = 0.32f
    const val InactiveContentAlpha = 0.78f

    const val IndicatorSpringDamping = 0.75f
    const val IndicatorSpringStiffness = 380f
    const val LiquidMaxStretchFraction = 0.25f

    const val TabTransitionMs = 350
    const val AccentColorTransitionMs = 600
    const val TapPulseDurationMs = 420

    const val MinOklabLightness = 0.65f
    const val MonochromeChromaThreshold = 0.045f
    const val MinTextContrast = 4.5f
    const val MinIconContrast = 3.0f
}

data class ResolvedGlassAccent(
    val activeColor: Color,
    val inactiveColor: Color,
    val indicatorFill: Color,
    val indicatorBorder: Color,
    val pulseColor: Color,
    val isMonochrome: Boolean,
)

/**
 * Ajusta el color de acento en espacio Oklab para garantizar legibilidad sobre el vidrio (#1C1820):
 * - Si el croma Oklab < 0.045 (carátula en blanco y negro o casi gris): blanco para icono/texto y vidrio neutro.
 * - Si es de color pero oscuro: sube L en Oklab a mínimo 0.65 y asegura contraste WCAG >= 4.5:1.
 */
fun resolveGlassAccent(rawAccent: Color): ResolvedGlassAccent {
    val (l0, a, b) = srgbToOklab(rawAccent)
    val chroma = sqrt(a * a + b * b)

    if (chroma < GlassNavDefaults.MonochromeChromaThreshold) {
        return ResolvedGlassAccent(
            activeColor = Color.White,
            inactiveColor = Color.White.copy(alpha = GlassNavDefaults.InactiveContentAlpha),
            indicatorFill = Color.White.copy(alpha = GlassNavDefaults.NeutralIndicatorFillAlpha),
            indicatorBorder = Color.White.copy(alpha = GlassNavDefaults.NeutralIndicatorBorderAlpha),
            pulseColor = Color.White,
            isMonochrome = true,
        )
    }

    var l = max(l0, GlassNavDefaults.MinOklabLightness)
    var adjusted = oklabToSrgb(l, a, b)
    val glassBg = GlassNavDefaults.GlassSurfaceColor
    var iterations = 0
    while (iterations < 28) {
        val indicatorBg = compositeOver(adjusted.copy(alpha = GlassNavDefaults.IndicatorAccentAlpha), glassBg)
        if (contrastRatio(adjusted, indicatorBg) >= GlassNavDefaults.MinTextContrast) break
        if (l >= 0.96f) break
        l = min(0.96f, l + 0.025f)
        adjusted = oklabToSrgb(l, a, b)
        iterations++
    }

    return ResolvedGlassAccent(
        activeColor = adjusted,
        inactiveColor = androidx.compose.ui.graphics.lerp(
            Color.White,
            adjusted,
            0.38f,
        ).copy(alpha = GlassNavDefaults.InactiveContentAlpha),
        indicatorFill = adjusted.copy(alpha = GlassNavDefaults.IndicatorAccentAlpha),
        indicatorBorder = adjusted.copy(alpha = GlassNavDefaults.IndicatorBorderAlpha),
        pulseColor = adjusted,
        isMonochrome = false,
    )
}

fun Context.isAnimatorScaleZero(): Boolean {
    return runCatching {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}

/**
 * Aplica el acabado de vidrio translúcido con desenfoque real en Android 12+ (Haze)
 * y superficie translúcida más opaca (75%) en Android 8–11.
 */
@Composable
fun Modifier.sondaGlass(
    shape: Shape,
    hazeState: HazeState?,
    blurEnabled: Boolean = true,
    blurRadius: androidx.compose.ui.unit.Dp = GlassNavDefaults.BlurRadius,
    fillAlphaBlur: Float = GlassNavDefaults.GlassFillAlphaBlur,
    fillAlphaFallback: Float = GlassNavDefaults.GlassFillAlphaFallback,
    borderAlpha: Float = GlassNavDefaults.GlassBorderAlpha,
    shadowElevation: androidx.compose.ui.unit.Dp = GlassNavDefaults.GlassShadowElevation,
): Modifier {
    val canBlur = blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    val fillAlpha = if (canBlur) fillAlphaBlur else fillAlphaFallback
    val fillColor = GlassNavDefaults.GlassSurfaceColor.copy(alpha = fillAlpha)

    val shadowModifier = this.shadow(
        elevation = shadowElevation,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.55f),
        spotColor = Color.Black.copy(alpha = 0.65f),
    )

    val base = if (canBlur) {
        shadowModifier
            .clip(shape)
            .hazeEffect(
                state = hazeState!!,
                style = HazeStyle(
                    backgroundColor = fillColor,
                    tint = HazeTint(fillColor),
                    blurRadius = blurRadius,
                ),
            )
    } else {
        shadowModifier
            .clip(shape)
            .background(fillColor)
    }

    return base
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = GlassNavDefaults.GlassTopHighlightAlpha),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.08f),
                ),
            ),
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (borderAlpha + 0.08f).coerceAtMost(0.40f)),
                    Color.White.copy(alpha = borderAlpha * 0.35f),
                    Color.White.copy(alpha = borderAlpha * 0.65f),
                ),
            ),
            shape = shape,
        )
}

@Composable
fun GlassBottomNavBar(
    currentTab: NavTab,
    accent: Color,
    hazeState: HazeState?,
    blurEnabled: Boolean,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = remember {
        listOf(NavTab.HOME, NavTab.EXPLORE, NavTab.RADIO, NavTab.LIBRARY)
    }
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
    val context = LocalContext.current
    val reduceMotion = remember { context.isAnimatorScaleZero() }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val resolvedAccent = remember(accent) { resolveGlassAccent(accent) }

    var prevSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
    var jumpSpan by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex != prevSelectedIndex) {
            jumpSpan = abs(selectedIndex - prevSelectedIndex).toFloat().coerceAtLeast(1f)
            prevSelectedIndex = selectedIndex
        }
    }

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (reduceMotion) {
            tween(durationMillis = 150)
        } else {
            spring(
                dampingRatio = GlassNavDefaults.IndicatorSpringDamping,
                stiffness = GlassNavDefaults.IndicatorSpringStiffness,
            )
        },
        label = "glassNavIndicator",
    )

    val pulseProgress = remember { Animatable(1f) }
    var pulseTabIndex by remember { mutableIntStateOf(selectedIndex) }

    val shape = RoundedCornerShape(GlassNavDefaults.BarCornerRadius)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassNavDefaults.BarHeight)
            .sondaGlass(shape = shape, hazeState = hazeState, blurEnabled = blurEnabled),
    ) {
        val barWidthPx = with(density) { maxWidth.toPx() }
        val barHeightPx = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { GlassNavDefaults.IndicatorMargin.toPx() }
        val indicatorCornerPx = with(density) { GlassNavDefaults.IndicatorCornerRadius.toPx() }
        val tabWidthPx = barWidthPx / tabs.size.toFloat()

        val remainingFraction = (abs(animatedIndex - selectedIndex) / jumpSpan).coerceIn(0f, 1f)
        val travelProgress = 1f - remainingFraction
        val stretchFactor = if (reduceMotion || remainingFraction < 0.005f) {
            0f
        } else {
            sin(Math.PI * travelProgress).toFloat() * GlassNavDefaults.LiquidMaxStretchFraction
        }

        val basePillWidthPx = (tabWidthPx - marginPx * 2f).coerceAtLeast(1f)
        val stretchedWidthPx = (basePillWidthPx * (1f + stretchFactor))
            .coerceAtMost((barWidthPx - marginPx * 2f).coerceAtLeast(1f))
        val centerX = (animatedIndex + 0.5f) * tabWidthPx
        val rawLeftX = centerX - stretchedWidthPx / 2f
        val leftX = rawLeftX.coerceIn(marginPx, (barWidthPx - marginPx - stretchedWidthPx).coerceAtLeast(marginPx))
        val pillHeightPx = (barHeightPx - marginPx * 2f).coerceAtLeast(1f)

        // Pulso cuadrado redondeado al tocar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = pulseProgress.value
                    if (!reduceMotion && p < 1f) {
                        val pulseCenter = (pulseTabIndex + 0.5f) * tabWidthPx
                        val scale = 0.86f + 0.30f * p
                        val pw = basePillWidthPx * scale
                        val ph = pillHeightPx * scale
                        val pxLeft = pulseCenter - pw / 2f
                        val pyTop = (barHeightPx - ph) / 2f
                        val alpha = (1f - p) * 0.36f
                        drawRoundRect(
                            color = resolvedAccent.pulseColor.copy(alpha = alpha),
                            topLeft = Offset(pxLeft, pyTop),
                            size = Size(pw, ph),
                            cornerRadius = CornerRadius(indicatorCornerPx * scale, indicatorCornerPx * scale),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                },
        )

        // Indicador cuadrado redondeado líquido dentro de la barra
        val indicatorShape = RoundedCornerShape(GlassNavDefaults.IndicatorCornerRadius)
        Box(
            modifier = Modifier
                .offset { IntOffset(leftX.roundToInt(), marginPx.roundToInt()) }
                .width(with(density) { stretchedWidthPx.toDp() })
                .height(with(density) { pillHeightPx.toDp() })
                .clip(indicatorShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            resolvedAccent.indicatorFill.copy(alpha = (resolvedAccent.indicatorFill.alpha + 0.08f).coerceAtMost(0.6f)),
                            resolvedAccent.indicatorFill,
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            resolvedAccent.indicatorBorder,
                            resolvedAccent.indicatorBorder.copy(alpha = 0.28f),
                        ),
                    ),
                    shape = indicatorShape,
                ),
        )

        val tabWidthDp = with(density) { tabWidthPx.toDp() }
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, tab ->
                val isSelected = idx == selectedIndex
                val (fullLabel, glyph) = when (tab) {
                    NavTab.HOME -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_home) to Lucide.HOUSE
                    NavTab.EXPLORE -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_explore) to Lucide.COMPASS
                    NavTab.RADIO -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_radio) to Lucide.RADIO
                    NavTab.LIBRARY -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_library) to Lucide.LIBRARY
                    NavTab.JAM -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_jam) to Lucide.USERS
                    NavTab.SETTINGS -> androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.settings_title) to Lucide.SETTINGS
                }
                val labelText = fullLabel
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.0f else 0.94f,
                    animationSpec = if (reduceMotion) {
                        tween(120)
                    } else {
                        spring(
                            dampingRatio = 0.62f,
                            stiffness = Spring.StiffnessMedium,
                        )
                    },
                    label = "tabIconScale",
                )

                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = fullLabel
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pulseTabIndex = idx
                            scope.launch {
                                pulseProgress.snapTo(0f)
                                pulseProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = GlassNavDefaults.TapPulseDurationMs,
                                        easing = FastOutSlowInEasing,
                                    ),
                                )
                            }
                            onSelectTab(tab)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val itemColor = if (isSelected) resolvedAccent.activeColor else resolvedAccent.inactiveColor
                    val cappedDensity = Density(density.density, fontScale = density.fontScale.coerceAtMost(1.15f))
                    CompositionLocalProvider(LocalDensity provides cappedDensity) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            LucideIcon(
                                glyph = glyph,
                                size = 24.sp,
                                tint = itemColor,
                                filled = isSelected,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = if (reduceMotion) 1f else iconScale
                                    scaleY = if (reduceMotion) 1f else iconScale
                                },
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = labelText,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 10.5.sp,
                                color = itemColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Conversión sRGB <-> Oklab y contraste WCAG ---

private fun srgbToLinear(c: Float): Float {
    return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
}

private fun linearToSrgb(c: Float): Float {
    val clamped = c.coerceIn(0f, 1f)
    return if (clamped <= 0.0031308f) 12.92f * clamped else 1.055f * clamped.pow(1f / 2.4f) - 0.055f
}

private fun srgbToOklab(color: Color): Triple<Float, Float, Float> {
    val r = srgbToLinear(color.red)
    val g = srgbToLinear(color.green)
    val b = srgbToLinear(color.blue)

    val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
    val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
    val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)

    val okL = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
    val okA = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
    val okB = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
    return Triple(okL, okA, okB)
}

private fun oklabToSrgb(okL: Float, okA: Float, okB: Float): Color {
    val l = (okL + 0.3963377774f * okA + 0.2158037573f * okB).let { it * it * it }
    val m = (okL - 0.1055613458f * okA - 0.0638541728f * okB).let { it * it * it }
    val s = (okL - 0.0894841775f * okA - 1.2914855480f * okB).let { it * it * it }

    val r = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
    val g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
    val b = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s

    return Color(
        red = linearToSrgb(r),
        green = linearToSrgb(g),
        blue = linearToSrgb(b),
        alpha = 1f,
    )
}

private fun compositeOver(fg: Color, bg: Color): Color {
    val a = fg.alpha
    return Color(
        red = fg.red * a + bg.red * (1f - a),
        green = fg.green * a + bg.green * (1f - a),
        blue = fg.blue * a + bg.blue * (1f - a),
        alpha = 1f,
    )
}

private fun relativeLuminance(c: Color): Float {
    return 0.2126f * srgbToLinear(c.red) +
        0.7152f * srgbToLinear(c.green) +
        0.0722f * srgbToLinear(c.blue)
}

private fun contrastRatio(fg: Color, bg: Color): Float {
    val l1 = relativeLuminance(fg)
    val l2 = relativeLuminance(bg)
    val hi = max(l1, l2)
    val lo = min(l1, l2)
    return (hi + 0.05f) / (lo + 0.05f)
}
