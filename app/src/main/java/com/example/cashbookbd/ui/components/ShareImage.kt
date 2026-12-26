package com.example.cashbookbd.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sends [body] -- something already drawn on screen -- to another app as a PNG,
 * under a band of [zone] carrying [title]. The last shared picture is replaced,
 * so the cache never fills up.
 */
suspend fun shareImage(context: Context, title: String, body: ImageBitmap, background: Color, zone: Color, onZone: Color) {
    val file = withContext(Dispatchers.IO) {
        // A layer's bitmap may live on the GPU, which a plain Canvas cannot read.
        val content = body.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        val unit = context.resources.displayMetrics.density
        val gap = 20 * unit
        val band = 52 * unit
        val picture = Bitmap.createBitmap(
            (content.width + 2 * gap).toInt(), (band + content.height + 2 * gap).toInt(), Bitmap.Config.ARGB_8888,
        )
        Canvas(picture).apply {
            drawColor(background.toArgb())
            drawRect(0f, 0f, width.toFloat(), band, Paint().apply { color = zone.toArgb() })
            val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onZone.toArgb()
                textSize = 18 * unit
                typeface = Typeface.DEFAULT_BOLD
            }
            drawText(title, gap, band / 2 - (ink.ascent() + ink.descent()) / 2, ink)
            drawBitmap(content, gap, band + gap, null)
        }
        val folder = File(context.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
        File(folder, title.replace(Regex("[^A-Za-z0-9-]+"), "_") + ".png").apply {
            outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.openOrSay(Intent.createChooser(send, title))
}
