package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.CameraFilter
import com.example.core.CoordinateFormat
import com.example.core.GeoFormatter
import com.example.core.NorthReference
import com.example.core.WatermarkCorner
import com.example.core.WatermarkSnapshot
import com.example.core.formatNumber
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object WatermarkRenderer {

    private var cachedPersianTypeface: Typeface? = null
    private var cachedMonoTypeface: Typeface? = null

    private fun persianTypeface(context: Context): Typeface {
        cachedPersianTypeface?.let { return it }
        val tf = runCatching { ResourcesCompat.getFont(context, R.font.vazirmatn) }.getOrNull()
            ?: Typeface.DEFAULT
        cachedPersianTypeface = tf
        return tf
    }

    private fun monoTypeface(context: Context): Typeface {
        cachedMonoTypeface?.let { return it }
        val tf = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
            ?: Typeface.MONOSPACE
        cachedMonoTypeface = tf
        return tf
    }

    /**
     * Renders the minimal frosted-glass Persian field watermark card as a premultiplied ARGB_8888 Bitmap.
     * Uses Android Canvas + Vazirmatn so HarfBuzz shapes Persian characters accurately.
     */
    fun renderCardBitmap(
        context: Context,
        snapshot: WatermarkSnapshot,
        scale: Float = 1f,
    ): Bitmap {
        val prefs = snapshot.preferences
        val persianDigits = prefs.persianDigits
        val hasDecl = snapshot.location.hasFix

        val dirLine = if (snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            val az = snapshot.compass.activeAzimuth(prefs.northReference, hasDecl)
            val azInt = az.roundToInt() % 360
            val cardinal = GeoFormatter.cardinalNameFa(az)
            val refLabel = if (prefs.northReference == NorthReference.TRUE && hasDecl) {
                "شمال حقیقی"
            } else {
                "شمال مغناطیسی"
            }
            formatNumber("${azInt}° $cardinal · $refLabel", persianDigits)
        } else if (!snapshot.compass.isAvailable) {
            "قطب‌نما در دسترس نیست"
        } else {
            "در حال خواندن جهت…"
        }

        val coordsLine = if (snapshot.location.hasFix && snapshot.location.latitude != null && snapshot.location.longitude != null) {
            val formatted = when (prefs.coordinateFormat) {
                CoordinateFormat.DD -> GeoFormatter.formatDD(
                    snapshot.location.latitude,
                    snapshot.location.longitude,
                    persianDigits,
                )
                CoordinateFormat.DMS -> GeoFormatter.formatDMS(
                    snapshot.location.latitude,
                    snapshot.location.longitude,
                    persianDigits,
                )
            }
            formatted
        } else if (!snapshot.location.permissionGranted) {
            "بدون دسترسی GPS"
        } else {
            "در انتظار سیگنال GPS…"
        }

        val altParts = mutableListOf<String>()
        if (prefs.showAltitude && snapshot.location.altitudeMeters != null) {
            val altStr = GeoFormatter.formatAltitude(snapshot.location.altitudeMeters, persianDigits)
            if (altStr != null) altParts += "ارتفاع $altStr"
        }
        if (snapshot.location.accuracyMeters != null && snapshot.location.hasFix) {
            altParts += formatNumber("±${snapshot.location.accuracyMeters.roundToInt()}m", persianDigits)
        }
        val altLine = altParts.joinToString(" · ").takeIf { it.isNotEmpty() }

        val dateTimeLine = buildString {
            append(snapshot.jalaliDate.formatFullDate(persianDigits))
            if (prefs.showClock) {
                append(" · ")
                append(snapshot.jalaliDate.formatTime(persianDigits, includeSeconds = true))
            }
        }

        val bottomMetaParts = mutableListOf<String>()
        if (prefs.showPitch && snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            bottomMetaParts += "شیب ${GeoFormatter.formatPitch(snapshot.compass.pitchDeg, persianDigits)}"
        }
        if (prefs.showCreator) {
            bottomMetaParts += "احمد شمسایی"
        }
        val bottomMetaLine = bottomMetaParts.joinToString("  |  ").takeIf { it.isNotEmpty() }

        // Base metrics at scale 1f (suitable for ~380-460px wide badge on 1080p frames)
        val padH = 22f * scale
        val padV = 16f * scale
        val accentWidth = 5f * scale
        val lineGap = 8f * scale
        val compassSize = 28f * scale
        val cornerRadius = 18f * scale

        val faTypeface = persianTypeface(context)
        val monoTf = monoTypeface(context)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 245, 247, 250)
            textSize = 22f * scale
            typeface = Typeface.create(faTypeface, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val coordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(240, 245, 166, 35)
            textSize = 16.5f * scale
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(232, 229, 231, 235)
            textSize = 17f * scale
            typeface = Typeface.create(faTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 160, 167, 180)
            textSize = 15f * scale
            typeface = Typeface.create(faTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        val dirWidth = titlePaint.measureText(dirLine) + compassSize + (12f * scale)
        val coordWidth = coordPaint.measureText(coordsLine)
        val altWidth = altLine?.let { bodyPaint.measureText(it) } ?: 0f
        val dateWidth = bodyPaint.measureText(dateTimeLine)
        val metaWidth = bottomMetaLine?.let { metaPaint.measureText(it) } ?: 0f

        val contentWidth = max(
            max(dirWidth, coordWidth),
            max(max(altWidth, dateWidth), metaWidth),
        )
        val width = (contentWidth + padH * 2f + accentWidth + 10f * scale).roundToInt().coerceAtLeast(160)

        var heightF = padV * 2f
        val titleH = textHeight(titlePaint)
        val coordH = textHeight(coordPaint)
        val bodyH = textHeight(bodyPaint)
        val metaH = textHeight(metaPaint)

        heightF += max(titleH, compassSize) + lineGap
        heightF += coordH + lineGap
        if (altLine != null) heightF += bodyH + lineGap
        heightF += bodyH
        if (bottomMetaLine != null) heightF += lineGap + metaH

        val height = heightF.roundToInt().coerceAtLeast(80)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Frosted dark obsidian glass card
        val bgRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(182, 11, 13, 18)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)

        // Subtle hairline border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * scale
        }
        val inset = 0.75f * scale
        canvas.drawRoundRect(
            RectF(inset, inset, width - inset, height - inset),
            cornerRadius,
            cornerRadius,
            borderPaint,
        )

        // Solar amber vertical accent bar on the right (RTL start edge)
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 245, 166, 35)
            style = Paint.Style.FILL
        }
        val accentRight = width - 10f * scale
        val accentRect = RectF(
            accentRight - accentWidth,
            padV,
            accentRight,
            height - padV,
        )
        canvas.drawRoundRect(accentRect, accentWidth / 2f, accentWidth / 2f, accentPaint)

        val textRight = accentRect.left - 14f * scale
        var cursorY = padV

        // Row 1: Compass badge + azimuth text
        val row1Height = max(titleH, compassSize)
        val compassCx = textRight - compassSize / 2f
        val compassCy = cursorY + row1Height / 2f
        val activeAz = if (snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            snapshot.compass.activeAzimuth(prefs.northReference, hasDecl)
        } else {
            0f
        }
        drawMiniCompass(canvas, compassCx, compassCy, compassSize / 2f, activeAz, scale)

        val titleBaseline = cursorY + row1Height / 2f - (titlePaint.fontMetrics.ascent + titlePaint.fontMetrics.descent) / 2f
        canvas.drawText(dirLine, textRight - compassSize - 10f * scale, titleBaseline, titlePaint)
        cursorY += row1Height + lineGap

        // Row 2: GPS coordinates
        canvas.drawText(coordsLine, textRight, cursorY - coordPaint.fontMetrics.ascent, coordPaint)
        cursorY += coordH + lineGap

        // Optional Altitude + Accuracy row
        if (altLine != null) {
            canvas.drawText(altLine, textRight, cursorY - bodyPaint.fontMetrics.ascent, bodyPaint)
            cursorY += bodyH + lineGap
        }

        // Jalali Date & Time row
        canvas.drawText(dateTimeLine, textRight, cursorY - bodyPaint.fontMetrics.ascent, bodyPaint)
        cursorY += bodyH

        // Optional Pitch + Creator credit row
        if (bottomMetaLine != null) {
            cursorY += lineGap
            // Subtle divider line
            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(46, 255, 255, 255)
                strokeWidth = 1f * scale
            }
            canvas.drawLine(padH, cursorY - lineGap * 0.45f, textRight, cursorY - lineGap * 0.45f, divPaint)
            canvas.drawText(bottomMetaLine, textRight, cursorY - metaPaint.fontMetrics.ascent, metaPaint)
        }

        return bitmap
    }

    private fun drawMiniCompass(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        azimuthDeg: Float,
        scale: Float,
    ) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 245, 166, 35)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * scale
        }
        canvas.drawCircle(cx, cy, radius, ringPaint)

        val rad = Math.toRadians((-azimuthDeg - 90.0))
        val tipLen = radius * 0.72f
        val tailLen = radius * 0.56f
        val sideLen = radius * 0.28f

        val tipX = cx + (cos(rad) * tipLen).toFloat()
        val tipY = cy + (sin(rad) * tipLen).toFloat()
        val tailX = cx - (cos(rad) * tailLen).toFloat()
        val tailY = cy - (sin(rad) * tailLen).toFloat()
        val perpX = (-sin(rad) * sideLen).toFloat()
        val perpY = (cos(rad) * sideLen).toFloat()

        val northPath = Path().apply {
            moveTo(tipX, tipY)
            lineTo(cx + perpX, cy + perpY)
            lineTo(cx - perpX, cy - perpY)
            close()
        }
        val southPath = Path().apply {
            moveTo(tailX, tailY)
            lineTo(cx + perpX, cy + perpY)
            lineTo(cx - perpX, cy - perpY)
            close()
        }

        canvas.drawPath(
            northPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(255, 239, 68, 68)
                style = Paint.Style.FILL
            },
        )
        canvas.drawPath(
            southPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 229, 231, 235)
                style = Paint.Style.FILL
            },
        )
        canvas.drawCircle(
            cx,
            cy,
            2.1f * scale,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(255, 245, 166, 35)
            },
        )
    }

    private fun textHeight(paint: TextPaint): Float =
        paint.fontMetrics.descent - paint.fontMetrics.ascent

    /**
     * Applies the selected preset filter and bakes the watermark card into a full-resolution photo.
     */
    fun applyFilterAndWatermarkToPhoto(
        context: Context,
        source: Bitmap,
        filter: CameraFilter,
        snapshot: WatermarkSnapshot,
    ): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (filter != CameraFilter.NATURAL) {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(filter.matrix))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        if (snapshot.preferences.showWatermark) {
            val minDim = min(source.width, source.height).toFloat()
            val scale = (minDim / 1080f).coerceIn(0.65f, 3.2f)
            val card = renderCardBitmap(context, snapshot, scale = scale)
            val margin = 36f * scale

            // In RTL, "END" is physical LEFT and "START" is physical RIGHT.
            val (x, y) = when (snapshot.preferences.watermarkCorner) {
                WatermarkCorner.BOTTOM_END -> margin to (source.height - card.height - margin)
                WatermarkCorner.BOTTOM_START -> (source.width - card.width - margin) to (source.height - card.height - margin)
                WatermarkCorner.TOP_END -> margin to margin
                WatermarkCorner.TOP_START -> (source.width - card.width - margin) to margin
            }
            canvas.drawBitmap(card, x.coerceAtLeast(8f), y.coerceAtLeast(8f), null)
            card.recycle()
        }

        return output
    }
}
