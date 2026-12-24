package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.core.CompassReading
import com.example.core.LocationReading
import com.example.core.MediaItem
import com.example.core.MediaType
import com.example.core.NorthReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaRepository(private val context: Context) {

    private val resolver = context.contentResolver

    companion object {
        private const val PHOTO_ALBUM = "DCIM/ShamsCam"
        private const val VIDEO_ALBUM = "Movies/ShamsCam"
        private const val FILE_PREFIX = "ShamsCam_"
    }

    private fun generateBaseName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "$FILE_PREFIX$stamp"
    }

    fun createVideoContentValues(): ContentValues {
        val name = "${generateBaseName()}.mp4"
        return ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, VIDEO_ALBUM)
            }
        }
    }

    /**
     * Saves processed JPEG photo to DCIM/ShamsCam and embeds GPS, altitude,
     * and compass direction (EXIF GPSImgDirection + T/M ref) for GIS/geologists.
     */
    suspend fun savePhoto(
        bitmap: Bitmap,
        location: LocationReading,
        compass: CompassReading,
        northReference: NorthReference,
    ): Uri? = withContext(Dispatchers.IO) {
        val name = "${generateBaseName()}.jpg"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, PHOTO_ALBUM)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(collection, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 93, out)
            } ?: throw IOException("Failed to open output stream")

            // Write EXIF GPS, Altitude & Compass ImgDirection
            runCatching {
                resolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                    val exif = ExifInterface(pfd.fileDescriptor)
                    exif.setAttribute(ExifInterface.TAG_MAKE, "ShamsCam")
                    exif.setAttribute(ExifInterface.TAG_MODEL, "ShamsCam Geology Field Camera")
                    exif.setAttribute(
                        ExifInterface.TAG_ARTIST,
                        "Ahmad Shamsaei",
                    )

                    if (location.hasFix && location.latitude != null && location.longitude != null) {
                        val fakeLoc = Location("shamscam").apply {
                            latitude = location.latitude
                            longitude = location.longitude
                            if (location.altitudeMeters != null) {
                                altitude = location.altitudeMeters
                            }
                        }
                        exif.setGpsInfo(fakeLoc)
                    }

                    if (compass.isAvailable && compass.hasReading) {
                        val hasDecl = location.hasFix
                        val az = compass.activeAzimuth(northReference, hasDecl)
                        val ref = if (northReference == NorthReference.TRUE && hasDecl) "T" else "M"
                        val rationalAz = "${Math.round(az * 100)}/100"
                        exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, rationalAz)
                        exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, ref)
                    }

                    exif.saveAttributes()
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            uri
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    /**
     * Queries photos and videos created by ShamsCam using scoped MediaStore.
     * No broad storage permissions required on Android 10+.
     */
    suspend fun loadMediaItems(): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        items += queryPhotos()
        items += queryVideos()
        items.sortByDescending { it.dateAddedMillis }
        items
    }

    private fun queryPhotos(): List<MediaItem> {
        val list = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("${FILE_PREFIX}%")
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: ""
                    val dateMs = cursor.getLong(dateCol) * 1000L
                    val uri = ContentUris.withAppendedId(collection, id)
                    list.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            type = MediaType.PHOTO,
                            displayName = name,
                            dateAddedMillis = dateMs,
                        ),
                    )
                }
            }
        }
        return list
    }

    private fun queryVideos(): List<MediaItem> {
        val list = mutableListOf<MediaItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DURATION,
        )
        val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("${FILE_PREFIX}%")
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: ""
                    val dateMs = cursor.getLong(dateCol) * 1000L
                    val durationMs = cursor.getLong(durCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    list.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            type = MediaType.VIDEO,
                            displayName = name,
                            dateAddedMillis = dateMs,
                            durationMillis = durationMs,
                        ),
                    )
                }
            }
        }
        return list
    }

    suspend fun enrichPhotoExif(item: MediaItem): MediaItem = withContext(Dispatchers.IO) {
        if (item.type != MediaType.PHOTO) return@withContext item
        runCatching {
            resolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = exif.latLong
                val alt = exif.getAltitude(Double.NaN).takeIf { !it.isNaN() }
                val dirRaw = exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION)
                val dirDeg = parseRational(dirRaw)
                val dirRef = exif.getAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF)
                item.copy(
                    latitude = latLong?.get(0),
                    longitude = latLong?.get(1),
                    altitudeMeters = alt,
                    imgDirectionDeg = dirDeg,
                    imgDirectionRef = dirRef,
                )
            } ?: item
        }.getOrDefault(item)
    }

    private fun parseRational(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        return if (raw.contains("/")) {
            val parts = raw.split("/")
            val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
            val den = parts.getOrNull(1)?.toDoubleOrNull() ?: return null
            if (den == 0.0) null else num / den
        } else {
            raw.toDoubleOrNull()
        }
    }

    suspend fun deleteItem(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            resolver.delete(item.uri, null, null) > 0
        }.getOrDefault(false)
    }

    @Suppress("unused")
    private fun ensureLegacyPathNote(): String = Environment.DIRECTORY_DCIM
}
