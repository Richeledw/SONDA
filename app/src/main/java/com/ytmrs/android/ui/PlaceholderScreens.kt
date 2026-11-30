package com.ytmrs.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii

@Composable
fun PlaceholderTabScreen(
    title: String,
    glyph: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = title,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(YtmColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(YtmRadii.Panel))
                .padding(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucideIcon(glyph = glyph, size = 24.sp, tint = YtmColors.Text)
                Text(
                    text = description,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 14.sp,
                    color = YtmColors.TextDim,
                )
            }
        }
    }
}

@Composable
fun ExplorePlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = StringsEs.NAV_EXPLORE,
        glyph = Lucide.COMPASS,
        description = "Éxitos, Estados de ánimo y momentos, y Géneros.",
        modifier = modifier,
    )
}

@Composable
fun LibraryPlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = StringsEs.NAV_LIBRARY,
        glyph = Lucide.LIBRARY,
        description = StringsEs.LIBRARY_SIGN_IN_HINT,
        modifier = modifier,
    )
}

@Composable
fun JamPlaceholder(modifier: Modifier = Modifier) {
    PlaceholderTabScreen(
        title = StringsEs.NAV_LISTEN_TOGETHER,
        glyph = Lucide.USERS,
        description = "${StringsEs.JAM_INTRO}\n\n(${StringsEs.PHASE_2_HINT})",
        modifier = modifier,
    )
}

@Composable
fun SettingsPlaceholder(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pm = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var ignoringBattery by remember {
        mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = StringsEs.SETTINGS_TITLE,
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Reproducción",
            fontFamily = YtmFonts.Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = YtmColors.Text,
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(YtmColors.Surface.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(YtmRadii.Panel))
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reproducción en segundo plano sin restricciones",
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = YtmColors.Text,
                )
                Text(
                    text = if (ignoringBattery) {
                        "La optimización de batería ya está desactivada para SONDA."
                    } else {
                        "Evita que el sistema cierre la música al apagar la pantalla o minimizar la app."
                    },
                    fontFamily = YtmFonts.Inter,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                )
                if (!ignoringBattery) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(YtmColors.Text)
                            .clickable {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                                ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Desactivar optimización de batería",
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = YtmColors.OnText,
                        )
                    }
                }
            }
        }
    }
}
