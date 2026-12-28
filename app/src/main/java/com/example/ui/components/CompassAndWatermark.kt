package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import com.example.core.CameraFilter
import com.example.core.CoordinateFormat
import com.example.core.GeoFormatter
import com.example.core.NorthReference
import com.example.core.WatermarkSnapshot
import com.example.core.formatNumber
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineStrong
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TelemetryTextStyle
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Geologist linear compass tape HUD pinned near the top of the viewfinder.
 * Displays a smooth scrolling azimuth scale, red North marker, amber crosshair,
 * exact numeric bearing, True/Magnetic badge, and calibration warning if needed.
 */
@Composable
fun CompassTapeHud(
    snapshot: WatermarkSnapshot,
    onCalibrationTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compass = snapshot.compass
    val prefs = snapshot.preferences
    val hasDecl = snapshot.location.hasFix
    val persianDigits = prefs.persianDigits

    val activeAz = if (compass.isAvailable && compass.hasReading) {
        compass.activeAzimuth(prefs.northReference, hasDecl)
    } else {
        0f
    }

    val cardinalLabel = if (compass.isAvailable && compass.hasReading) {
        GeoFormatter.cardinalNameFa(activeAz)
    } else {
        "---"
    }

    val refShort = if (prefs.northReference == NorthReference.TRUE && hasDecl) {
        "حقیقی"
    } else {
        "مغناطیسی"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Numeric bearing badge above tape
        Surface(
            shape = RoundedCornerShape(50),
            color = ObsidianGlass,
            border = BorderStroke(1.dp, HairlineBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (compass.isAvailable && compass.hasReading) {
                        formatNumber("${activeAz.roundToInt() % 360}°", persianDigits)
                    } else if (!compass.isAvailable) {
                        "قطب‌نما ندارد"
                    } else {
                        "--°"
                    },
                    style = TelemetryTextStyle.copy(
                        color = SolarAmber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = cardinalLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = SlateTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "· $refShort",
                    style = MaterialTheme.typography.labelSmall.copy(color = SlateTextSecondary),
                )
                if (prefs.showPitch && compass.isAvailable && compass.hasReading) {
                    Text(
                        text = "· شیب ${GeoFormatter.formatPitch(compass.pitchDeg, persianDigits)}",
                        style = MaterialTheme.typography.labelSmall.copy(color = SlateTextSecondary),
                    )
                }
            }
        }

        if (compass.isAvailable) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ObsidianGlass,
                                ObsidianGlass,
                                Color.Transparent,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // Force LTR for angular degree tape so East is always right of North
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val visibleHalfRange = 65f // degrees left/right
                        val pxPerDeg = size.width / (visibleHalfRange * 2f)

                        val startDeg = (activeAz - visibleHalfRange).toInt() - 1
                        val endDeg = (activeAz + visibleHalfRange).toInt() + 1

                        for (d in startDeg..endDeg) {
                            if (d % 5 != 0) continue
                            val norm = ((d % 360) + 360) % 360
                            val delta = d - activeAz
                            val x = cx + delta * pxPerDeg
                            if (x < 4f || x > size.width - 4f) continue

                            val edgeFade = (1f - kotlin.math.abs(delta) / visibleHalfRange).coerceIn(0f, 1f)
                            val isCardinal = norm % 90 == 0
                            val isMajor = norm % 30 == 0
                            val isMid = norm % 15 == 0

                            val tickHeight = when {
                                isCardinal -> size.height * 0.56f
                                isMajor -> size.height * 0.40f
                                isMid -> size.height * 0.28f
                                else -> size.height * 0.16f
                            }
                            val color = when {
                                norm == 0 -> SignalRed.copy(alpha = edgeFade)
                                isCardinal -> SolarAmber.copy(alpha = edgeFade)
                                isMajor -> SlateTextPrimary.copy(alpha = edgeFade * 0.9f)
                                else -> SlateTextSecondary.copy(alpha = edgeFade * 0.55f)
                            }
                            drawLine(
                                color = color,
                                start = Offset(x, size.height - tickHeight),
                                end = Offset(x, size.height - 2f),
                                strokeWidth = if (isCardinal) 3f else if (isMajor) 2f else 1.2f,
                            )
                            if (isCardinal) {
                                drawCircle(
                                    color = if (norm == 0) SignalRed.copy(alpha = edgeFade) else SolarAmber.copy(alpha = edgeFade),
                                    radius = if (norm == 0) 4f else 2.5f,
                                    center = Offset(x, 8f),
                                )
                            }
                        }

                        // Fixed center aiming indicator
                        drawLine(
                            color = SolarAmber,
                            start = Offset(cx, 0f),
                            end = Offset(cx, size.height),
                            strokeWidth = 2.6f,
                        )
                        val tri = Path().apply {
                            moveTo(cx, 6f)
                            lineTo(cx - 5f, 0f)
                            lineTo(cx + 5f, 0f)
                            close()
                        }
                        drawPath(tri, color = SolarAmber)
                    }
                }
            }
        }

        if (compass.needsCalibration) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = SolarAmber.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onCalibrationTap)
                    .testTag("compass_calibration_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "کالیبره قطب‌نما (لمس برای راهنما)",
                        style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber),
                    )
                }
            }
        }
    }
}

/**
 * Live frosted-glass minimal corner watermark card matching the burned-in WatermarkRenderer output.
 */
@Composable
fun LiveWatermarkCard(
    snapshot: WatermarkSnapshot,
    modifier: Modifier = Modifier,
) {
    val prefs = snapshot.preferences
    val persianDigits = prefs.persianDigits
    val hasDecl = snapshot.location.hasFix
    val compass = snapshot.compass

    val activeAz = if (compass.isAvailable && compass.hasReading) {
        compass.activeAzimuth(prefs.northReference, hasDecl)
    } else {
        0f
    }
    val dirText = if (prefs.showDirection) {
        if (compass.isAvailable && compass.hasReading) {
            val cardinal = GeoFormatter.cardinalNameFa(activeAz)
            val refLabel = if (prefs.northReference == NorthReference.TRUE && hasDecl) "حقیقی" else "مغناطیسی"
            formatNumber("${activeAz.roundToInt() % 360}° $cardinal · $refLabel", persianDigits)
        } else if (!compass.isAvailable) {
            "قطب‌نما در دسترس نیست"
        } else {
            "در حال خواندن جهت…"
        }
    } else {
        null
    }

    val coordsText = if (prefs.showCoordinates) {
        if (snapshot.location.hasFix && snapshot.location.latitude != null && snapshot.location.longitude != null) {
            when (prefs.coordinateFormat) {
                CoordinateFormat.DD -> GeoFormatter.formatDD(snapshot.location.latitude, snapshot.location.longitude, persianDigits)
                CoordinateFormat.DMS -> GeoFormatter.formatDMS(snapshot.location.latitude, snapshot.location.longitude, persianDigits)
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
    if (prefs.showAccuracy && snapshot.location.hasFix && snapshot.location.accuracyMeters != null) {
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
    val dateTimeText = dateTimeParts.joinToString(" · ").takeIf { it.isNotEmpty() }

    val footerText = buildList {
        if (prefs.showPitch && compass.isAvailable && compass.hasReading) {
            add("شیب ${GeoFormatter.formatPitch(compass.pitchDeg, persianDigits)}")
        }
        if (prefs.showCreator) {
            add("دوربین شمس")
        }
    }.joinToString("  |  ").takeIf { it.isNotEmpty() }

    val customText = if (prefs.showCustomText && prefs.proTextUnlocked) prefs.customWatermarkText.trim() else ""
    val logoFile = if (prefs.showCustomLogo && prefs.proLogoUnlocked && prefs.customLogoPath.isNotBlank()) {
        File(prefs.customLogoPath).takeIf { it.exists() }
    } else {
        null
    }

    val hasTextContent = customText.isNotEmpty() ||
        dirText != null ||
        coordsText != null ||
        altLine != null ||
        dateTimeText != null ||
        footerText != null

    if (!hasTextContent && logoFile == null) return

    val s = prefs.watermarkScale.coerceIn(0.55f, 1.35f)

    Surface(
        modifier = modifier.widthIn(min = if (hasTextContent) (120f * s).dp else 0.dp, max = (280f * s).dp),
        shape = RoundedCornerShape((15f * s).dp),
        color = Color(0xD60A0C11),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = (13f * s).dp, vertical = (11f * s).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((9f * s).dp),
        ) {
            if (hasTextContent) {
                // RTL start edge (right): solar amber vertical accent bar auto-sized to content
                Box(
                    modifier = Modifier
                        .width((3.2f * s).dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(SolarAmber),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy((2.5f * s).dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    // Optional custom word / project label
                    if (customText.isNotEmpty()) {
                        Text(
                            text = customText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = SolarAmber,
                                fontWeight = FontWeight.Bold,
                                fontSize = (10.5f * s).sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Optional direction / mini compass needle + azimuth (compact balanced size)
                    if (dirText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((5f * s).dp),
                        ) {
                            MiniCompassGlyph(azimuthDeg = activeAz, modifier = Modifier.size((13.5f * s).dp))
                            Text(
                                text = dirText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = SlateTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (9.8f * s).sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Optional GPS coordinates
                    if (coordsText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((4f * s).dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = SolarAmber,
                                modifier = Modifier.size((11.5f * s).dp),
                            )
                            Text(
                                text = coordsText,
                                style = TelemetryTextStyle.copy(color = SolarAmber, fontSize = (9.5f * s).sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Optional Altitude + Accuracy
                    if (altLine != null) {
                        Text(
                            text = altLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SlateTextSecondary,
                                fontSize = (9.5f * s).sp,
                            ),
                            maxLines = 1,
                        )
                    }

                    // Optional Jalali Date / Time
                    if (dateTimeText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((4f * s).dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = SlateTextSecondary,
                                modifier = Modifier.size((10.5f * s).dp),
                            )
                            Text(
                                text = dateTimeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = SlateTextPrimary.copy(alpha = 0.9f),
                                    fontSize = (9.5f * s).sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Optional Pitch + App label
                    if (footerText != null) {
                        Text(
                            text = footerText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SlateTextSecondary.copy(alpha = 0.92f),
                                fontSize = (9f * s).sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (logoFile != null) {
                AsyncImage(
                    model = logoFile,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size((38f * s).dp)
                        .clip(RoundedCornerShape((9f * s).dp))
                        .background(Color(0xE6161A22))
                        .border(1.dp, SolarAmber.copy(alpha = 0.55f), RoundedCornerShape((9f * s).dp))
                        .padding(3.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniCompassGlyph(azimuthDeg: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension / 2f - 1f
        drawCircle(
            color = SolarAmber.copy(alpha = 0.85f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6f),
        )
        val rad = Math.toRadians((-azimuthDeg - 90.0))
        val tipLen = r * 0.78f
        val tailLen = r * 0.62f
        val sideLen = r * 0.30f

        val tip = Offset(cx + (cos(rad) * tipLen).toFloat(), cy + (sin(rad) * tipLen).toFloat())
        val tail = Offset(cx - (cos(rad) * tailLen).toFloat(), cy - (sin(rad) * tailLen).toFloat())
        val perpX = (-sin(rad) * sideLen).toFloat()
        val perpY = (cos(rad) * sideLen).toFloat()

        drawPath(
            path = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(cx + perpX, cy + perpY)
                lineTo(cx - perpX, cy - perpY)
                close()
            },
            color = SignalRed,
        )
        drawPath(
            path = Path().apply {
                moveTo(tail.x, tail.y)
                lineTo(cx + perpX, cy + perpY)
                lineTo(cx - perpX, cy - perpY)
                close()
            },
            color = SlateTextPrimary,
        )
    }
}

@Composable
fun RuleOfThirdsGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.24f)
        drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.2f)
        drawLine(lineColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = 1.2f)
        drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.2f)
        drawLine(lineColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = 1.2f)
        // Subtle horizon center tick for leveling strata photos
        drawLine(SolarAmber.copy(alpha = 0.5f), Offset(w / 2f - 18f, h / 2f), Offset(w / 2f + 18f, h / 2f), strokeWidth = 1.8f)
        drawLine(SolarAmber.copy(alpha = 0.5f), Offset(w / 2f, h / 2f - 18f), Offset(w / 2f, h / 2f + 18f), strokeWidth = 1.8f)
    }
}

@Composable
fun FocusRing(position: Offset?, visible: Boolean) {
    val alpha by animateFloatAsState(
        targetValue = if (visible && position != null) 1f else 0f,
        animationSpec = spring(),
        label = "focus_alpha",
    )
    if (alpha <= 0.01f || position == null) return
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha),
    ) {
        val radius = 34.dp.toPx()
        drawCircle(
            color = SolarAmber,
            radius = radius,
            center = position,
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(
            color = SolarAmber.copy(alpha = 0.7f),
            radius = 3.dp.toPx(),
            center = position,
        )
    }
}

@Composable
fun FilterStrip(
    selectedFilter: CameraFilter,
    onSelectFilter: (CameraFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(CameraFilter.entries, key = { it.id }) { filter ->
            val selected = filter == selectedFilter
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) SolarAmber.copy(alpha = 0.22f) else ObsidianGlass,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) SolarAmber else HairlineStrong.copy(alpha = 0.28f),
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelectFilter(filter) }
                    .testTag("filter_chip_${filter.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(filter.previewSwatch)
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                    )
                    Text(
                        text = stringResource(filter.labelRes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (selected) SolarAmber else SlateTextPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}
