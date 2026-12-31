package com.zerotoempire.game

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Localized content drawn into the outbound social share card. */
internal data class ShareCardData(
    val kicker: String,
    val originLabel: String,
    val currentLabel: String,
    val originEra: String,
    val eraIndex: Int,
    val districtsLabel: String,
    val ownedDistricts: Int,
    val skyline: List<Int>,
    val featuredDistrict: String?,
    val genreLabel: String,
    val headline: String,
    val body: String,
    val eraLabel: String,
    val eraValue: String,
    val dynastyLabel: String,
    val dynastyValue: String,
    val capitalLabel: String,
    val capitalValue: String,
    val signature: String,
    val tagline: String,
    val playLabel: String,
)

/**
 * Renders a self-contained 1080x1350 PNG share card with the same dark navy / gold /
 * cyan language as the game, plus captures the copy that accompanies the image.
 */
internal object EmpireShareCard {
    private const val W = 1080
    private const val H = 1350
    private const val BRAND = "ZERO → EMPIRE"

    private fun c(hex: Long): Int = hex.toInt()

    private val gold = c(0xFFFFD36A)
    private val goldBright = c(0xFFFFE9A6)
    private val cyan = c(0xFF6EEBFF)
    private val userWhite = c(0xFFF7FAFF)
    private val secondary = c(0xFFA9BAD0)
    private val navy = c(0xFF071326)
    private val navyMid = c(0xFF102941)

    private enum class ArtFit { CONTAIN, COVER }

    fun prepareIntent(context: Context, data: ShareCardData, text: String): Intent? {
        return runCatching {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val expiry = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            dir.listFiles()?.filter { it.name.startsWith("zero_to_empire_") && it.lastModified() < expiry }?.forEach { it.delete() }
            val bitmap = render(context, data)
            var pendingFile: File? = null
            try {
                // A .png in the share cache is always a completed image. The
                // staging file is not sent to FileProvider or the chooser.
                val staged = File.createTempFile("zero_to_empire_", ".pending", dir)
                pendingFile = staged
                FileOutputStream(staged).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                }
                val file = File(dir, "${staged.nameWithoutExtension}.png")
                check(!file.exists() && staged.renameTo(file)) { "Could not finalize share card" }
                pendingFile = file
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, text)
                    clipData = ClipData.newUri(context.contentResolver, BRAND, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } catch (error: Exception) {
                pendingFile?.delete()
                throw error
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    /** Writes only to a new item owned by the game. A failed write is never published. */
    fun saveToGallery(context: Context, data: ShareCardData): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        return runCatching {
            val bitmap = render(context, data)
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "zero_to_empire_${System.currentTimeMillis()}.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Zero to Empire")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                var visible = false
                try {
                    checkNotNull(resolver.openOutputStream(uri, "w")).use { out ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                    }
                    val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    visible = resolver.update(uri, ready, null, null) == 1
                    visible
                } finally {
                    if (!visible) runCatching { resolver.delete(uri, null, null) }
                }
            } finally {
                bitmap.recycle()
            }
        }.getOrDefault(false)
    }

    /** Identical composition at half resolution, with no file or share intent. */
    fun renderPreview(context: Context, data: ShareCardData): Bitmap? =
        runCatching { render(context, data, preview = true) }.getOrNull()

    private fun render(context: Context, data: ShareCardData, preview: Boolean = false): Bitmap {
        val renderScale = if (preview) .5f else 1f
        val bitmap = Bitmap.createBitmap((W * renderScale).toInt(), (H * renderScale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { scale(renderScale, renderScale) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Deep navy backdrop with warm / cool atmosphere glows.
        paint.shader = LinearGradient(
            0f, 0f, 0f, H.toFloat(),
            intArrayOf(navy, navyMid, c(0xFF050B14)), null, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        paint.shader = RadialGradient(
            W * .82f, H * .10f, W * .68f,
            intArrayOf(c(0x66FFC46B), c(0x1AFF9F5A), c(0x00000000)), null, Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(W * .82f, H * .10f, W * .68f, paint)
        paint.shader = RadialGradient(
            W * .10f, H * .78f, W * .62f,
            intArrayOf(c(0x3D6EEBFF), c(0x106EEBFF), c(0x00000000)), null, Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(W * .10f, H * .78f, W * .62f, paint)
        paint.shader = null

        // Deterministic star dust.
        repeat(48) { i ->
            val x = W * (((i * 197 + 31) % 1000) / 1000f)
            val y = H * (.02f + ((i * 113 + 17) % 560) / 1000f)
            paint.color = if (i % 5 == 0) cyan else userWhite
            paint.alpha = 28 + (i % 4) * 18
            canvas.drawCircle(x, y, 1.4f + (i % 3) * .7f, paint)
        }
        paint.alpha = 255

        drawSkyline(canvas, paint)

        // Kicker + brand lockup.
        val base = Paint(Paint.ANTI_ALIAS_FLAG)
        base.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        base.textSize = 23f
        base.color = cyan
        canvas.drawText(data.kicker, 72f, 110f, base)

        base.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        base.textSize = 56f
        base.color = gold
        canvas.drawText(BRAND, 72f, 174f, base)

        base.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        base.textSize = 24f
        base.color = secondary
        base.textAlign = Paint.Align.RIGHT
        canvas.drawText(data.genreLabel, 1008f, 168f, base)
        base.textAlign = Paint.Align.LEFT

        paint.color = gold
        paint.alpha = 120
        canvas.drawRect(72f, 198f, 1008f, 200.5f, paint)
        paint.alpha = 255

        // Headline and supporting body, wrapped to the safe width.
        var y = 274f
        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = 60f
            color = userWhite
        }
        val headlineLines = wrap(data.headline, headlinePaint, 936f, 2)
        headlineLines.forEach { line ->
            canvas.drawText(line, 72f, y, headlinePaint)
            y += 69f
        }

        y += 7f
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 30f
            color = c(0xFFC7D5E6)
        }
        wrap(data.body, bodyPaint, 936f, 2).forEach { line ->
            canvas.drawText(line, 72f, y, bodyPaint)
            y += 37f
        }

        // Local illustrations, not simulated screenshots or future progress.
        val hasProgress = data.eraIndex > 0 || data.ownedDistricts > 0
        if (hasProgress) {
            val origin = RectF(72f, 486f, 414f, 853f)
            val current = RectF(438f, 486f, 1008f, 853f)
            drawCityPanel(context, canvas, origin, 0, data.originLabel, data.originEra, null, emptyList(), renderScale)
            drawCityPanel(
                context, canvas, current, data.eraIndex, data.currentLabel,
                data.featuredDistrict ?: data.eraValue, data.districtsLabel, data.skyline, renderScale,
            )
            drawTransition(canvas, paint, (origin.right + current.left) / 2f, origin.centerY())
        } else {
            drawCityPanel(context, canvas, RectF(72f, 486f, 1008f, 853f), 0, data.originLabel, data.originEra, data.districtsLabel, emptyList(), renderScale)
        }

        // Divider then three compact stat cards.
        val statsTop = 896f
        paint.color = c(0xFF35506B)
        paint.alpha = 180
        canvas.drawRect(72f, statsTop - 24f, 1008f, statsTop - 22.5f, paint)
        paint.alpha = 255

        val gap = 18f
        val cardW = (936f - gap * 2) / 3f
        val cardH = 145f
        val cards = listOf(
            Triple(data.eraLabel, data.eraValue, gold),
            Triple(data.dynastyLabel, data.dynastyValue, cyan),
            Triple(data.capitalLabel, data.capitalValue, goldBright),
        )
        cards.forEachIndexed { index, (label, value, accent) ->
            val left = 72f + index * (cardW + gap)
            val rect = RectF(left, statsTop, left + cardW, statsTop + cardH)
            paint.style = Paint.Style.FILL
            paint.color = c(0xE60B1B2E)
            canvas.drawRoundRect(rect, 22f, 22f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f
            paint.color = accent
            paint.alpha = 120
            canvas.drawRoundRect(rect, 22f, 22f, paint)
            paint.alpha = 255
            paint.style = Paint.Style.FILL

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                textSize = 20f
                color = secondary
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(ellipsize(label.uppercase(), labelPaint, cardW - 26f), left + cardW / 2f, statsTop + 48f, labelPaint)

            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                color = accent
                textAlign = Paint.Align.CENTER
                textSize = 36f
            }
            fitTextSize(value, valuePaint, 36f, 22f, cardW - 26f)
            canvas.drawText(ellipsize(value, valuePaint, cardW - 26f), left + cardW / 2f, statsTop + 104f, valuePaint)
        }

        // Signature, footer tagline and store cue over the skyline.
        val footerTop = 1115f
        val signaturePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 24f
            color = secondary
        }
        val signature = ellipsize(data.signature, signaturePaint, 936f)
        canvas.drawText(signature, 72f, footerTop, signaturePaint)

        val taglinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = 40f
            color = goldBright
        }
        canvas.drawText(ellipsize(data.tagline, taglinePaint, 936f), 72f, footerTop + 62f, taglinePaint)

        val playPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = 25f
            color = cyan
        }
        canvas.drawText(data.playLabel, 72f, footerTop + 108f, playPaint)

        // Gold corner sigil.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = gold
        paint.alpha = 165
        canvas.drawRoundRect(RectF(38f, 38f, W - 38f, H - 38f), 42f, 42f, paint)
        paint.style = Paint.Style.FILL
        paint.alpha = 255

        return bitmap
    }

    private fun drawCityPanel(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        eraIndex: Int,
        label: String,
        panelTitle: String,
        districts: String?,
        skyline: List<Int>,
        renderScale: Float,
    ) {
        val era = shareEraArt(eraIndex)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.save()
        val clip = Path().apply { addRoundRect(rect, 24f, 24f, Path.Direction.CW) }
        canvas.clipPath(clip)
        paint.color = navy
        canvas.drawRect(rect, paint)
        drawAsset(context, canvas, era.far, rect, paint, renderScale, ArtFit.COVER)
        val nearRect = RectF(rect.left, rect.top + 55f, rect.right, rect.bottom - 42f)
        drawAsset(context, canvas, era.near, nearRect, paint, renderScale, ArtFit.COVER)
        val middle = rect.centerX()
        // The background sets the era’s mood, but only owned buildings are
        // drawn as foreground landmarks. Era rank can precede construction.
        val groundY = rect.bottom - 79f
        paint.shader = RadialGradient(
            middle, groundY, rect.width() * .47f,
            intArrayOf(if (skyline.isEmpty()) c(0x36FFBB79) else c(0x756EEBFF), c(0x006EEBFF)),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawOval(RectF(rect.left + 18f, groundY - 43f, rect.right - 18f, groundY + 27f), paint)
        paint.shader = null
        if (skyline.isEmpty()) {
            paint.color = c(0x534C8296)
            val lot = Path().apply {
                moveTo(middle, groundY - 45f)
                lineTo(middle + 106f, groundY - 12f)
                lineTo(middle, groundY + 21f)
                lineTo(middle - 106f, groundY - 12f)
                close()
            }
            canvas.drawPath(lot, paint)
            paint.color = c(0xB7FFC987)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawPath(lot, paint)
            paint.style = Paint.Style.FILL
        } else {
            // Keep the stand and shop distinct when they are the only two
            // buildings. A three-building postcard uses both flanks.
            val w = rect.width()
            val featuredX = if (skyline.size == 2) rect.left + w * .63f else middle
            skyline.dropLast(1).forEachIndexed { index, raster ->
                val x = rect.left + w * (if (index == 0) .22f else .78f)
                val half = w * if (skyline.size == 2) .16f else .146f
                paint.alpha = 196
                drawAsset(context, canvas, raster, RectF(x - half, groundY - 196f, x + half, groundY + 15f), paint, renderScale)
                paint.alpha = 255
            }
            val half = minOf(w * .25f, 151f)
            // The halo and ground pool follow the chosen building, not the
            // geographic centre. The lead district retains full opacity.
            val haloRadius = (half * 1.08f).coerceAtLeast(1f)
            paint.shader = RadialGradient(
                featuredX, groundY - 111f, haloRadius,
                intArrayOf(c(0x62FFD078), c(0x29FFD078), c(0x00FFD078)),
                floatArrayOf(0f, .62f, 1f), Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(featuredX, groundY - 111f, haloRadius, paint)
            paint.shader = RadialGradient(
                featuredX, groundY + 5f, haloRadius,
                c(0xC0000917), c(0x00000917), Shader.TileMode.CLAMP,
            )
            canvas.drawOval(RectF(featuredX - half, groundY - 13f, featuredX + half, groundY + 23f), paint)
            paint.shader = null
            drawAsset(context, canvas, skyline.last(),
                RectF(featuredX - half, groundY - 238f, featuredX + half, groundY + 27f), paint, renderScale)
        }
        paint.alpha = 255
        paint.shader = LinearGradient(
            0f, rect.top, 0f, rect.bottom,
            intArrayOf(c(0xE5071326), c(0x00071326), c(0x00071326), c(0xFF071326)),
            floatArrayOf(0f, .29f, .48f, .94f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(rect, paint)
        paint.shader = null
        paint.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        paint.color = cyan
        paint.textSize = 21f
        canvas.drawText(ellipsize(label, paint, rect.width() - 44f), rect.left + 22f, rect.top + 36f, paint)
        paint.color = userWhite
        paint.textSize = 35f
        fitTextSize(panelTitle, paint, 35f, 23f, rect.width() - 44f)
        canvas.drawText(ellipsize(panelTitle, paint, rect.width() - 44f), rect.left + 22f, rect.bottom - (if (districts == null) 29f else 53f), paint)
        if (districts != null) {
            paint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            paint.color = goldBright
            paint.textSize = 23f
            canvas.drawText(ellipsize(districts, paint, rect.width() - 44f), rect.left + 22f, rect.bottom - 19f, paint)
        }
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = c(0xA1FFD36A)
        canvas.drawRoundRect(rect, 24f, 24f, paint)
    }

    private fun drawTransition(canvas: Canvas, paint: Paint, x: Float, y: Float) {
        paint.color = navy
        canvas.drawCircle(x, y, 22f, paint)
        paint.color = goldBright
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(x - 9f, y, x + 9f, y, paint)
        canvas.drawLine(x + 2f, y - 7f, x + 9f, y, paint)
        canvas.drawLine(x + 2f, y + 7f, x + 9f, y, paint)
        paint.strokeCap = Paint.Cap.BUTT
    }

    private fun drawAsset(
        context: Context,
        canvas: Canvas,
        resId: Int,
        rect: RectF,
        paint: Paint,
        renderScale: Float,
        fit: ArtFit = ArtFit.CONTAIN,
    ) {
        // Canvas coordinates are independent of device density. Decode only
        // enough pixels for this rectangle at the chosen preview/export size.
        val resources = context.resources
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeResource(resources, resId, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return
        val sx = rect.width() * renderScale / options.outWidth
        val sy = rect.height() * renderScale / options.outHeight
        val requiredScale = if (fit == ArtFit.COVER) maxOf(sx, sy) else minOf(sx, sy)
        var sample = 1
        val maxSample = minOf(options.outWidth, options.outHeight)
        while (sample <= maxSample / 2 && requiredScale * (sample * 2) <= 1f) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        val bitmap = BitmapFactory.decodeResource(resources, resId, options) ?: return
        try {
            val sx = rect.width() / bitmap.width
            val sy = rect.height() / bitmap.height
            val scale = if (fit == ArtFit.COVER) maxOf(sx, sy) else minOf(sx, sy)
            val halfWidth = bitmap.width * scale / 2f
            val halfHeight = bitmap.height * scale / 2f
            val dst = RectF(rect.centerX() - halfWidth, rect.centerY() - halfHeight,
                rect.centerX() + halfWidth, rect.centerY() + halfHeight)
            canvas.save()
            canvas.clipRect(rect)
            canvas.drawBitmap(bitmap, null, dst, paint)
            canvas.restore()
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawSkyline(canvas: Canvas, paint: Paint) {
        val baseY = H * .985f
        paint.style = Paint.Style.FILL
        // Distant glowing sun / orb behind the skyline.
        paint.shader = RadialGradient(
            W * .76f, H * .86f, W * .30f,
            intArrayOf(c(0x44FFB55C), c(0x18FF8C42), c(0x00000000)), null, Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(W * .76f, H * .86f, W * .30f, paint)
        paint.shader = null

        repeat(13) { i ->
            val bw = W * (.045f + (i % 3) * .018f)
            val bh = H * (.040f + (i % 4) * .016f)
            val x = W * (-.02f + i * .085f)
            val top = baseY - bh
            paint.color = if (i % 2 == 0) c(0xDD0B1828) else c(0xCC102035)
            canvas.drawRect(x, top, x + bw, baseY, paint)
            // Lit windows, sparse and deterministic.
            repeat(3) { row ->
                repeat(2) { col ->
                    if ((i + row + col) % 3 != 0) {
                        paint.color = if ((i + row) % 4 == 0) cyan else gold
                        paint.alpha = 95
                        val wx = x + bw * (.22f + col * .34f)
                        val wy = top + bh * (.22f + row * .24f)
                        canvas.drawRect(wx, wy, wx + bw * .14f, wy + bh * .055f, paint)
                    }
                }
            }
            paint.alpha = 255
        }
        paint.color = c(0xFF040A12)
        canvas.drawRect(0f, baseY, W.toFloat(), H.toFloat(), paint)
        // Road glow receding toward the horizon.
        paint.shader = RadialGradient(
            W * .5f, H * 1.01f, W * .55f,
            intArrayOf(c(0x22FFD68A), c(0x00000000)), null, Shader.TileMode.CLAMP,
        )
        canvas.drawOval(RectF(W * .16f, H * .88f, W * .84f, H * 1.06f), paint)
        paint.shader = null
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current = candidate
            } else {
                if (lines.size == maxLines - 1) {
                    lines += ellipsize(candidate, paint, maxWidth)
                    return lines
                }
                lines += ellipsize(current, paint, maxWidth)
                current = word
            }
        }
        if (lines.size < maxLines && current.isNotEmpty()) lines += ellipsize(current, paint, maxWidth)
        return lines
    }

    private fun fitTextSize(text: String, paint: Paint, start: Float, minimum: Float, maxWidth: Float) {
        var size = start
        paint.textSize = size
        while (size > minimum && paint.measureText(text) > maxWidth) {
            size = (size - 1.5f).coerceAtLeast(minimum)
            paint.textSize = size
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        return TextUtils.ellipsize(text, TextPaint(paint), maxWidth, TextUtils.TruncateAt.END).toString()
    }
}
