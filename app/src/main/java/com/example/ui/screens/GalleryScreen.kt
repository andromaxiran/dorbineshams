package com.example.ui.screens

import android.content.Intent
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.CoordinateFormat
import com.example.core.GeoFormatter
import com.example.core.JalaliCalendar
import com.example.core.MediaItem
import com.example.core.MediaType
import com.example.core.formatDuration
import com.example.core.formatNumber
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TelemetryTextStyle
import com.example.viewmodel.GalleryFilter
import com.example.viewmodel.ShamsCamViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: ShamsCamViewModel,
    onBack: () -> Unit,
    onOpenMedia: (MediaItem) -> Unit,
) {
    val items by viewModel.filteredMedia.collectAsStateWithLifecycle()
    val filter by viewModel.galleryFilter.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshGallery()
    }

    Scaffold(
        containerColor = ObsidianBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBackground,
                    titleContentColor = SlateTextPrimary,
                ),
                title = {
                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("gallery_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = SlateTextPrimary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Filter bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GalleryFilterChip(
                    label = stringResource(R.string.gallery_all),
                    selected = filter == GalleryFilter.ALL,
                    onClick = { viewModel.setGalleryFilter(GalleryFilter.ALL) },
                    modifier = Modifier.testTag("gallery_filter_all"),
                )
                GalleryFilterChip(
                    label = stringResource(R.string.gallery_photos),
                    selected = filter == GalleryFilter.PHOTOS,
                    onClick = { viewModel.setGalleryFilter(GalleryFilter.PHOTOS) },
                    modifier = Modifier.testTag("gallery_filter_photos"),
                )
                GalleryFilterChip(
                    label = stringResource(R.string.gallery_videos),
                    selected = filter == GalleryFilter.VIDEOS,
                    onClick = { viewModel.setGalleryFilter(GalleryFilter.VIDEOS) },
                    modifier = Modifier.testTag("gallery_filter_videos"),
                )
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianSurfaceHigh,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.size(84.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = SolarAmber,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.gallery_empty_title),
                            style = MaterialTheme.typography.titleMedium.copy(color = SlateTextPrimary),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.gallery_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(color = SlateTextSecondary),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarAmber,
                                contentColor = ObsidianBackground,
                            ),
                            modifier = Modifier.testTag("empty_gallery_camera_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.gallery_open_camera),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { "${it.type.name}_${it.id}" }) { item ->
                        MediaGridTile(
                            item = item,
                            persianDigits = prefs.persianDigits,
                            onClick = { onOpenMedia(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) SolarAmber.copy(alpha = 0.2f) else ObsidianSurfaceHigh,
        border = BorderStroke(1.dp, if (selected) SolarAmber else HairlineBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) SolarAmber else SlateTextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
private fun MediaGridTile(
    item: MediaItem,
    persianDigits: Boolean,
    onClick: () -> Unit,
) {
    val dateLabel = remember(item.dateAddedMillis, persianDigits) {
        JalaliCalendar.fromMillis(item.dateAddedMillis).formatShortDate(persianDigits)
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurfaceHigh)
            .clickable(onClick = onClick)
            .testTag("media_tile_${item.id}"),
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    ),
                ),
        )
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelSmall.copy(color = SlateTextPrimary),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
        if (item.type == MediaType.VIDEO) {
            Surface(
                shape = RoundedCornerShape(50),
                color = ObsidianGlass,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(12.dp),
                    )
                    if (item.durationMillis > 0L) {
                        Text(
                            text = formatDuration(item.durationMillis, persianDigits),
                            style = TelemetryTextStyle.copy(color = SlateTextPrimary),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    mediaType: MediaType,
    mediaId: Long,
    viewModel: ShamsCamViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val item by viewModel.selectedMediaDetail.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMetadataSheet by remember { mutableStateOf(false) }

    LaunchedEffect(mediaType, mediaId) {
        viewModel.loadMediaDetail(mediaType, mediaId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
    ) {
        val current = item
        if (current != null) {
            if (current.type == MediaType.PHOTO) {
                ZoomablePhoto(uri = current.uri, contentDescription = current.displayName)
            } else {
                LocalVideoPlayer(uri = current.uri, persianDigits = prefs.persianDigits)
            }

            // Top action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("viewer_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = SlateTextPrimary,
                    )
                }

                Row {
                    IconButton(
                        onClick = { showMetadataSheet = true },
                        modifier = Modifier.testTag("viewer_info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.cd_info),
                            tint = SolarAmber,
                        )
                    }
                    IconButton(
                        onClick = {
                            val mime = if (current.type == MediaType.PHOTO) "image/jpeg" else "video/mp4"
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, current.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, current.displayName))
                        },
                        modifier = Modifier.testTag("viewer_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share),
                            tint = SlateTextPrimary,
                        )
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("viewer_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = SignalRed,
                        )
                    }
                }
            }

            if (showDeleteDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = false },
                    containerColor = ObsidianSurface,
                    title = { Text(stringResource(R.string.delete_confirm_title)) },
                    text = { Text(stringResource(R.string.delete_confirm_message)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                                viewModel.deleteMedia(current) { onBack() }
                            },
                            modifier = Modifier.testTag("confirm_delete_button"),
                        ) {
                            Text(stringResource(R.string.confirm_delete), color = SignalRed)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = false }) {
                            Text(stringResource(R.string.cancel), color = SlateTextSecondary)
                        }
                    },
                )
            }

            if (showMetadataSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showMetadataSheet = false },
                    containerColor = ObsidianSurface,
                ) {
                    val jalali = JalaliCalendar.fromMillis(current.dateAddedMillis)
                    val coordsStr = if (current.latitude != null && current.longitude != null) {
                        when (prefs.coordinateFormat) {
                            CoordinateFormat.DD -> GeoFormatter.formatDD(current.latitude, current.longitude, prefs.persianDigits)
                            CoordinateFormat.DMS -> GeoFormatter.formatDMS(current.latitude, current.longitude, prefs.persianDigits)
                        }
                    } else {
                        stringResource(R.string.meta_unknown)
                    }
                    val dirStr = if (current.imgDirectionDeg != null) {
                        val refLabel = if (current.imgDirectionRef == "T") "شمال حقیقی" else "شمال مغناطیسی"
                        val azInt = current.imgDirectionDeg.roundToInt() % 360
                        val card = GeoFormatter.cardinalNameFa(current.imgDirectionDeg.toFloat())
                        formatNumber("${azInt}° $card ($refLabel)", prefs.persianDigits)
                    } else {
                        stringResource(R.string.meta_unknown)
                    }
                    val altStr = GeoFormatter.formatAltitude(current.altitudeMeters, prefs.persianDigits)
                        ?: stringResource(R.string.meta_unknown)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_title),
                            style = MaterialTheme.typography.titleLarge.copy(color = SolarAmber),
                        )
                        HorizontalDivider(color = HairlineBorder)
                        MetaRow(
                            label = stringResource(R.string.meta_type),
                            value = if (current.type == MediaType.PHOTO) "عکس (JPEG + EXIF)" else "فیلم (MP4)",
                        )
                        MetaRow(
                            label = stringResource(R.string.meta_date),
                            value = "${jalali.formatFullDate(prefs.persianDigits)} · ${jalali.formatTime(prefs.persianDigits)}",
                        )
                        MetaRow(label = stringResource(R.string.meta_direction), value = dirStr)
                        MetaRow(label = stringResource(R.string.meta_coordinates), value = coordsStr)
                        MetaRow(label = stringResource(R.string.meta_altitude), value = altStr)
                        if (current.type == MediaType.VIDEO && current.durationMillis > 0L) {
                            MetaRow(
                                label = stringResource(R.string.meta_duration),
                                value = formatDuration(current.durationMillis, prefs.persianDigits),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium.copy(color = SlateTextSecondary))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = SlateTextPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun ZoomablePhoto(uri: android.net.Uri, contentDescription: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4.5f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        Offset(offset.x + pan.x, offset.y + pan.y)
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = uri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}

@Composable
private fun LocalVideoPlayer(uri: android.net.Uri, persianDigits: Boolean) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, videoViewRef) {
        while (isPlaying) {
            val vv = videoViewRef
            if (vv != null) {
                positionMs = vv.currentPosition
                if (!vv.isPlaying) isPlaying = false
            }
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            videoViewRef?.stopPlayback()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        durationMs = mp.duration
                        mp.isLooping = false
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        positionMs = durationMs
                    }
                    videoViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Custom minimal bottom playback bar
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianGlass,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = {
                        val vv = videoViewRef ?: return@IconButton
                        if (vv.isPlaying) {
                            vv.pause()
                            isPlaying = false
                        } else {
                            vv.start()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.testTag("video_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = SolarAmber,
                    )
                }

                Text(
                    text = formatDuration(positionMs.toLong(), persianDigits),
                    style = TelemetryTextStyle.copy(color = SlateTextPrimary),
                )

                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                    onValueChange = { fraction ->
                        val target = (fraction * durationMs).toInt()
                        positionMs = target
                        videoViewRef?.seekTo(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = SolarAmber,
                        activeTrackColor = SolarAmber,
                        inactiveTrackColor = HairlineBorder,
                    ),
                    modifier = Modifier.weight(1f),
                )

                Text(
                    text = formatDuration(durationMs.toLong(), persianDigits),
                    style = TelemetryTextStyle.copy(color = SlateTextSecondary),
                )
            }
        }
    }
}
