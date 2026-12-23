package com.zerotoempire.game

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Localized content drawn into the outbound social share card. */
internal data class ShareCardData(
    val kicker: String,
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

    private fun c(hex: Long): Int = (0xFF000000L or hex).toInt()

    private val gold = c(0xFFFFD36A)
    private val goldBright = c(0xFFFFE9A6)
    private val cyan = c(0xFF6EEBFF)
    private val userWhite = c(0xFFF7FAFF)
    private val secondary = c(0xFFA9BAD0)
    private val navy = c(0xFF071326)
    private val navyMid = c(0xFF102941)

    fun share(context: Context, data: ShareCardData, text: String, chooserTitle: String): Boolean {
        return runCatching {
            val bitmap = render(data)
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "zero_to_empire_share.png")
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, text)
                clipData = ClipData.newUri(context.contentResolver, BRAND, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
            true
        }.getOrDefault(false)
    }

    private fun render(data: ShareCardData): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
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
        canvas.drawText("IDLE CITY BUILDER", 1008f, 168f, base)
        base.textAlign = Paint.Align.LEFT

        paint.color = gold
        paint.alpha = 120
        canvas.drawRect(72f, 198f, 1008f, 200.5f, paint)
        paint.alpha = 255

        // Headline and supporting body, wrapped to the safe width.
        var y = 292f
        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            textSize = 70f
            color = userWhite
        }
        val headlineLines = wrap(data.headline, headlinePaint, 936f, 3)
        headlineLines.forEach { line ->
            canvas.drawText(line, 72f, y, headlinePaint)
            y += 84f
        }

        y += 14f
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 33f
            color = c(0xFFC7D5E6)
        }
        wrap(data.body, bodyPaint, 900f, 3).forEach { line ->
            canvas.drawText(line, 72f, y, bodyPaint)
            y += 45f
        }

        // Divider then three compact stat cards.
        val statsTop = 764f
        paint.color = c(0xFF35506B)
        paint.alpha = 180
        canvas.drawRect(72f, statsTop - 24f, 1008f, statsTop - 22.5f, paint)
        paint.alpha = 255

        val gap = 18f
        val cardW = (936f - gap * 2) / 3f
        val cardH = 178f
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
            canvas.drawText(label.uppercase(), left + cardW / 2f, statsTop + 48f, labelPaint)

            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                color = accent
                textAlign = Paint.Align.CENTER
                textSize = 36f
            }
            fitTextSize(value, valuePaint, 36f, 22f, cardW - 26f)
            canvas.drawText(value, left + cardW / 2f, statsTop + 118f, valuePaint)
        }

        // Signature, footer tagline and store cue over the skyline.
        val footerTop = 1022f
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
                lines += current
                current = word
                if (lines.size == maxLines) break
            }
        }
        if (lines.size < maxLines && current.isNotEmpty()) lines += current
        return lines
    }

    private fun fitTextSize(text: String, paint: Paint, start: Float, minimum: Float, maxWidth: Float) {
        var size = start
        paint.textSize = size
        while (size > minimum && paint.measureText(text) > maxWidth) {
            size -= 1.5f
            paint.textSize = size
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }
}
