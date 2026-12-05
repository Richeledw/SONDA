package com.ytmrs.android.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ytmrs.android.R
import com.ytmrs.android.theme.StringsEs
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val SondaLogoGradient = listOf(
    Color(0xFF19E6D2),
    Color(0xFF14B8FF),
    Color(0xFF4A55FF),
    Color(0xFFA63BF2),
    Color(0xFFFF3FB5),
    Color(0xFFFF5A6A),
    Color(0xFFFFA11F),
    Color(0xFFFFD21F),
)

private const val ONBOARDING_TOTAL_MS = 4200f

/**
 * Construye el Path normalizado (0..1 x 0..1) con extremos redondeados de `ic_sonda_wave_gradient.xml`.
 */
private fun buildNormalizedSondaWavePath(): Path {
    fun nx(x: Float) = (x - 62f) / 1127.5f
    fun ny(y: Float) = (y - 423f) / 330f
    return Path().apply {
        moveTo(nx(82f), ny(615f))
        cubicTo(nx(163.5f), ny(615f), nx(163.5f), ny(517f), nx(245f), ny(517f))
        cubicTo(nx(315f), ny(517f), nx(315f), ny(647f), nx(385f), ny(647f))
        cubicTo(nx(480f), ny(647f), nx(480f), ny(423f), nx(575f), ny(423f))
        cubicTo(nx(675f), ny(423f), nx(675f), ny(628f), nx(775f), ny(628f))
        cubicTo(nx(852.5f), ny(628f), nx(852.5f), ny(517f), nx(930f), ny(517f))
        cubicTo(nx(995f), ny(517f), nx(995f), ny(617f), nx(1060f), ny(617f))
        cubicTo(nx(1116f), ny(617f), nx(1116f), ny(605f), nx(1172f), ny(605f))
        arcTo(
            rect = Rect(nx(1172f - 17.5f), ny(605f), nx(1172f + 17.5f), ny(640f)),
            startAngleDegrees = -90f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false,
        )
        cubicTo(nx(1141f), ny(640f), nx(1141f), ny(660f), nx(1110f), ny(660f))
        cubicTo(nx(1042.5f), ny(660f), nx(1042.5f), ny(596f), nx(975f), ny(596f))
        cubicTo(nx(882.5f), ny(596f), nx(882.5f), ny(753f), nx(790f), ny(753f))
        cubicTo(nx(700f), ny(753f), nx(700f), ny(533f), nx(610f), ny(533f))
        cubicTo(nx(512.5f), ny(533f), nx(512.5f), ny(733f), nx(415f), ny(733f))
        cubicTo(nx(320f), ny(733f), nx(320f), ny(573f), nx(225f), ny(573f))
        cubicTo(nx(153.5f), ny(573f), nx(153.5f), ny(655f), nx(82f), ny(655f))
        arcTo(
            rect = Rect(nx(82f - 20f), ny(615f), nx(82f + 20f), ny(655f)),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false,
        )
        close()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeScreen(
    initialName: String?,
    jamActive: Boolean = false,
    onCompleteWithName: (String?) -> Unit,
    onSignInWithGoogle: (String?) -> Unit,
    onSkip: (String?) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable(initialName) { mutableStateOf(initialName.orEmpty()) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = remember { context.isAnimatorScaleZero() }

    var skipped by rememberSaveable { mutableStateOf(reduceMotion) }
    val masterMs = remember { Animatable(if (skipped) ONBOARDING_TOTAL_MS else 0f) }
    var hapticFired by remember { mutableStateOf(skipped) }

    LaunchedEffect(skipped) {
        if (skipped) {
            masterMs.snapTo(ONBOARDING_TOTAL_MS)
        } else {
            masterMs.animateTo(
                targetValue = ONBOARDING_TOTAL_MS,
                animationSpec = tween(
                    durationMillis = ONBOARDING_TOTAL_MS.toInt(),
                    easing = LinearEasing,
                ),
            )
        }
    }

    val pastHaptic by remember { derivedStateOf { skipped || masterMs.value >= 1400f } }
    val isDocked by remember { derivedStateOf { skipped || reduceMotion || masterMs.value >= 3300f } }
    val showForm by remember { derivedStateOf { skipped || reduceMotion || masterMs.value >= 3550f } }

    LaunchedEffect(pastHaptic) {
        if (pastHaptic && !hapticFired && !reduceMotion) {
            hapticFired = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BackHandler(enabled = step == 1) {
        step = 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0A0E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!skipped && masterMs.value < ONBOARDING_TOTAL_MS) {
                    skipped = true
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = masterMs.value
                    alpha = when {
                        reduceMotion || skipped -> 1f
                        t < 400f -> FastOutSlowInEasing.transform((t / 400f).coerceIn(0f, 1f)) * 0.45f
                        t < 2400f -> 0.45f + 0.35f * FastOutSlowInEasing.transform(((t - 400f) / 2000f).coerceIn(0f, 1f))
                        else -> 0.80f + 0.20f * FastOutSlowInEasing.transform(((t - 2400f) / 900f).coerceIn(0f, 1f))
                    }
                },
        ) {
            SondaAurora(
                primaryColor = Color(0xFF14B8FF),
                secondaryColor = Color(0xFFA63BF2),
                tertiaryColor = Color(0xFFFF3FB5),
            )
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "welcomeStep",
        ) { currentStep ->
            if (currentStep == 0) {
                val baseNormalizedPath = remember { buildNormalizedSondaWavePath() }
                val drawPath = remember { Path() }
                val scaleMatrix = remember { Matrix() }
                val density = LocalDensity.current
                val glowCenters = remember {
                    listOf(
                        0.14f to Color(0xFF19E6D2),
                        0.38f to Color(0xFF4A55FF),
                        0.64f to Color(0xFFFF3FB5),
                        0.88f to Color(0xFFFFA11F),
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    val containerW = constraints.maxWidth.toFloat()
                    val containerH = constraints.maxHeight.toFloat()
                    val padH = with(density) { 24.dp.toPx() }
                    val targetDockTop = with(density) { 44.dp.toPx() }
                    val targetDockW = with(density) { 112.dp.toPx() }
                    val targetDockH = with(density) { 36.dp.toPx() }

                    // Resplandor y onda dibujados en fase de dibujo sin recomposiciones
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val t = masterMs.value
                        val waveDrawFraction = if (skipped) 1f else FastOutSlowInEasing.transform(((t - 400f) / 1000f).coerceIn(0f, 1f))
                        if (waveDrawFraction <= 0.005f) return@Canvas

                        val growFraction = if (skipped) 1f else FastOutSlowInEasing.transform(((t - 1400f) / 1000f).coerceIn(0f, 1f))
                        val colorFlood = if (skipped) 1f else FastOutSlowInEasing.transform(((t - 1400f) / 850f).coerceIn(0f, 1f))
                        val shimmerFrac = if (skipped) -1f else ((t - 1650f) / 750f).coerceIn(0f, 1f)
                        val dockFraction = if (skipped) 1f else FastOutSlowInEasing.transform(((t - 2400f) / 900f).coerceIn(0f, 1f))
                        val breathe = if (t in 2400f..3300f && !skipped) {
                            1f + 0.06f * sin(((t - 2400f) / 900f) * 2f * PI.toFloat())
                        } else {
                            1f
                        }

                        val initialW = containerW * 0.38f
                        val expandedW = containerW * 0.90f
                        val currentCenterW = initialW + (expandedW - initialW) * growFraction
                        val currentCenterH = currentCenterW * (330f / 1127.5f)

                        val waveW = currentCenterW + (targetDockW - currentCenterW) * dockFraction
                        val waveH = (currentCenterH + (targetDockH - currentCenterH) * dockFraction) * breathe

                        val startCenterX = (containerW - waveW) / 2f
                        val startCenterY = (containerH - waveH) * 0.44f
                        val waveX = startCenterX + (padH - startCenterX) * dockFraction
                        val waveY = startCenterY + (targetDockTop - startCenterY) * dockFraction

                        val glowAlpha = if (skipped) 0.22f else (colorFlood * (1f - 0.55f * dockFraction)) * 0.45f
                        if (glowAlpha > 0.01f) {
                            val cy = waveY + waveH * 0.5f
                            val radius = (waveW * 0.42f).coerceAtLeast(140f)
                            glowCenters.forEach { (xFrac, col) ->
                                val cx = waveX + waveW * xFrac
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            col.copy(alpha = glowAlpha * 0.70f),
                                            col.copy(alpha = glowAlpha * 0.22f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(cx, cy),
                                        radius = radius,
                                    ),
                                    radius = radius,
                                    center = Offset(cx, cy),
                                )
                            }
                        }

                        if (!isDocked) {
                            drawPath.reset()
                            drawPath.addPath(baseNormalizedPath)
                            scaleMatrix.reset()
                            scaleMatrix.translate(waveX, waveY, 0f)
                            scaleMatrix.scale(waveW, waveH, 1f)
                            drawPath.transform(scaleMatrix)

                            clipRect(left = waveX, right = waveX + waveW * waveDrawFraction) {
                                if (colorFlood < 0.99f) {
                                    drawPath(
                                        path = drawPath,
                                        color = Color.White.copy(alpha = 1f - colorFlood * 0.15f),
                                    )
                                }
                                if (colorFlood > 0.01f) {
                                    clipRect(left = waveX, right = waveX + waveW * colorFlood) {
                                        drawPath(
                                            path = drawPath,
                                            brush = Brush.horizontalGradient(
                                                colors = SondaLogoGradient,
                                                startX = waveX,
                                                endX = waveX + waveW,
                                            ),
                                        )
                                    }
                                }
                                if (shimmerFrac in 0.01f..0.99f) {
                                    val sx = waveX + waveW * shimmerFrac
                                    val sw = waveW * 0.24f
                                    drawPath(
                                        path = drawPath,
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.White.copy(alpha = 0.72f),
                                                Color.Transparent,
                                            ),
                                            startX = sx - sw,
                                            endX = sx + sw,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    if (isDocked) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_sonda_wave_gradient),
                            contentDescription = "SONDA",
                            modifier = Modifier
                                .offset { IntOffset(padH.roundToInt(), targetDockTop.roundToInt()) }
                                .width(with(density) { targetDockW.toDp() })
                                .height(with(density) { targetDockH.toDp() }),
                        )
                    }

                    // Contenido inferior (título palabra por palabra + campo nombre + botón Siguiente)
                    val welcomeTitle = stringResource(R.string.welcome_title)
                    val titleWords = remember(welcomeTitle) {
                        welcomeTitle.split(' ').filter { it.isNotBlank() }
                    }
                    val formCascade by animateFloatAsState(
                        targetValue = if (showForm) 1f else 0f,
                        animationSpec = if (reduceMotion || skipped) {
                            tween(150)
                        } else {
                            spring(dampingRatio = 0.78f, stiffness = 360f)
                        },
                        label = "welcomeFormCascade",
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        Spacer(Modifier.height(96.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val slidePx = with(density) { 8.dp.toPx() }
                            titleWords.forEachIndexed { idx, word ->
                                val wordStart = 3300f + idx * 70f
                                Text(
                                    text = word,
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 32.sp,
                                    lineHeight = 38.sp,
                                    color = YtmColors.Text,
                                    modifier = Modifier.graphicsLayer {
                                        val rawP = if (skipped || reduceMotion) 1f else ((masterMs.value - wordStart) / 280f).coerceIn(0f, 1f)
                                        val wp = FastOutSlowInEasing.transform(rawP)
                                        alpha = wp
                                        translationY = if (reduceMotion) 0f else (1f - wp) * slidePx
                                    },
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Column(
                            modifier = Modifier.graphicsLayer {
                                alpha = formCascade
                                translationY = if (reduceMotion) 0f else (1f - formCascade) * with(density) { 28.dp.toPx() }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.welcome_name_prompt),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = YtmColors.Text,
                            )
                            Spacer(Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(27.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(27.dp))
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (name.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.welcome_name_hint),
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 17.sp,
                                        color = YtmColors.Text.copy(alpha = 0.45f),
                                    )
                                }
                                BasicTextField(
                                    value = name,
                                    onValueChange = { if (it.length <= 40) name = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = YtmFonts.Inter,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 17.sp,
                                        color = YtmColors.Text,
                                    ),
                                    cursorBrush = SolidColor(YtmColors.Text),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            focusManager.clearFocus()
                                            step = 1
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            val helperText = if (jamActive) {
                                stringResource(R.string.welcome_name_helper_jam)
                            } else {
                                stringResource(R.string.welcome_name_helper)
                            }
                            Text(
                                text = helperText,
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = YtmColors.Text.copy(alpha = 0.68f),
                            )
                            Spacer(Modifier.height(18.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color.White.copy(alpha = 0.88f))
                                    .clickable {
                                        focusManager.clearFocus()
                                        step = 1
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.welcome_next),
                                    fontFamily = YtmFonts.Inter,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = YtmColors.OnText,
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { step = 0 },
                        contentAlignment = Alignment.Center,
                    ) {
                        LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 20.sp, tint = YtmColors.Text)
                    }

                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = stringResource(R.string.welcome_connect_title),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 32.sp,
                        lineHeight = 38.sp,
                        color = YtmColors.Text,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.welcome_connect_desc),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        color = YtmColors.Text.copy(alpha = 0.78f),
                    )

                    Spacer(Modifier.weight(1f))

                    val trimmedName = name.trim().takeIf { it.isNotEmpty() }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(YtmColors.Text)
                            .clickable {
                                onCompleteWithName(trimmedName)
                                onSignInWithGoogle(trimmedName)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            GoogleGIcon(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = StringsEs.SIGN_IN_GOOGLE,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                            .clickable {
                                onCompleteWithName(trimmedName)
                                onSkip(trimmedName)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_skip_signin),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = YtmColors.Text,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun GoogleGIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val strokeWidth = w * 0.20f
        val inset = strokeWidth / 2f
        val arcSize = Size(w - strokeWidth, w - strokeWidth)
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style,
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style,
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style,
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 50f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = style,
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.50f, w * 0.50f),
            end = Offset(w - inset * 0.6f, w * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt,
        )
    }
}
