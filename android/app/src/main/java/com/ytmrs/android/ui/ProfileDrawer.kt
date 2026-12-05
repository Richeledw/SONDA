package com.ytmrs.android.ui

import com.ytmrs.android.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ytmrs.android.auth.AuthSession
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import dev.chrisbanes.haze.HazeState

@Composable
fun ProfileDrawer(
    visible: Boolean,
    session: AuthSession?,
    displayName: String?,
    photoModel: Any?,
    hazeState: HazeState? = null,
    blurEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onEditProfileClick: () -> Unit,
    onSignInClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onJamClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAboutClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(200)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = GlassNavDefaults.DrawerScrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(250)),
            exit = slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(210)),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            val drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.88f)
                    .sondaGlass(
                        shape = drawerShape,
                        hazeState = hazeState,
                        blurEnabled = blurEnabled,
                        blurRadius = GlassNavDefaults.DrawerBlurRadius,
                        fillAlphaBlur = GlassNavDefaults.DrawerGlassFillAlphaBlur,
                        fillAlphaFallback = GlassNavDefaults.DrawerGlassFillAlphaFallback,
                        borderAlpha = 0f,
                        shadowElevation = GlassNavDefaults.DrawerShadowElevation,
                    )
                    .drawWithContent {
                        drawContent()
                        val r = 24.dp.toPx()
                        val strokePx = 1.dp.toPx()
                        val half = strokePx / 2f
                        val w = size.width - half
                        val h = size.height
                        val rightEdge = Path().apply {
                            moveTo(w - r, half)
                            arcTo(
                                rect = Rect(w - 2 * r, half, w, half + 2 * r),
                                startAngleDegrees = -90f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false,
                            )
                            lineTo(w, h - r - half)
                            arcTo(
                                rect = Rect(w - 2 * r, h - 2 * r - half, w, h - half),
                                startAngleDegrees = 0f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false,
                            )
                        }
                        drawPath(
                            path = rightEdge,
                            color = Color.White.copy(alpha = GlassNavDefaults.DrawerBorderAlpha),
                            style = Stroke(width = strokePx),
                        )
                    }
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag < -90f) {
                                    onDismiss()
                                }
                            },
                        )
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                // Tarjeta de encabezado de perfil
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(YtmRadii.Panel))
                        .background(YtmColors.Surface)
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(YtmRadii.Panel))
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable {
                                    onDismiss()
                                    onEditProfileClick()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (photoModel != null) {
                                AsyncImage(
                                    model = photoModel,
                                    contentDescription = displayName ?: StringsEs.SIGNED_IN_AS,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                LucideIcon(glyph = Lucide.CIRCLE_USER, size = 28.sp, tint = YtmColors.TextDim)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName ?: StringsEs.NOT_SIGNED_IN,
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = YtmColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (session != null) {
                                    androidx.compose.ui.res.stringResource(R.string.profile_account)
                                } else {
                                    androidx.compose.ui.res.stringResource(R.string.profile_signin_library)
                                },
                                fontFamily = YtmFonts.Inter,
                                fontSize = 12.5.sp,
                                color = YtmColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable {
                                onDismiss()
                                onEditProfileClick()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(R.string.profile_edit),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = YtmColors.Text,
                        )
                    }

                    if (session == null) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(YtmColors.Text)
                                .clickable {
                                    onDismiss()
                                    onSignInClick()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(R.string.settings_sign_in_with_google),
                                fontFamily = YtmFonts.Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = YtmColors.OnText,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                DrawerMenuRow(
                    glyph = Lucide.HISTORY,
                    title = androidx.compose.ui.res.stringResource(R.string.profile_history),
                    onClick = {
                        onDismiss()
                        onHistoryClick()
                    },
                )
                DrawerMenuRow(
                    glyph = Lucide.USERS,
                    title = androidx.compose.ui.res.stringResource(R.string.nav_jam),
                    onClick = {
                        onDismiss()
                        onJamClick()
                    },
                )
                DrawerMenuRow(
                    glyph = Lucide.SETTINGS,
                    title = StringsEs.SETTINGS_TITLE,
                    onClick = {
                        onDismiss()
                        onSettingsClick()
                    },
                )
                DrawerMenuRow(
                    glyph = Lucide.MUSIC,
                    title = androidx.compose.ui.res.stringResource(R.string.profile_about_sonda),
                    onClick = {
                        onDismiss()
                        onAboutClick()
                    },
                )

                if (session != null) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.07f)),
                    )
                    Spacer(Modifier.height(8.dp))
                    DrawerMenuRow(
                        glyph = Lucide.LOG_OUT,
                        title = StringsEs.SIGN_OUT,
                        onClick = {
                            onDismiss()
                            onSignOutClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerMenuRow(
    glyph: String,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(YtmRadii.Card))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LucideIcon(glyph = glyph, size = 20.sp, tint = YtmColors.Text)
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 15.5.sp,
            color = YtmColors.Text,
            modifier = Modifier.weight(1f),
        )
    }
}
