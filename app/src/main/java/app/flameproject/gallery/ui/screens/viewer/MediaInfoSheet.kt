package app.flameproject.gallery.ui.screens.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.media.MediaExifDetails
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.theme.AppShapes
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaInfoSheet(
    item: MediaItem,
    exifDetails: MediaExifDetails?,
    isLoadingExif: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var coordinatesCopied by remember { mutableStateOf(false) }

    LaunchedEffect(coordinatesCopied) {
        if (coordinatesCopied) {
            delay(1800L)
            coordinatesCopied = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(AppShapes.Medium)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.info_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            InfoSectionCard(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.info_section_file)
            ) {
                InfoDetailRow(
                    label = stringResource(R.string.info_file_name),
                    value = item.displayName
                )
                if (item.bucketName.isNotBlank()) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_folder),
                        value = item.bucketName
                    )
                }
                val displayPath = item.relativePath.ifBlank { item.filePath.orEmpty() }
                if (displayPath.isNotBlank()) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_path),
                        value = displayPath
                    )
                }
                InfoDetailRow(
                    label = stringResource(R.string.info_file_size),
                    value = GalleryFormatters.formatFileSize(item.sizeBytes)
                )
                if (item.width > 0 && item.height > 0) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_resolution),
                        value = "${item.width} × ${item.height}"
                    )
                }
                if (item.mimeType.isNotBlank()) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_mime_type),
                        value = item.mimeType
                    )
                }
                if (item.isVideo && item.durationMs > 0L) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_duration),
                        value = GalleryFormatters.formatDuration(item.durationMs)
                    )
                }
                if (item.dateTakenMs > 0L) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_date_taken),
                        value = GalleryFormatters.formatDateTime(item.dateTakenMs)
                    )
                }
                if (item.dateModifiedSec > 0L) {
                    InfoDetailRow(
                        label = stringResource(R.string.info_date_modified),
                        value = GalleryFormatters.formatDateTime(item.dateModifiedSec * 1000L)
                    )
                }
            }

            if (isLoadingExif) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LoadingIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = stringResource(R.string.info_loading_exif),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (exifDetails != null && exifDetails.hasCameraMetadata()) {
                val cameraDevice = formatCameraDevice(exifDetails.cameraMake, exifDetails.cameraModel)
                val exposureSpecs = buildList {
                    exifDetails.aperture?.takeIf { it.isNotBlank() }?.let { add(it) }
                    exifDetails.exposureTime?.takeIf { it.isNotBlank() }?.let { add(it) }
                    exifDetails.iso?.takeIf { it.isNotBlank() }?.let { iso ->
                        add(if (iso.startsWith("ISO", ignoreCase = true)) iso else "ISO $iso")
                    }
                    exifDetails.focalLength?.takeIf { it.isNotBlank() }?.let { add(it) }
                }

                InfoSectionCard(
                    icon = Icons.Rounded.CameraAlt,
                    title = stringResource(R.string.info_section_camera)
                ) {
                    if (cameraDevice.isNotBlank()) {
                        InfoDetailRow(
                            label = stringResource(R.string.info_camera_device),
                            value = cameraDevice
                        )
                    }
                    if (exposureSpecs.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            exposureSpecs.forEach { spec ->
                                Surface(
                                    shape = AppShapes.Pill,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = spec,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    exifDetails.aperture?.takeIf { it.isNotBlank() }?.let {
                        InfoDetailRow(
                            label = stringResource(R.string.info_aperture),
                            value = it
                        )
                    }
                    exifDetails.exposureTime?.takeIf { it.isNotBlank() }?.let {
                        InfoDetailRow(
                            label = stringResource(R.string.info_shutter_speed),
                            value = it
                        )
                    }
                    exifDetails.iso?.takeIf { it.isNotBlank() }?.let {
                        InfoDetailRow(
                            label = stringResource(R.string.info_iso),
                            value = it
                        )
                    }
                    exifDetails.focalLength?.takeIf { it.isNotBlank() }?.let {
                        InfoDetailRow(
                            label = stringResource(R.string.info_focal_length),
                            value = it
                        )
                    }
                    exifDetails.dateTimeOriginal?.takeIf { it.isNotBlank() }?.let {
                        InfoDetailRow(
                            label = stringResource(R.string.info_capture_time),
                            value = it
                        )
                    }
                }
            }

            if (!isLoadingExif && exifDetails?.latitude != null && exifDetails.longitude != null) {
                val formattedCoords = String.format(
                    Locale.US,
                    "%.6f, %.6f",
                    exifDetails.latitude,
                    exifDetails.longitude
                )
                val coordinatesLabel = stringResource(R.string.info_gps_coordinates)
                InfoSectionCard(
                    icon = Icons.Rounded.LocationOn,
                    title = stringResource(R.string.info_section_location)
                ) {
                    InfoDetailRow(
                        label = coordinatesLabel,
                        value = formattedCoords
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = {
                            copyPlainText(context, coordinatesLabel, formattedCoords)
                            coordinatesCopied = true
                        },
                        shape = AppShapes.Pill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (coordinatesCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (coordinatesCopied) {
                                stringResource(R.string.ai_copied)
                            } else {
                                stringResource(R.string.info_copy_coordinates)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
private fun InfoDetailRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private fun MediaExifDetails.hasCameraMetadata(): Boolean =
    !cameraMake.isNullOrBlank() ||
        !cameraModel.isNullOrBlank() ||
        !aperture.isNullOrBlank() ||
        !exposureTime.isNullOrBlank() ||
        !iso.isNullOrBlank() ||
        !focalLength.isNullOrBlank() ||
        !dateTimeOriginal.isNullOrBlank()

private fun formatCameraDevice(make: String?, model: String?): String {
    val cleanMake = make?.trim().orEmpty()
    val cleanModel = model?.trim().orEmpty()
    return when {
        cleanMake.isEmpty() -> cleanModel
        cleanModel.isEmpty() -> cleanMake
        cleanModel.startsWith(cleanMake, ignoreCase = true) -> cleanModel
        else -> "$cleanMake $cleanModel"
    }
}

private fun copyPlainText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
