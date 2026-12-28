package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.CameraFilter
import com.example.core.CameraPreferences
import com.example.core.CoordinateFormat
import com.example.core.NorthReference
import com.example.core.VideoQualityOption
import com.example.core.WatermarkCorner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shamsDataStore: DataStore<Preferences> by preferencesDataStore(name = "shams_cam_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SHOW_WATERMARK = booleanPreferencesKey("show_watermark")
        val WATERMARK_CORNER = stringPreferencesKey("watermark_corner")
        val SHOW_DIRECTION = booleanPreferencesKey("show_direction")
        val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHOW_CREATOR = booleanPreferencesKey("show_creator")
        val SHOW_ALTITUDE = booleanPreferencesKey("show_altitude")
        val SHOW_ACCURACY = booleanPreferencesKey("show_accuracy")
        val SHOW_PITCH = booleanPreferencesKey("show_pitch")
        val SHOW_COMPASS_HUD = booleanPreferencesKey("show_compass_hud")
        val NORTH_REFERENCE = stringPreferencesKey("north_reference")
        val COORDINATE_FORMAT = stringPreferencesKey("coordinate_format")
        val PERSIAN_DIGITS = booleanPreferencesKey("persian_digits")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val SELECTED_FILTER = stringPreferencesKey("selected_filter")
        val CUSTOM_WATERMARK_TEXT = stringPreferencesKey("custom_watermark_text")
        val SHOW_CUSTOM_TEXT = booleanPreferencesKey("show_custom_text")
        val CUSTOM_LOGO_PATH = stringPreferencesKey("custom_logo_path")
        val SHOW_CUSTOM_LOGO = booleanPreferencesKey("show_custom_logo")
        val WATERMARK_SCALE = floatPreferencesKey("watermark_scale")
        val PRO_TEXT_UNLOCKED = booleanPreferencesKey("pro_text_unlocked")
        val PRO_LOGO_UNLOCKED = booleanPreferencesKey("pro_logo_unlocked")
    }

    val preferences: Flow<CameraPreferences> = context.shamsDataStore.data.map { prefs ->
        CameraPreferences(
            showWatermark = prefs[Keys.SHOW_WATERMARK] ?: true,
            watermarkCorner = runCatching {
                WatermarkCorner.valueOf(prefs[Keys.WATERMARK_CORNER] ?: "")
            }.getOrDefault(WatermarkCorner.BOTTOM_START),
            showDirection = prefs[Keys.SHOW_DIRECTION] ?: true,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            showDate = prefs[Keys.SHOW_DATE] ?: true,
            showClock = prefs[Keys.SHOW_CLOCK] ?: true,
            showCreator = prefs[Keys.SHOW_CREATOR] ?: true,
            showAltitude = prefs[Keys.SHOW_ALTITUDE] ?: true,
            showAccuracy = prefs[Keys.SHOW_ACCURACY] ?: true,
            showPitch = prefs[Keys.SHOW_PITCH] ?: true,
            showCompassHud = prefs[Keys.SHOW_COMPASS_HUD] ?: true,
            northReference = runCatching {
                NorthReference.valueOf(prefs[Keys.NORTH_REFERENCE] ?: "")
            }.getOrDefault(NorthReference.TRUE),
            coordinateFormat = runCatching {
                CoordinateFormat.valueOf(prefs[Keys.COORDINATE_FORMAT] ?: "")
            }.getOrDefault(CoordinateFormat.DD),
            persianDigits = prefs[Keys.PERSIAN_DIGITS] ?: true,
            showGrid = prefs[Keys.SHOW_GRID] ?: false,
            videoQuality = runCatching {
                VideoQualityOption.valueOf(prefs[Keys.VIDEO_QUALITY] ?: "")
            }.getOrDefault(VideoQualityOption.FHD_1080),
            selectedFilter = CameraFilter.fromId(prefs[Keys.SELECTED_FILTER]),
            customWatermarkText = prefs[Keys.CUSTOM_WATERMARK_TEXT] ?: "",
            showCustomText = prefs[Keys.SHOW_CUSTOM_TEXT] ?: true,
            customLogoPath = prefs[Keys.CUSTOM_LOGO_PATH] ?: "",
            showCustomLogo = prefs[Keys.SHOW_CUSTOM_LOGO] ?: true,
            watermarkScale = (prefs[Keys.WATERMARK_SCALE] ?: 0.85f).coerceIn(0.55f, 1.35f),
            proTextUnlocked = prefs[Keys.PRO_TEXT_UNLOCKED] ?: false,
            proLogoUnlocked = prefs[Keys.PRO_LOGO_UNLOCKED] ?: false,
        )
    }

    suspend fun setShowWatermark(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_WATERMARK] = value }
    }

    suspend fun setWatermarkCorner(corner: WatermarkCorner) {
        context.shamsDataStore.edit { it[Keys.WATERMARK_CORNER] = corner.name }
    }

    suspend fun setShowDirection(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_DIRECTION] = value }
    }

    suspend fun setShowCoordinates(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_COORDINATES] = value }
    }

    suspend fun setShowDate(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_DATE] = value }
    }

    suspend fun setShowClock(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_CLOCK] = value }
    }

    suspend fun setShowCreator(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_CREATOR] = value }
    }

    suspend fun setShowAltitude(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_ALTITUDE] = value }
    }

    suspend fun setShowAccuracy(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_ACCURACY] = value }
    }

    suspend fun setShowPitch(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_PITCH] = value }
    }

    suspend fun setShowCompassHud(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_COMPASS_HUD] = value }
    }

    suspend fun setNorthReference(ref: NorthReference) {
        context.shamsDataStore.edit { it[Keys.NORTH_REFERENCE] = ref.name }
    }

    suspend fun setCoordinateFormat(format: CoordinateFormat) {
        context.shamsDataStore.edit { it[Keys.COORDINATE_FORMAT] = format.name }
    }

    suspend fun setPersianDigits(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.PERSIAN_DIGITS] = value }
    }

    suspend fun setShowGrid(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_GRID] = value }
    }

    suspend fun setVideoQuality(quality: VideoQualityOption) {
        context.shamsDataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun setSelectedFilter(filter: CameraFilter) {
        context.shamsDataStore.edit { it[Keys.SELECTED_FILTER] = filter.id }
    }

    suspend fun setCustomWatermarkText(text: String) {
        context.shamsDataStore.edit { it[Keys.CUSTOM_WATERMARK_TEXT] = text.take(48) }
    }

    suspend fun setShowCustomText(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_CUSTOM_TEXT] = value }
    }

    suspend fun setCustomLogoPath(path: String) {
        context.shamsDataStore.edit { it[Keys.CUSTOM_LOGO_PATH] = path }
    }

    suspend fun setShowCustomLogo(value: Boolean) {
        context.shamsDataStore.edit { it[Keys.SHOW_CUSTOM_LOGO] = value }
    }

    suspend fun setWatermarkScale(scale: Float) {
        context.shamsDataStore.edit { it[Keys.WATERMARK_SCALE] = scale.coerceIn(0.55f, 1.35f) }
    }

    suspend fun setProEntitlements(unlockText: Boolean, unlockLogo: Boolean) {
        context.shamsDataStore.edit {
            if (unlockText) it[Keys.PRO_TEXT_UNLOCKED] = true
            if (unlockLogo) it[Keys.PRO_LOGO_UNLOCKED] = true
        }
    }
}
