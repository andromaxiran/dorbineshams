package com.example

import com.example.core.GeoFormatter
import com.example.core.JalaliCalendar
import com.example.core.formatDuration
import com.example.core.toPersianDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JalaliCalendarTest {

    @Test
    fun gregorianToJalali_nowruzAndWinterDates_areExact() {
        assertEquals(Triple(1403, 1, 1), JalaliCalendar.gregorianToJalali(2024, 3, 20))
        assertEquals(Triple(1403, 12, 30), JalaliCalendar.gregorianToJalali(2025, 3, 20)) // Leap year 1403
        assertEquals(Triple(1404, 1, 1), JalaliCalendar.gregorianToJalali(2025, 3, 21))
        assertEquals(Triple(1405, 10, 3), JalaliCalendar.gregorianToJalali(2026, 12, 24))
    }

    @Test
    fun toPersianDigits_convertsAsciiDigitsOnly() {
        assertEquals("۱۴۰۵/۱۰/۰۳ · ۳۵.۶۸° N", "1405/10/03 · 35.68° N".toPersianDigits())
    }

    @Test
    fun formatDuration_handlesMinutesAndHours() {
        assertEquals("۰۱:۰۵", formatDuration(65_000L, persianDigits = true))
        assertEquals("01:02:03", formatDuration(3_723_000L, persianDigits = false))
    }

    @Test
    fun geoFormatter_cardinalNames_areAccurate() {
        assertEquals("شمال", GeoFormatter.cardinalNameFa(0f))
        assertEquals("شمال", GeoFormatter.cardinalNameFa(355f))
        assertEquals("شمال‌شرق", GeoFormatter.cardinalNameFa(45f))
        assertEquals("شرق", GeoFormatter.cardinalNameFa(90f))
        assertEquals("جنوب‌شرق", GeoFormatter.cardinalNameFa(135f))
        assertEquals("جنوب", GeoFormatter.cardinalNameFa(180f))
        assertEquals("جنوب‌غرب", GeoFormatter.cardinalNameFa(225f))
        assertEquals("غرب", GeoFormatter.cardinalNameFa(270f))
        assertEquals("شمال‌غرب", GeoFormatter.cardinalNameFa(315f))
    }

    @Test
    fun geoFormatter_smoothAngleDeg_wrapsAroundNorthCorrectly() {
        val smoothed = GeoFormatter.smoothAngleDeg(currentDeg = 358f, targetDeg = 2f, alpha = 0.5f)
        // Expected halfway across North is ~0° (either 359.5..360 or 0..0.5)
        assertTrue("Expected angle near 0°, got $smoothed", smoothed < 1f || smoothed > 359f)
    }

    @Test
    fun geoFormatter_ddAndDmsFormats_tehranCoords() {
        val dd = GeoFormatter.formatDD(35.6892, 51.3890, persianDigits = false)
        assertEquals("35.68920° N, 51.38900° E", dd)

        val dms = GeoFormatter.formatDMS(35.6892, 51.3890, persianDigits = false)
        assertTrue(dms.startsWith("35°41'"))
        assertTrue(dms.contains("51°23'"))
    }
}
