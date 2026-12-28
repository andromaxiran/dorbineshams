package com.example.core

import android.net.Uri
import androidx.annotation.StringRes
import androidx.camera.core.ImageCapture
import androidx.camera.video.Quality
import androidx.compose.ui.graphics.Color
import com.example.R

enum class CameraMode {
    PHOTO,
    VIDEO,
}

enum class FlashModeOption(val cameraXMode: Int, val labelFa: String) {
    OFF(ImageCapture.FLASH_MODE_OFF, "خاموش"),
    AUTO(ImageCapture.FLASH_MODE_AUTO, "خودکار"),
    ON(ImageCapture.FLASH_MODE_ON, "روشن");

    fun next(): FlashModeOption = when (this) {
        OFF -> AUTO
        AUTO -> ON
        ON -> OFF
    }
}

enum class WatermarkCorner(@StringRes val labelRes: Int) {
    BOTTOM_END(R.string.corner_bottom_end),
    BOTTOM_START(R.string.corner_bottom_start),
    TOP_END(R.string.corner_top_end),
    TOP_START(R.string.corner_top_start),
}

enum class CoordinateFormat(val labelFa: String, val code: String) {
    DD("اعشاری (DD)", "DD"),
    DMS("درجه-دقیقه-ثانیه (DMS)", "DMS"),
}

enum class NorthReference(@StringRes val labelRes: Int, @StringRes val shortRes: Int, val exifRef: String) {
    TRUE(R.string.north_true, R.string.north_true_short, "T"),
    MAGNETIC(R.string.north_magnetic, R.string.north_magnetic_short, "M"),
}

enum class VideoQualityOption(val label: String, val cameraQuality: Quality) {
    HD_720("HD 720p", Quality.HD),
    FHD_1080("Full HD 1080p", Quality.FHD),
}

/**
 * 8 curated real-time presets with 4x5 Android ColorMatrix arrays.
 * Each row is [R, G, B, A, offset(0..255)].
 */
enum class CameraFilter(
    val id: String,
    @StringRes val labelRes: Int,
    val previewSwatch: Color,
    val matrix: FloatArray,
) {
    NATURAL(
        id = "natural",
        labelRes = R.string.filter_natural,
        previewSwatch = Color(0xFF9CA3AF),
        matrix = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    WARM_SOLAR(
        id = "warm_solar",
        labelRes = R.string.filter_warm_solar,
        previewSwatch = Color(0xFFF5A623),
        matrix = floatArrayOf(
            1.14f, 0.04f, 0f, 0f, 12f,
            0.02f, 1.04f, 0f, 0f, 4f,
            0f, 0f, 0.84f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    COOL_CINEMA(
        id = "cool_cinema",
        labelRes = R.string.filter_cool_cinema,
        previewSwatch = Color(0xFF38BDF8),
        matrix = floatArrayOf(
            0.88f, 0f, 0.04f, 0f, -4f,
            0f, 1.02f, 0.05f, 0f, 2f,
            0.02f, 0.08f, 1.18f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    BLACK_AND_WHITE(
        id = "bw",
        labelRes = R.string.filter_bw,
        previewSwatch = Color(0xFFE5E7EB),
        matrix = floatArrayOf(
            0.33f, 0.59f, 0.14f, 0f, -8f,
            0.33f, 0.59f, 0.14f, 0f, -8f,
            0.33f, 0.59f, 0.14f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    VINTAGE(
        id = "vintage",
        labelRes = R.string.filter_vintage,
        previewSwatch = Color(0xFFC08457),
        matrix = floatArrayOf(
            0.94f, 0.24f, 0.08f, 0f, 14f,
            0.12f, 0.86f, 0.08f, 0f, 8f,
            0.06f, 0.16f, 0.68f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    VIVID(
        id = "vivid",
        labelRes = R.string.filter_vivid,
        previewSwatch = Color(0xFF10B981),
        matrix = floatArrayOf(
            1.28f, -0.10f, -0.06f, 0f, -6f,
            -0.08f, 1.26f, -0.06f, 0f, -6f,
            -0.08f, -0.10f, 1.28f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    SUNSET(
        id = "sunset",
        labelRes = R.string.filter_sunset,
        previewSwatch = Color(0xFFF97316),
        matrix = floatArrayOf(
            1.20f, 0.06f, 0f, 0f, 18f,
            0.05f, 0.96f, 0f, 0f, 2f,
            0f, 0f, 0.78f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    MOODY(
        id = "moody",
        labelRes = R.string.filter_moody,
        previewSwatch = Color(0xFF475569),
        matrix = floatArrayOf(
            1.12f, -0.04f, -0.04f, 0f, -18f,
            -0.02f, 1.08f, -0.02f, 0f, -14f,
            -0.02f, 0.04f, 1.12f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    );

    companion object {
        fun fromId(id: String?): CameraFilter =
            entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

data class CompassReading(
    val isAvailable: Boolean = true,
    val magneticAzimuthDeg: Float = 0f,
    val trueAzimuthDeg: Float = 0f,
    val declinationDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val accuracyLevel: Int = 3, // SensorManager.SENSOR_STATUS_ACCURACY_HIGH
    val hasReading: Boolean = false,
) {
    val needsCalibration: Boolean
        get() = isAvailable && hasReading && accuracyLevel <= 1

    fun activeAzimuth(northReference: NorthReference, hasDeclination: Boolean): Float =
        if (northReference == NorthReference.TRUE && hasDeclination) {
            GeoFormatter.normalizeDegrees(trueAzimuthDeg)
        } else {
            GeoFormatter.normalizeDegrees(magneticAzimuthDeg)
        }
}

data class LocationReading(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val timestampMillis: Long = 0L,
    val permissionGranted: Boolean = false,
    val isProviderEnabled: Boolean = true,
    val provider: String? = null,
) {
    val hasFix: Boolean
        get() = latitude != null && longitude != null
}

data class CameraPreferences(
    val showWatermark: Boolean = true,
    val watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_START,
    val showDirection: Boolean = true,
    val showCoordinates: Boolean = true,
    val showDate: Boolean = true,
    val showClock: Boolean = true,
    val showCreator: Boolean = true,
    val showAltitude: Boolean = true,
    val showAccuracy: Boolean = true,
    val showPitch: Boolean = true,
    val showCompassHud: Boolean = true,
    val northReference: NorthReference = NorthReference.TRUE,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DD,
    val persianDigits: Boolean = true,
    val showGrid: Boolean = false,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080,
    val selectedFilter: CameraFilter = CameraFilter.NATURAL,
    val customWatermarkText: String = "",
    val showCustomText: Boolean = true,
    val customLogoPath: String = "",
    val showCustomLogo: Boolean = true,
    val watermarkScale: Float = 0.85f,
    val proTextUnlocked: Boolean = false,
    val proLogoUnlocked: Boolean = false,
)

data class WatermarkSnapshot(
    val jalaliDate: JalaliDate,
    val location: LocationReading,
    val compass: CompassReading,
    val preferences: CameraPreferences,
)

enum class MediaType {
    PHOTO,
    VIDEO,
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val type: MediaType,
    val displayName: String,
    val dateAddedMillis: Long,
    val durationMillis: Long = 0L,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val imgDirectionDeg: Double? = null,
    val imgDirectionRef: String? = null,
)
