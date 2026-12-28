package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.BazaarBillingManager
import com.example.billing.BillingUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import com.example.core.CameraFilter
import com.example.core.CameraMode
import com.example.core.CameraPreferences
import com.example.core.CompassReading
import com.example.core.CoordinateFormat
import com.example.core.FlashModeOption
import com.example.core.JalaliCalendar
import com.example.core.JalaliDate
import com.example.core.LocationReading
import com.example.core.MediaItem
import com.example.core.MediaType
import com.example.core.NorthReference
import com.example.core.VideoQualityOption
import com.example.core.WatermarkCorner
import com.example.core.WatermarkSnapshot
import com.example.data.CompassTracker
import com.example.data.LocationTracker
import com.example.data.MediaRepository
import com.example.data.PreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryFilter {
    ALL,
    PHOTOS,
    VIDEOS,
}

class ShamsCamViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    val locationTracker = LocationTracker(application)
    val compassTracker = CompassTracker(application)
    val mediaRepo = MediaRepository(application)

    val preferences: StateFlow<CameraPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CameraPreferences(),
    )

    val location: StateFlow<LocationReading> = locationTracker.reading
    val compass: StateFlow<CompassReading> = compassTracker.reading

    private val _jalaliNow = MutableStateFlow(JalaliCalendar.now())
    val jalaliNow: StateFlow<JalaliDate> = _jalaliNow.asStateFlow()

    val watermarkSnapshot: StateFlow<WatermarkSnapshot> = combine(
        _jalaliNow,
        location,
        compass,
        preferences,
    ) { date, loc, comp, prefs ->
        WatermarkSnapshot(
            jalaliDate = date,
            location = loc,
            compass = comp,
            preferences = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = WatermarkSnapshot(
            jalaliDate = JalaliCalendar.now(),
            location = LocationReading(),
            compass = CompassReading(),
            preferences = CameraPreferences(),
        ),
    )

    private val _cameraMode = MutableStateFlow(CameraMode.PHOTO)
    val cameraMode: StateFlow<CameraMode> = _cameraMode.asStateFlow()

    private val _flashMode = MutableStateFlow(FlashModeOption.OFF)
    val flashMode: StateFlow<FlashModeOption> = _flashMode.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _zoomRatio = MutableStateFlow(1f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _isCapturingPhoto = MutableStateFlow(false)
    val isCapturingPhoto: StateFlow<Boolean> = _isCapturingPhoto.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _mediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val mediaItems: StateFlow<List<MediaItem>> = _mediaItems.asStateFlow()

    private val _galleryFilter = MutableStateFlow(GalleryFilter.ALL)
    val galleryFilter: StateFlow<GalleryFilter> = _galleryFilter.asStateFlow()

    val filteredMedia: StateFlow<List<MediaItem>> = combine(_mediaItems, _galleryFilter) { items, filter ->
        when (filter) {
            GalleryFilter.ALL -> items
            GalleryFilter.PHOTOS -> items.filter { it.type == MediaType.PHOTO }
            GalleryFilter.VIDEOS -> items.filter { it.type == MediaType.VIDEO }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
    )

    private val _selectedMediaDetail = MutableStateFlow<MediaItem?>(null)
    val selectedMediaDetail: StateFlow<MediaItem?> = _selectedMediaDetail.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showProUpgradeSheet = MutableStateFlow(false)
    val showProUpgradeSheet: StateFlow<Boolean> = _showProUpgradeSheet.asStateFlow()

    private val _highlightedProSku = MutableStateFlow<String?>(null)
    val highlightedProSku: StateFlow<String?> = _highlightedProSku.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val billingManager = BazaarBillingManager(
        context = application,
        onEntitlementsUnlocked = { unlockText, unlockLogo ->
            viewModelScope.launch {
                prefsRepo.setProEntitlements(unlockText, unlockLogo)
                _showProUpgradeSheet.value = false
                _highlightedProSku.value = null
            }
        },
        onToast = { message -> emitMessage(message) },
    )
    val billingState: StateFlow<BillingUiState> = billingManager.state

    init {
        // Tick Jalali clock every second
        viewModelScope.launch {
            while (true) {
                _jalaliNow.value = JalaliCalendar.now()
                delay(1000L)
            }
        }
        // Keep GeomagneticField declination synced with GPS fixes
        viewModelScope.launch {
            location.collect { loc ->
                compassTracker.updateLocation(loc)
            }
        }
        refreshGallery()
    }

    fun startFieldSensors() {
        compassTracker.start()
        locationTracker.start()
    }

    fun stopFieldSensors() {
        compassTracker.stop()
        locationTracker.stop()
    }

    fun onPermissionsUpdated() {
        locationTracker.start()
    }

    fun setCameraMode(mode: CameraMode) {
        if (!_isRecording.value) {
            _cameraMode.value = mode
        }
    }

    fun cycleFlashMode() {
        _flashMode.value = _flashMode.value.next()
    }

    fun toggleCameraFacing() {
        if (!_isRecording.value) {
            val next = !_isFrontCamera.value
            _isFrontCamera.value = next
            compassTracker.setFrontCamera(next)
            _zoomRatio.value = 1f
        }
    }

    fun setZoomRatio(ratio: Float) {
        _zoomRatio.value = ratio
    }

    fun setRecordingState(recording: Boolean, paused: Boolean = false, durationMs: Long = 0L) {
        _isRecording.value = recording
        _isPaused.value = paused
        _recordingDurationMs.value = durationMs
    }

    fun setCapturingPhoto(capturing: Boolean) {
        _isCapturingPhoto.value = capturing
    }

    fun setShowSettingsSheet(show: Boolean) {
        _showSettingsSheet.value = show
    }

    fun openProSheet(highlightSku: String? = null) {
        _highlightedProSku.value = highlightSku
        _showProUpgradeSheet.value = true
        billingManager.clearStatusMessage()
        if (billingManager.state.value.isConfigured) {
            billingManager.connect()
        }
    }

    fun dismissProSheet() {
        _showProUpgradeSheet.value = false
        _highlightedProSku.value = null
    }

    fun purchaseProProduct(registry: ActivityResultRegistry, productId: String) {
        billingManager.purchase(registry, productId)
    }

    fun restoreProPurchases() {
        billingManager.restorePurchases()
    }

    fun setGalleryFilter(filter: GalleryFilter) {
        _galleryFilter.value = filter
    }

    fun emitMessage(message: String) {
        _toastMessage.tryEmit(message)
    }

    fun refreshGallery() {
        viewModelScope.launch {
            _mediaItems.value = mediaRepo.loadMediaItems()
        }
    }

    fun saveProcessedPhoto(bitmap: Bitmap, snapshot: WatermarkSnapshot, onDone: (Uri?) -> Unit) {
        viewModelScope.launch {
            val uri = mediaRepo.savePhoto(
                bitmap = bitmap,
                location = snapshot.location,
                compass = snapshot.compass,
                northReference = snapshot.preferences.northReference,
            )
            bitmap.recycle()
            _isCapturingPhoto.value = false
            if (uri != null) {
                refreshGallery()
                emitMessage("عکس با واترمارک و متادیتا ذخیره شد")
            } else {
                emitMessage("خطا در ذخیره عکس")
            }
            onDone(uri)
        }
    }

    fun loadMediaDetail(mediaType: MediaType, itemId: Long) {
        viewModelScope.launch {
            val base = _mediaItems.value.firstOrNull { it.type == mediaType && it.id == itemId } ?: run {
                val loaded = mediaRepo.loadMediaItems()
                _mediaItems.value = loaded
                loaded.firstOrNull { it.type == mediaType && it.id == itemId }
            }
            _selectedMediaDetail.value = base
            if (base != null && base.type == MediaType.PHOTO) {
                _selectedMediaDetail.value = mediaRepo.enrichPhotoExif(base)
            }
        }
    }

    fun deleteMedia(item: MediaItem, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val ok = mediaRepo.deleteItem(item)
            if (ok) {
                refreshGallery()
                if (_selectedMediaDetail.value?.id == item.id) {
                    _selectedMediaDetail.value = null
                }
                emitMessage("فایل از گالری حذف شد")
                onDeleted()
            } else {
                emitMessage("خطا در حذف فایل")
            }
        }
    }

    // Preferences setters
    fun selectFilter(filter: CameraFilter) {
        viewModelScope.launch { prefsRepo.setSelectedFilter(filter) }
    }

    fun toggleGrid() {
        viewModelScope.launch { prefsRepo.setShowGrid(!preferences.value.showGrid) }
    }

    fun toggleCompassHud() {
        viewModelScope.launch { prefsRepo.setShowCompassHud(!preferences.value.showCompassHud) }
    }

    fun setShowWatermark(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowWatermark(enabled) }
    }

    fun setWatermarkCorner(corner: WatermarkCorner) {
        viewModelScope.launch { prefsRepo.setWatermarkCorner(corner) }
    }

    fun setShowDirection(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowDirection(enabled) }
    }

    fun setShowCoordinates(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCoordinates(enabled) }
    }

    fun setShowDate(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowDate(enabled) }
    }

    fun setShowClock(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowClock(enabled) }
    }

    fun setShowCreator(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCreator(enabled) }
    }

    fun setShowAltitude(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowAltitude(enabled) }
    }

    fun setShowAccuracy(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowAccuracy(enabled) }
    }

    fun setShowPitch(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowPitch(enabled) }
    }

    fun setShowCompassHud(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCompassHud(enabled) }
    }

    fun setNorthReference(ref: NorthReference) {
        viewModelScope.launch { prefsRepo.setNorthReference(ref) }
    }

    fun setCoordinateFormat(format: CoordinateFormat) {
        viewModelScope.launch { prefsRepo.setCoordinateFormat(format) }
    }

    fun setPersianDigits(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPersianDigits(enabled) }
    }

    fun setVideoQuality(quality: VideoQualityOption) {
        viewModelScope.launch { prefsRepo.setVideoQuality(quality) }
    }

    fun setCustomWatermarkText(text: String) {
        viewModelScope.launch { prefsRepo.setCustomWatermarkText(text) }
    }

    fun setShowCustomText(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCustomText(enabled) }
    }

    fun setShowCustomLogo(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowCustomLogo(enabled) }
    }

    fun setWatermarkScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setWatermarkScale(scale) }
    }

    fun importCustomLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val raw = app.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    } ?: return@runCatching null

                    val maxDim = max(raw.width, raw.height).toFloat()
                    val scaled = if (maxDim > 256f) {
                        val factor = 256f / maxDim
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * factor).toInt().coerceAtLeast(1),
                            (raw.height * factor).toInt().coerceAtLeast(1),
                            true,
                        ).also { if (it !== raw) raw.recycle() }
                    } else {
                        raw
                    }

                    val targetFile = File(app.filesDir, "watermark_logo.png")
                    FileOutputStream(targetFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    scaled.recycle()
                    targetFile.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                prefsRepo.setCustomLogoPath(savedPath)
                prefsRepo.setShowCustomLogo(true)
                emitMessage("لوگوی اختصاصی روی واترمارک اضافه شد")
            } else {
                emitMessage("امکان خواندن تصویر لوگو وجود نداشت")
            }
        }
    }

    fun removeCustomLogo() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val path = preferences.value.customLogoPath
                if (path.isNotBlank()) {
                    runCatching { File(path).delete() }
                }
            }
            prefsRepo.setCustomLogoPath("")
            emitMessage("لوگو از واترمارک حذف شد")
        }
    }

    override fun onCleared() {
        stopFieldSensors()
        billingManager.disconnect()
        super.onCleared()
    }
}
