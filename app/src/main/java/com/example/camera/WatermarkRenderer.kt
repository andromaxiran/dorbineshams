package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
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
import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object WatermarkRenderer {

    private var cachedPersianTypeface: Typeface? = null
    private var cachedMonoTypeface: Typeface? = null
    private var cachedLogoPath: String = ""
    private var cachedLogoModified: Long = 0L
    private var cachedLogoBitmap: Bitmap? = null
    private var cachedLogoShader: BitmapShader? = null

    // Reusable drawing objects to minimize GC pressure during video recording
    private val customPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val coordPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(214, 10, 12, 17)
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(128, 255, 255, 255)
        style = Paint.Style.STROKE
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 245, 166, 35)
        style = Paint.Style.FILL
    }
    private val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(66, 255, 255, 255)
    }
    private val logoBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 22, 26, 34)
    }
    private val logoImgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val logoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 245, 166, 35)
        style = Paint.Style.STROKE
    }
    private val compassRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 245, 166, 35)
        style = Paint.Style.STROKE
    }
    private val compassNorthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 239, 68, 68)
        style = Paint.Style.FILL
    }
    private val compassSouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(245, 236, 239, 244)
        style = Paint.Style.FILL
    }
    private val compassCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(255, 245, 166, 35)
    }
    private val cardRect = RectF()
    private val accentRect = RectF()
    private val logoRect = RectF()
    private val logoMatrix = Matrix()
    private val northPath = Path()
    private val southPath = Path()

    /**
     * Lightweight fingerprint of the visible watermark text and style.
     * Used to skip redundant Bitmap rendering and OpenGL texture uploads during video recording.
     */
    fun computeRenderKey(snapshot: WatermarkSnapshot): String {
        val prefs = snapshot.preferences
        if (!prefs.showWatermark) return "OFF"
        val hasDecl = snapshot.location.hasFix
        val az = if (prefs.showDirection && snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            snapshot.compass.activeAzimuth(prefs.northReference, hasDecl).roundToInt() % 360
        } else {
            -1
        }
        val pitch = if (prefs.showPitch && snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            snapshot.compass.pitchDeg.roundToInt()
        } else {
            -999
        }
        val customText = if (prefs.showCustomText && prefs.proTextUnlocked) prefs.customWatermarkText.trim() else ""
        val logoKey = if (prefs.showCustomLogo && prefs.proLogoUnlocked) prefs.customLogoPath else ""
        val dateStr = if (prefs.showDate) snapshot.jalaliDate.formatFullDate(prefs.persianDigits) else ""
        val timeStr = if (prefs.showClock) snapshot.jalaliDate.formatTime(prefs.persianDigits, includeSeconds = true) else ""
        val latStr = if (prefs.showCoordinates) snapshot.location.latitude?.let { "%.5f".format(it) } ?: "N" else ""
        val lonStr = if (prefs.showCoordinates) snapshot.location.longitude?.let { "%.5f".format(it) } ?: "N" else ""
        val altStr = if (prefs.showAltitude) snapshot.location.altitudeMeters?.roundToInt()?.toString() ?: "" else ""
        val accStr = if (prefs.showAccuracy && snapshot.location.hasFix) snapshot.location.accuracyMeters?.roundToInt()?.toString() ?: "" else ""
        return buildString(96) {
            append(prefs.persianDigits).append('|')
            append(prefs.northReference.ordinal).append('|')
            append(prefs.coordinateFormat.ordinal).append('|')
            append(prefs.showDirection).append(az).append('|')
            append(prefs.showCoordinates).append(latStr).append(',').append(lonStr).append('|')
            append(snapshot.location.permissionGranted).append(snapshot.location.isProviderEnabled).append('|')
            append(snapshot.compass.isAvailable).append(snapshot.compass.hasReading).append('|')
            append(altStr).append('|').append(accStr).append('|')
            append(dateStr).append('|').append(timeStr).append('|')
            append(pitch).append('|').append(prefs.showCreator).append('|')
            append(customText).append('|').append(logoKey)
        }
    }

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

    private fun loadCustomLogo(path: String): Bitmap? {
        if (path.isBlank()) {
            cachedLogoPath = ""
            cachedLogoModified = 0L
            cachedLogoBitmap = null
            cachedLogoShader = null
            return null
        }
        val file = File(path)
        if (!file.exists()) {
            cachedLogoPath = ""
            cachedLogoModified = 0L
            cachedLogoBitmap = null
            cachedLogoShader = null
            return null
        }
        val modified = file.lastModified()
        val existing = cachedLogoBitmap
        if (cachedLogoPath == path && cachedLogoModified == modified && existing != null && !existing.isRecycled) {
            return existing
        }
        val decoded = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return null
        cachedLogoPath = path
        cachedLogoModified = modified
        cachedLogoBitmap = decoded
        cachedLogoShader = BitmapShader(decoded, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        return decoded
    }

    /**
     * Renders the minimal frosted-glass Persian field watermark card as a premultiplied ARGB_8888 Bitmap.
     * Includes generous inner padding, crisp border, optional custom word/project title, and optional custom logo.
     */
    @Synchronized
    fun renderCardBitmap(
        context: Context,
        snapshot: WatermarkSnapshot,
        scale: Float = 1f,
    ): Bitmap? {
        val prefs = snapshot.preferences
        val persianDigits = prefs.persianDigits
        val hasDecl = snapshot.location.hasFix

        val customText = if (prefs.showCustomText && prefs.proTextUnlocked) prefs.customWatermarkText.trim() else ""
        val logoBitmap = if (prefs.showCustomLogo && prefs.proLogoUnlocked) loadCustomLogo(prefs.customLogoPath) else null

        val dirLine = if (prefs.showDirection) {
            if (snapshot.compass.isAvailable && snapshot.compass.hasReading) {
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
        } else {
            null
        }

        val coordsLine = if (prefs.showCoordinates) {
            if (snapshot.location.hasFix && snapshot.location.latitude != null && snapshot.location.longitude != null) {
                when (prefs.coordinateFormat) {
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
            } else if (!snapshot.location.permissionGranted) {
                "بدون دسترسی GPS"
            } else if (!snapshot.location.isProviderEnabled) {
                "موقعیت گوشی خاموش است"
            } else {
                "در انتظار سیگنال GPS…"
            }
        } else {
            null
        }

        val altParts = mutableListOf<String>()
        if (prefs.showAltitude && snapshot.location.altitudeMeters != null) {
            GeoFormatter.formatAltitude(snapshot.location.altitudeMeters, persianDigits)?.let {
                altParts += "ارتفاع $it"
            }
        }
        if (prefs.showAccuracy && snapshot.location.accuracyMeters != null && snapshot.location.hasFix) {
            altParts += formatNumber("±${snapshot.location.accuracyMeters.roundToInt()}m", persianDigits)
        }
        val altLine = altParts.joinToString(" · ").takeIf { it.isNotEmpty() }

        val dateTimeParts = mutableListOf<String>()
        if (prefs.showDate) {
            dateTimeParts += snapshot.jalaliDate.formatFullDate(persianDigits)
        }
        if (prefs.showClock) {
            dateTimeParts += snapshot.jalaliDate.formatTime(persianDigits, includeSeconds = true)
        }
        val dateTimeLine = dateTimeParts.joinToString(" · ").takeIf { it.isNotEmpty() }

        val bottomMetaParts = mutableListOf<String>()
        if (prefs.showPitch && snapshot.compass.isAvailable && snapshot.compass.hasReading) {
            bottomMetaParts += "شیب ${GeoFormatter.formatPitch(snapshot.compass.pitchDeg, persianDigits)}"
        }
        if (prefs.showCreator) {
            bottomMetaParts += "دوربین شمس"
        }
        val bottomMetaLine = bottomMetaParts.joinToString("  |  ").takeIf { it.isNotEmpty() }

        val hasTextContent = customText.isNotEmpty() ||
            dirLine != null ||
            coordsLine != null ||
            altLine != null ||
            dateTimeLine != null ||
            bottomMetaLine != null
        if (!hasTextContent && logoBitmap == null) {
            return null
        }

        // Generous readable spacing & crisp border metrics (balanced direction/azimuth row)
        val padH = 26f * scale
        val padV = 20f * scale
        val accentWidth = 5.5f * scale
        val lineGap = 10f * scale
        val compassSize = 23f * scale
        val logoSize = 44f * scale
        val logoGap = if (hasTextContent) 14f * scale else 0f
        val cornerRadius = 20f * scale
        val outerInset = 3f * scale

        val faTypeface = persianTypeface(context)
        val monoTf = monoTypeface(context)

        customPaint.apply {
            color = Color.argb(255, 245, 166, 35)
            textSize = 21f * scale
            typeface = Typeface.create(faTypeface, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        titlePaint.apply {
            color = Color.argb(255, 245, 247, 250)
            textSize = 19.5f * scale
            typeface = Typeface.create(faTypeface, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        coordPaint.apply {
            color = Color.argb(250, 245, 180, 65)
            textSize = 17.5f * scale
            typeface = Typeface.create(monoTf, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        bodyPaint.apply {
            color = Color.argb(242, 236, 239, 244)
            textSize = 17.5f * scale
            typeface = Typeface.create(faTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }
        metaPaint.apply {
            color = Color.argb(218, 180, 188, 200)
            textSize = 15.5f * scale
            typeface = Typeface.create(faTypeface, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        val customWidth = if (customText.isNotEmpty()) customPaint.measureText(customText) else 0f
        val dirWidth = dirLine?.let { titlePaint.measureText(it) + compassSize + (10f * scale) } ?: 0f
        val coordWidth = coordsLine?.let { coordPaint.measureText(it) } ?: 0f
        val altWidth = altLine?.let { bodyPaint.measureText(it) } ?: 0f
        val dateWidth = dateTimeLine?.let { bodyPaint.measureText(it) } ?: 0f
        val metaWidth = bottomMetaLine?.let { metaPaint.measureText(it) } ?: 0f

        val textBlockWidth = max(
            max(customWidth, max(dirWidth, coordWidth)),
            max(max(altWidth, dateWidth), metaWidth),
        )
        val logoReserve = if (logoBitmap != null) logoSize + logoGap else 0f
        val accentReserve = if (hasTextContent) accentWidth + 14f * scale else 0f
        val width = (textBlockWidth + logoReserve + padH * 2f + accentReserve + outerInset * 2f)
            .roundToInt()
            .coerceAtLeast(if (hasTextContent) 160 else 96)

        val customH = if (customText.isNotEmpty()) textHeight(customPaint) else 0f
        val titleH = max(textHeight(titlePaint), compassSize)
        val coordH = textHeight(coordPaint)
        val bodyH = textHeight(bodyPaint)
        val metaH = textHeight(metaPaint)

        val rowHeights = mutableListOf<Float>()
        if (customText.isNotEmpty()) rowHeights += customH
        if (dirLine != null) rowHeights += titleH
        if (coordsLine != null) rowHeights += coordH
        if (altLine != null) rowHeights += bodyH
        if (dateTimeLine != null) rowHeights += bodyH
        if (bottomMetaLine != null) rowHeights += metaH

        val contentHeight = if (rowHeights.isEmpty()) {
            0f
        } else {
            rowHeights.sum() + lineGap * (rowHeights.size - 1)
        }

        val height = (max(contentHeight, if (logoBitmap != null) logoSize else 0f) + padV * 2f + outerInset * 2f)
            .roundToInt()
            .coerceAtLeast(80)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        cardRect.set(
            outerInset,
            outerInset,
            width - outerInset,
            height - outerInset,
        )

        // High-contrast frosted dark obsidian glass card for clear legibility outdoors
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)

        // Crisp readable light border separating the card cleanly from any background
        borderPaint.strokeWidth = 2.2f * scale
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)

        // Solar amber vertical accent bar on the right (RTL start edge) when text is present
        val accentRight = cardRect.right - padH * 0.55f
        val textRight = if (hasTextContent) {
            accentRect.set(
                accentRight - accentWidth,
                cardRect.top + padV,
                accentRight,
                cardRect.bottom - padV,
            )
            canvas.drawRoundRect(accentRect, accentWidth / 2f, accentWidth / 2f, accentPaint)
            accentRect.left - 16f * scale
        } else {
            cardRect.right - padH
        }

        // Vertically center the text stack inside the card when logo is taller than the text
        var cursorY = cardRect.top + (cardRect.height() - contentHeight) / 2f
        var drewAnyTextRow = false

        // Optional custom word / project label row
        if (customText.isNotEmpty()) {
            canvas.drawText(customText, textRight, cursorY - customPaint.fontMetrics.ascent, customPaint)
            cursorY += customH + lineGap
            drewAnyTextRow = true
        }

        // Optional Direction / Compass badge + azimuth text
        if (dirLine != null) {
            val compassCx = textRight - compassSize / 2f
            val compassCy = cursorY + titleH / 2f
            val activeAz = if (snapshot.compass.isAvailable && snapshot.compass.hasReading) {
                snapshot.compass.activeAzimuth(prefs.northReference, hasDecl)
            } else {
                0f
            }
            drawMiniCompass(canvas, compassCx, compassCy, compassSize / 2f, activeAz, scale)

            val titleBaseline = cursorY + titleH / 2f - (titlePaint.fontMetrics.ascent + titlePaint.fontMetrics.descent) / 2f
            canvas.drawText(dirLine, textRight - compassSize - 9f * scale, titleBaseline, titlePaint)
            cursorY += titleH + lineGap
            drewAnyTextRow = true
        }

        // Optional GPS coordinates row
        if (coordsLine != null) {
            canvas.drawText(coordsLine, textRight, cursorY - coordPaint.fontMetrics.ascent, coordPaint)
            cursorY += coordH + lineGap
            drewAnyTextRow = true
        }

        // Optional Altitude + Accuracy row
        if (altLine != null) {
            canvas.drawText(altLine, textRight, cursorY - bodyPaint.fontMetrics.ascent, bodyPaint)
            cursorY += bodyH + lineGap
            drewAnyTextRow = true
        }

        // Optional Jalali Date / Time row
        if (dateTimeLine != null) {
            canvas.drawText(dateTimeLine, textRight, cursorY - bodyPaint.fontMetrics.ascent, bodyPaint)
            cursorY += bodyH + lineGap
            drewAnyTextRow = true
        }

        // Optional Pitch + App title row
        if (bottomMetaLine != null) {
            if (drewAnyTextRow) {
                divPaint.strokeWidth = 1.2f * scale
                val divLeft = cardRect.left + padH + logoReserve
                canvas.drawLine(divLeft, cursorY - lineGap * 0.45f, textRight, cursorY - lineGap * 0.45f, divPaint)
            }
            canvas.drawText(bottomMetaLine, textRight, cursorY - metaPaint.fontMetrics.ascent, metaPaint)
        }

        // Optional custom logo badge cleanly inset on the left (or centered if logo-only)
        if (logoBitmap != null && !logoBitmap.isRecycled) {
            val logoLeft = if (hasTextContent) {
                cardRect.left + padH * 0.85f
            } else {
                cardRect.left + (cardRect.width() - logoSize) / 2f
            }
            val logoTop = cardRect.top + (cardRect.height() - logoSize) / 2f
            logoRect.set(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
            drawRoundedLogo(canvas, logoBitmap, logoRect, 12f * scale, scale)
        }

        return bitmap
    }

    private fun drawRoundedLogo(
        canvas: Canvas,
        logo: Bitmap,
        dest: RectF,
        radius: Float,
        scale: Float,
    ) {
        canvas.drawRoundRect(dest, radius, radius, logoBgPaint)

        val shader = cachedLogoShader ?: BitmapShader(logo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
            cachedLogoShader = it
        }
        val scaleX = dest.width() / logo.width.toFloat()
        val scaleY = dest.height() / logo.height.toFloat()
        val fitScale = min(scaleX, scaleY)
        val dx = dest.left + (dest.width() - logo.width * fitScale) / 2f
        val dy = dest.top + (dest.height() - logo.height * fitScale) / 2f
        logoMatrix.reset()
        logoMatrix.setScale(fitScale, fitScale)
        logoMatrix.postTranslate(dx, dy)
        shader.setLocalMatrix(logoMatrix)

        logoImgPaint.shader = shader
        canvas.drawRoundRect(dest, radius, radius, logoImgPaint)

        logoBorderPaint.strokeWidth = 1.6f * scale
        canvas.drawRoundRect(dest, radius, radius, logoBorderPaint)
    }

    private fun drawMiniCompass(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        azimuthDeg: Float,
        scale: Float,
    ) {
        compassRingPaint.strokeWidth = 1.8f * scale
        canvas.drawCircle(cx, cy, radius, compassRingPaint)

        val rad = Math.toRadians((-azimuthDeg - 90.0))
        val tipLen = radius * 0.74f
        val tailLen = radius * 0.58f
        val sideLen = radius * 0.30f

        val tipX = cx + (cos(rad) * tipLen).toFloat()
        val tipY = cy + (sin(rad) * tipLen).toFloat()
        val tailX = cx - (cos(rad) * tailLen).toFloat()
        val tailY = cy - (sin(rad) * tailLen).toFloat()
        val perpX = (-sin(rad) * sideLen).toFloat()
        val perpY = (cos(rad) * sideLen).toFloat()

        northPath.reset()
        northPath.moveTo(tipX, tipY)
        northPath.lineTo(cx + perpX, cy + perpY)
        northPath.lineTo(cx - perpX, cy - perpY)
        northPath.close()

        southPath.reset()
        southPath.moveTo(tailX, tailY)
        southPath.lineTo(cx + perpX, cy + perpY)
        southPath.lineTo(cx - perpX, cy - perpY)
        southPath.close()

        canvas.drawPath(northPath, compassNorthPaint)
        canvas.drawPath(southPath, compassSouthPaint)
        canvas.drawCircle(cx, cy, 2.2f * scale, compassCenterPaint)
    }

    private fun textHeight(paint: TextPaint): Float =
        paint.fontMetrics.descent - paint.fontMetrics.ascent

    /**
     * Applies the selected preset filter and bakes the watermark card into a full-resolution photo
     * with generous edge margin respecting RTL corner names (START=right, END=left).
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
            val userScale = snapshot.preferences.watermarkScale.coerceIn(0.55f, 1.35f)
            val margin = (minDim * 0.07f).coerceAtLeast(32f)
            val baseScale = (minDim / 1080f).coerceIn(0.55f, 3.0f)
            val rawCard = renderCardBitmap(context, snapshot, scale = baseScale * userScale) ?: return output

            val maxCardW = (source.width - margin * 2f).coerceAtLeast(120f)
            val maxCardH = ((source.height - margin * 2f) * 0.44f).coerceAtLeast(80f)
            val fitFactor = min(
                1f,
                min(maxCardW / rawCard.width.toFloat(), maxCardH / rawCard.height.toFloat()),
            )
            val card = if (fitFactor < 0.99f) {
                Bitmap.createScaledBitmap(
                    rawCard,
                    (rawCard.width * fitFactor).roundToInt().coerceAtLeast(1),
                    (rawCard.height * fitFactor).roundToInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== rawCard) rawCard.recycle() }
            } else {
                rawCard
            }

            // Physical corner mapping: RTL START = RIGHT, RTL END = LEFT
            val (rawX, rawY) = when (snapshot.preferences.watermarkCorner) {
                WatermarkCorner.BOTTOM_START -> (source.width - card.width - margin) to (source.height - card.height - margin)
                WatermarkCorner.BOTTOM_END -> margin to (source.height - card.height - margin)
                WatermarkCorner.TOP_START -> (source.width - card.width - margin) to margin
                WatermarkCorner.TOP_END -> margin to margin
            }
            val maxX = (source.width - card.width - margin).coerceAtLeast(margin)
            val maxY = (source.height - card.height - margin).coerceAtLeast(margin)
            canvas.drawBitmap(
                card,
                rawX.coerceIn(margin, maxX),
                rawY.coerceIn(margin, maxY),
                null,
            )
            card.recycle()
        }

        return output
    }
}
