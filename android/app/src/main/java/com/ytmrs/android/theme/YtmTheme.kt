package com.ytmrs.android.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.R

/**
 * Tokens visuales exactos de `src/theme.rs` y `assets/themes/presets/ytm-rs.json`.
 */
object YtmColors {
    val Bg = Color(0xFF0C0A0E)
    val Surface = Color(0xFF1C1820)
    val Menu = Color(0xFF26222A)
    val MenuAlpha = 0.85f
    val Text = Color(0xFFF2F0F5)
    val TextDim = Color(0xFFB2ACBA)
    val TextFaint = Color(0xFF827C8C)
    val DefaultAccent = Color(0xFFFF3048)
    val BarAlpha = 0.55f
    val OnText = Color(0xFF0F0F0F)
}

object YtmRadii {
    val Card = 8.dp
    val Thumb = 5.dp
    val Panel = 14.dp
    val Search = 21.dp
    val Cover = 12.dp
    val Bar = 18.dp
    val BarHeight = 86.dp
    val Chip = 8.dp
}

object YtmFonts {
    val Inter = FontFamily(
        Font(R.font.inter_light, FontWeight.Light),
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_extrabold, FontWeight.ExtraBold),
    )

    val DmSans = FontFamily(
        Font(R.font.dmsans_regular, FontWeight.Normal),
        Font(R.font.dmsans_medium, FontWeight.Medium),
        Font(R.font.dmsans_semibold, FontWeight.SemiBold),
        Font(R.font.dmsans_bold, FontWeight.Bold),
    )

    val Figtree = FontFamily(
        Font(R.font.figtree_regular, FontWeight.Normal),
        Font(R.font.figtree_medium, FontWeight.Medium),
        Font(R.font.figtree_semibold, FontWeight.SemiBold),
        Font(R.font.figtree_extrabold, FontWeight.ExtraBold),
    )

    val GoogleSansFlex = FontFamily(
        Font(R.font.googlesansflex_regular, FontWeight.Normal),
        Font(R.font.googlesansflex_medium, FontWeight.Medium),
        Font(R.font.googlesansflex_semibold, FontWeight.SemiBold),
        Font(R.font.googlesansflex_bold, FontWeight.Bold),
    )

    val InstrumentSans = FontFamily(
        Font(R.font.instrumentsans_regular, FontWeight.Normal),
        Font(R.font.instrumentsans_medium, FontWeight.Medium),
        Font(R.font.instrumentsans_semibold, FontWeight.SemiBold),
    )

    val Lucide = FontFamily(
        Font(R.font.lucide, FontWeight.Normal),
    )
}

/**
 * Codepoints exactos de `lucide.ttf` definidos en `src/theme.rs` (`pub mod icon`).
 */
object Lucide {
    const val HOUSE = "\uE0F5"
    const val COMPASS = "\uE09B"
    const val LIBRARY = "\uE100"
    const val SEARCH = "\uE151"
    const val CHEVRON_LEFT = "\uE06E"
    const val CHEVRON_RIGHT = "\uE06F"
    const val CHEVRON_UP = "\uE070"
    const val CHEVRON_DOWN = "\uE06D"
    const val PLAY = "\uE13C"
    const val PAUSE = "\uE12E"
    const val SKIP_BACK = "\uE15F"
    const val SKIP_FORWARD = "\uE160"
    const val SHUFFLE = "\uE15E"
    const val REPEAT = "\uE146"
    const val REPEAT_1 = "\uE1FD"
    const val HEART = "\uE0F2"
    const val THUMBS_DOWN = "\uE189"
    const val LIST_MUSIC = "\uE2E0"
    const val MIC_VOCAL = "\uE349"
    const val X = "\uE1B2"
    const val ELLIPSIS_VERTICAL = "\uE0B7"
    const val RADIO = "\uE142"
    const val DISC_3 = "\uE494"
    const val USER = "\uE19F"
    const val SETTINGS = "\uE154"
    const val MUSIC = "\uE122"
    const val CIRCLE_USER = "\uE461"
    const val USERS = "\uE1A4"
    const val HEADPHONES = "\uE0F1"
    const val HISTORY = "\uE1F5"
    const val LOG_OUT = "\uE10E"
    const val DOWNLOAD = "\uE0B2"
    const val TRASH_2 = "\uE18E"
}

@Composable
fun LucideIcon(
    glyph: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 20.sp,
    tint: Color = YtmColors.Text,
) {
    Text(
        text = glyph,
        fontFamily = YtmFonts.Lucide,
        fontSize = size,
        lineHeight = size,
        textAlign = TextAlign.Center,
        style = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        ),
        color = tint,
        modifier = modifier,
    )
}

private val PlayVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SondaPlay",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Centroide del triángulo alineado exactamente con x=12
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7.45f, 4.5f)
            lineTo(20.95f, 12.0f)
            lineTo(7.45f, 19.5f)
            close()
        }
    }.build()
}

private val PauseVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SondaPause",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(7.0f, 5.0f)
            lineTo(10.0f, 5.0f)
            lineTo(10.0f, 19.0f)
            lineTo(7.0f, 19.0f)
            close()
            moveTo(14.0f, 5.0f)
            lineTo(17.0f, 5.0f)
            lineTo(17.0f, 19.0f)
            lineTo(14.0f, 19.0f)
            close()
        }
    }.build()
}

@Composable
fun PlayPauseVectorIcon(
    isPlaying: Boolean,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Image(
        imageVector = if (isPlaying) PauseVector else PlayVector,
        contentDescription = androidx.compose.ui.res.stringResource(if (isPlaying) com.ytmrs.android.R.string.cd_pause else com.ytmrs.android.R.string.cd_play),
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

private val ShareVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SondaShare",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(4f, 12f)
            verticalLineTo(20f)
            arcTo(2f, 2f, 0f, false, false, 6f, 22f)
            horizontalLineTo(18f)
            arcTo(2f, 2f, 0f, false, false, 20f, 20f)
            verticalLineTo(12f)
            moveTo(16f, 6f)
            lineTo(12f, 2f)
            lineTo(8f, 6f)
            moveTo(12f, 2f)
            verticalLineTo(15f)
        }
    }.build()
}

private val CastTvVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "SondaCastTv",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(2f, 16.1f)
            arcTo(5f, 5f, 0f, false, true, 5.9f, 20f)
            moveTo(2f, 12.05f)
            arcTo(9f, 9f, 0f, false, true, 9.95f, 20f)
            moveTo(2f, 8f)
            verticalLineTo(6f)
            arcTo(2f, 2f, 0f, false, true, 4f, 4f)
            horizontalLineTo(20f)
            arcTo(2f, 2f, 0f, false, true, 22f, 6f)
            verticalLineTo(18f)
            arcTo(2f, 2f, 0f, false, true, 20f, 20f)
            horizontalLineTo(14f)
            moveTo(2f, 20f)
            lineTo(2.01f, 20f)
        }
    }.build()
}

@Composable
fun ShareVectorIcon(size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Image(
        imageVector = ShareVector,
        contentDescription = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.cd_share),
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

@Composable
fun CastTvVectorIcon(size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Image(
        imageVector = CastTvVector,
        contentDescription = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.cd_cast_tv),
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

val LocalYtmAccent = staticCompositionLocalOf { YtmColors.DefaultAccent }

private val YtmTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        color = YtmColors.Text,
    ),
    headlineMedium = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        color = YtmColors.Text,
    ),
    titleLarge = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        color = YtmColors.Text,
    ),
    titleMedium = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = YtmColors.Text,
    ),
    bodyLarge = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        color = YtmColors.Text,
    ),
    bodyMedium = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        color = YtmColors.TextDim,
    ),
    labelMedium = TextStyle(
        fontFamily = YtmFonts.Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = YtmColors.TextDim,
    ),
)

@Composable
fun YtmTheme(
    accent: Color = YtmColors.DefaultAccent,
    content: @Composable () -> Unit,
) {
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = YtmColors.OnText,
        background = YtmColors.Bg,
        onBackground = YtmColors.Text,
        surface = YtmColors.Surface,
        onSurface = YtmColors.Text,
        surfaceVariant = YtmColors.Menu,
        onSurfaceVariant = YtmColors.TextDim,
    )
    CompositionLocalProvider(LocalYtmAccent provides accent) {
        MaterialTheme(
            colorScheme = scheme,
            typography = YtmTypography,
            shapes = androidx.compose.material3.Shapes(
                small = RoundedCornerShape(YtmRadii.Thumb),
                medium = RoundedCornerShape(YtmRadii.Card),
                large = RoundedCornerShape(YtmRadii.Panel),
            ),
            content = content,
        )
    }
}
