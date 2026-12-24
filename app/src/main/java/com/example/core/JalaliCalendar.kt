package com.example.core

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val dayOfWeek: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
) {
    val monthName: String
        get() = MONTH_NAMES.getOrElse(month - 1) { "" }

    val dayOfWeekName: String
        get() = WEEKDAY_NAMES.getOrElse(dayOfWeek) { "" }

    fun formatFullDate(persianDigits: Boolean): String {
        val raw = "$dayOfWeekName $day $monthName $year"
        return if (persianDigits) raw.toPersianDigits() else raw
    }

    fun formatShortDate(persianDigits: Boolean): String {
        val raw = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
        return if (persianDigits) raw.toPersianDigits() else raw
    }

    fun formatTime(persianDigits: Boolean, includeSeconds: Boolean = true): String {
        val raw = if (includeSeconds) {
            String.format(Locale.US, "%02d:%02d:%02d", hour, minute, second)
        } else {
            String.format(Locale.US, "%02d:%02d", hour, minute)
        }
        return if (persianDigits) raw.toPersianDigits() else raw
    }

    companion object {
        private val MONTH_NAMES = listOf(
            "فروردین",
            "اردیبهشت",
            "خرداد",
            "تیر",
            "مرداد",
            "شهریور",
            "مهر",
            "آبان",
            "آذر",
            "دی",
            "بهمن",
            "اسفند",
        )

        // Calendar.DAY_OF_WEEK mapped: 0 = Saturday .. 6 = Friday
        private val WEEKDAY_NAMES = listOf(
            "شنبه",
            "یک‌شنبه",
            "دوشنبه",
            "سه‌شنبه",
            "چهارشنبه",
            "پنج‌شنبه",
            "جمعه",
        )
    }
}

object JalaliCalendar {

    fun now(): JalaliDate = fromMillis(System.currentTimeMillis())

    fun fromMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)

        val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }

        return JalaliDate(
            year = jy,
            month = jm,
            day = jd,
            dayOfWeek = dow,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            second = cal.get(Calendar.SECOND),
        )
    }

    /**
     * Exact Gregorian to Jalali (Solar Hijri) conversion.
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }
}

private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

fun String.toPersianDigits(): String = buildString(length) {
    for (ch in this@toPersianDigits) {
        if (ch in '0'..'9') append(PERSIAN_DIGITS[ch - '0']) else append(ch)
    }
}

fun formatNumber(value: String, persianDigits: Boolean): String =
    if (persianDigits) value.toPersianDigits() else value

fun formatDuration(millis: Long, persianDigits: Boolean): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val raw = if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
    return formatNumber(raw, persianDigits)
}

object GeoFormatter {

    fun normalizeDegrees(deg: Float): Float {
        var norm = deg % 360f
        if (norm < 0f) norm += 360f
        return norm
    }

    /**
     * Circular low-pass smoothing preventing 359° <-> 0° jumps.
     */
    fun smoothAngleDeg(currentDeg: Float, targetDeg: Float, alpha: Float): Float {
        val cRad = Math.toRadians(currentDeg.toDouble())
        val tRad = Math.toRadians(targetDeg.toDouble())
        val x = (1.0 - alpha) * cos(cRad) + alpha * cos(tRad)
        val y = (1.0 - alpha) * sin(cRad) + alpha * sin(tRad)
        return normalizeDegrees(Math.toDegrees(atan2(y, x)).toFloat())
    }

    fun cardinalNameFa(azimuthDeg: Float): String {
        val norm = normalizeDegrees(azimuthDeg)
        val index = (((norm + 22.5f) / 45f).toInt()) % 8
        return when (index) {
            0 -> "شمال"
            1 -> "شمال‌شرق"
            2 -> "شرق"
            3 -> "جنوب‌شرق"
            4 -> "جنوب"
            5 -> "جنوب‌غرب"
            6 -> "غرب"
            else -> "شمال‌غرب"
        }
    }

    fun cardinalShortEn(azimuthDeg: Float): String {
        val norm = normalizeDegrees(azimuthDeg)
        val index = (((norm + 22.5f) / 45f).toInt()) % 8
        return when (index) {
            0 -> "N"
            1 -> "NE"
            2 -> "E"
            3 -> "SE"
            4 -> "S"
            5 -> "SW"
            6 -> "W"
            else -> "NW"
        }
    }

    fun formatDD(lat: Double, lon: Double, persianDigits: Boolean = false): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        val raw = String.format(Locale.US, "%.5f° %s, %.5f° %s", abs(lat), latDir, abs(lon), lonDir)
        return formatNumber(raw, persianDigits)
    }

    fun formatDMS(lat: Double, lon: Double, persianDigits: Boolean = false): String {
        val latStr = toDmsPart(abs(lat), if (lat >= 0) "N" else "S")
        val lonStr = toDmsPart(abs(lon), if (lon >= 0) "E" else "W")
        val raw = "$latStr  $lonStr"
        return formatNumber(raw, persianDigits)
    }

    private fun toDmsPart(absValue: Double, hemisphere: String): String {
        val degrees = floor(absValue).toInt()
        val minutesFull = (absValue - degrees) * 60.0
        val minutes = floor(minutesFull).toInt()
        val seconds = (minutesFull - minutes) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", degrees, minutes, seconds, hemisphere)
    }

    fun formatAltitude(altitudeMeters: Double?, persianDigits: Boolean): String? {
        altitudeMeters ?: return null
        val rounded = Math.round(altitudeMeters)
        return formatNumber("$rounded m", persianDigits)
    }

    fun formatPitch(pitchDeg: Float, persianDigits: Boolean): String {
        val rounded = Math.round(pitchDeg)
        val sign = when {
            rounded > 0 -> "+"
            rounded < 0 -> "−"
            else -> ""
        }
        return formatNumber("${sign}${abs(rounded)}°", persianDigits)
    }
}
