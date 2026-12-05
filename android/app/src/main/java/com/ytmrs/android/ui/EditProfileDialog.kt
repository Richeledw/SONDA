package com.ytmrs.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.ytmrs.android.auth.AuthSession
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

@Composable
fun EditProfileDialog(
    currentLocalName: String?,
    currentLocalPhotoPath: String?,
    session: AuthSession?,
    onSave: (name: String?, photoPath: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalYtmAccent.current

    var draftName by remember {
        mutableStateOf((currentLocalName ?: session?.accountName.orEmpty()).take(30))
    }
    var draftPhotoPath by remember { mutableStateOf(currentLocalPhotoPath) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var savingPhoto by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = decodeSampledBitmap(context, uri)
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val cropBmp = pendingCropBitmap
    if (cropBmp != null) {
        CircleCropDialog(
            bitmap = cropBmp,
            accent = accent,
            saving = savingPhoto,
            onCancel = {
                pendingCropBitmap = null
            },
            onApply = { scale, offsetX, offsetY, boxSizePx ->
                savingPhoto = true
                scope.launch {
                    val saved = saveCroppedCircleBitmap(
                        context = context,
                        src = cropBmp,
                        userScale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        viewportSizePx = boxSizePx,
                    )
                    if (saved != null) {
                        draftPhotoPath = saved
                    }
                    savingPhoto = false
                    pendingCropBitmap = null
                }
            },
        )
        return
    }

    val previewModel: Any? = draftPhotoPath?.takeIf { File(it).exists() } ?: session?.accountPhoto

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(YtmColors.Menu)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(YtmRadii.Panel))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(2.dp, accent.copy(alpha = 0.65f), CircleShape)
                    .clickable(enabled = !savingPhoto) {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = StringsEs.SIGNED_IN_AS,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LucideIcon(glyph = Lucide.CIRCLE_USER, size = 40.sp, tint = YtmColors.TextDim)
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_tap_photo),
                fontFamily = YtmFonts.Inter,
                fontSize = 12.5.sp,
                color = accent,
                modifier = Modifier.clickable(enabled = !savingPhoto) {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_name_label),
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = YtmColors.TextDim,
                )
                Text(
                    text = "${draftName.length}/30",
                    fontFamily = YtmFonts.Inter,
                    fontSize = 12.sp,
                    color = YtmColors.TextFaint,
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draftName.isEmpty()) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_name_hint),
                        fontFamily = YtmFonts.Inter,
                        fontSize = 14.sp,
                        color = YtmColors.TextFaint,
                    )
                }
                BasicTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(30) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = YtmFonts.Inter,
                        fontSize = 14.sp,
                        color = YtmColors.Text,
                    ),
                    cursorBrush = SolidColor(YtmColors.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_local_note),
                fontFamily = YtmFonts.Inter,
                fontSize = 11.5.sp,
                color = YtmColors.TextFaint,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(YtmColors.Text)
                        .clickable {
                            val cleanName = draftName.trim().take(30).takeIf { it.isNotEmpty() }
                            onSave(cleanName, draftPhotoPath)
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_save),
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

@Composable
private fun CircleCropDialog(
    bitmap: Bitmap,
    accent: Color,
    saving: Boolean,
    onCancel: () -> Unit,
    onApply: (scale: Float, offsetX: Float, offsetY: Float, boxSizePx: Float) -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var boxSizePx by remember { mutableFloatStateOf(600f) }
    val imageBmp = remember(bitmap) { bitmap.asImageBitmap() }

    Dialog(onDismissRequest = onCancel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(YtmRadii.Panel))
                .background(YtmColors.Menu)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(YtmRadii.Panel))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_crop_title),
                fontFamily = YtmFonts.Inter,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = YtmColors.Text,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.edit_profile_crop_hint),
                fontFamily = YtmFonts.Inter,
                fontSize = 12.5.sp,
                color = YtmColors.TextDim,
            )
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(YtmColors.Bg)
                    .border(2.dp, accent, CircleShape)
                    .onSizeChanged { boxSizePx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            val maxOffset = boxSizePx * (nextScale - 1f) * 0.65f + boxSizePx * 0.25f
                            scale = nextScale
                            offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                            offsetY = (offsetY + pan.y).coerceIn(-maxOffset, maxOffset)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = imageBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        },
                )
            }

            Spacer(Modifier.height(12.dp))
            Slider(
                value = scale,
                onValueChange = { scale = it },
                valueRange = 1f..4f,
                colors = SliderDefaults.colors(
                    thumbColor = YtmColors.Text,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                ),
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !saving, onClick = onCancel)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel),
                        fontFamily = YtmFonts.Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = YtmColors.TextDim,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(YtmColors.Text)
                        .clickable(enabled = !saving) {
                            onApply(scale, offsetX, offsetY, boxSizePx)
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = if (saving) androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_saving) else androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_apply),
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

private suspend fun decodeSampledBitmap(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            while (maxDim / sample > 1280) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

private suspend fun saveCroppedCircleBitmap(
    context: Context,
    src: Bitmap,
    userScale: Float,
    offsetX: Float,
    offsetY: Float,
    viewportSizePx: Float,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val outSize = 512
        val output = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val radius = outSize / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

        val baseScale = max(outSize.toFloat() / src.width, outSize.toFloat() / src.height)
        val totalScale = baseScale * userScale
        val ratioToOut = outSize.toFloat() / viewportSizePx.coerceAtLeast(1f)

        val matrix = Matrix().apply {
            postTranslate(-src.width / 2f, -src.height / 2f)
            postScale(totalScale, totalScale)
            postTranslate(radius + offsetX * ratioToOut, radius + offsetY * ratioToOut)
        }
        canvas.drawBitmap(src, matrix, paint)

        deleteOldLocalPhotos(context)
        val outFile = File(context.filesDir, "local_profile_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos ->
            output.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        output.recycle()
        outFile.absolutePath
    }.getOrNull()
}

private fun deleteOldLocalPhotos(context: Context) {
    context.filesDir.listFiles { _, name -> name.startsWith("local_profile_") && name.endsWith(".png") }
        ?.forEach { it.delete() }
}
