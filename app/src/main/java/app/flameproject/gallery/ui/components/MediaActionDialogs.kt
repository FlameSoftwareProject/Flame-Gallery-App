package app.flameproject.gallery.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.media.MediaFolder
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

private val batchTagDelimiterRegex = Regex("[,，;\\s]+")
private val invalidFileNameChars = charArrayOf('/', '\\', '\u0000')

@Composable
fun MoveCopyFolderDialog(
    itemCount: Int,
    folders: List<MediaFolder>,
    initialMove: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (targetFolderName: String, moveAfterCopy: Boolean) -> Unit
) {
    var moveAfterCopy by remember(initialMove) { mutableStateOf(initialMove) }
    var newFolderName by remember { mutableStateOf("") }
    var selectedExistingFolder by remember { mutableStateOf<MediaFolder?>(null) }

    val resolvedTargetName = newFolderName.trim().ifEmpty { selectedExistingFolder?.name.orEmpty() }
    val canConfirm = resolvedTargetName.isNotBlank() &&
        resolvedTargetName.none { it in invalidFileNameChars }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.dialog_move_copy_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.dialog_move_copy_subtitle, itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeTogglePill(
                        label = stringResource(R.string.action_copy),
                        icon = Icons.Rounded.ContentCopy,
                        selected = !moveAfterCopy,
                        onClick = { moveAfterCopy = false },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTogglePill(
                        label = stringResource(R.string.action_move),
                        icon = Icons.Rounded.FolderOpen,
                        selected = moveAfterCopy,
                        onClick = { moveAfterCopy = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                TextField(
                    value = newFolderName,
                    onValueChange = { value ->
                        newFolderName = value
                        if (value.isNotBlank()) {
                            selectedExistingFolder = null
                        }
                    },
                    singleLine = true,
                    shape = AppShapes.Input,
                    label = { Text(stringResource(R.string.dialog_create_folder_label)) },
                    placeholder = { Text(stringResource(R.string.dialog_create_folder_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canConfirm) onConfirm(resolvedTargetName, moveAfterCopy)
                        }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (folders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.dialog_existing_folders),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(folders, key = { it.bucketId }) { folder ->
                            val isSelected = selectedExistingFolder?.bucketId == folder.bucketId &&
                                newFolderName.isBlank()
                            FolderOptionRow(
                                folder = folder,
                                selected = isSelected,
                                onClick = {
                                    newFolderName = ""
                                    selectedExistingFolder = folder
                                }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(resolvedTargetName, moveAfterCopy) },
                enabled = canConfirm,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (moveAfterCopy) {
                        stringResource(R.string.action_move)
                    } else {
                        stringResource(R.string.action_copy)
                    }
                )
            }
        }
    )
}

@Composable
private fun ModeTogglePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = AppMotion.fastSpec(),
        label = "ModePillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ModePillContent"
    )

    Row(
        modifier = modifier
            .clip(AppShapes.Pill)
            .background(bgColor)
            .bounceClickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun FolderOptionRow(
    folder: MediaFolder,
    selected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val request = remember(folder.coverUri) {
        ImageRequest.Builder(context)
            .data(folder.coverUri)
            .crossfade(true)
            .build()
    }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = AppShapes.Medium,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(AppShapes.Small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = folder.relativePath.ifBlank { folder.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = folder.itemCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = subColor
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchTagDialog(
    itemCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (tags: List<String>) -> Unit
) {
    var rawInput by remember { mutableStateOf("") }
    val parsedTags = remember(rawInput) { parseBatchTags(rawInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.dialog_batch_tag_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.dialog_batch_tag_subtitle, itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextField(
                    value = rawInput,
                    onValueChange = { rawInput = it },
                    shape = AppShapes.Input,
                    placeholder = { Text(stringResource(R.string.dialog_batch_tag_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Tag,
                            contentDescription = null
                        )
                    },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (parsedTags.isNotEmpty()) onConfirm(parsedTags)
                        }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.dialog_batch_tag_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (parsedTags.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        parsedTags.forEach { tag ->
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedTags) },
                enabled = parsedTags.isNotEmpty(),
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(stringResource(R.string.btn_confirm))
            }
        }
    )
}

@Composable
fun RenameMediaDialog(
    currentDisplayName: String,
    onDismiss: () -> Unit,
    onConfirm: (newBaseName: String) -> Unit
) {
    val dotIndex = currentDisplayName.lastIndexOf('.')
    val hasExtension = dotIndex > 0 && dotIndex < currentDisplayName.lastIndex
    val initialBase = remember(currentDisplayName) {
        if (hasExtension) currentDisplayName.substring(0, dotIndex) else currentDisplayName
    }
    val extension = remember(currentDisplayName) {
        if (hasExtension) currentDisplayName.substring(dotIndex) else ""
    }

    var baseName by remember(currentDisplayName) { mutableStateOf(initialBase) }
    val trimmed = baseName.trim()
    val hasInvalidChar = trimmed.any { it in invalidFileNameChars }
    val isValid = trimmed.isNotEmpty() && !hasInvalidChar

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.dialog_rename_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = baseName,
                    onValueChange = { baseName = it },
                    singleLine = true,
                    shape = AppShapes.Input,
                    label = { Text(stringResource(R.string.dialog_rename_label)) },
                    isError = hasInvalidChar,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { if (isValid) onConfirm(trimmed) }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasInvalidChar) {
                    Text(
                        text = stringResource(R.string.dialog_rename_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (extension.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.dialog_rename_extension_kept, extension),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmed) },
                enabled = isValid,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(stringResource(R.string.action_rename))
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    itemCount: Int,
    canMoveToTrash: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
    defaultPermanent: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (permanent: Boolean) -> Unit
) {
    var permanent by remember(canMoveToTrash, defaultPermanent) {
        mutableStateOf(!canMoveToTrash || defaultPermanent)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (permanent) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (permanent) {
                        Icons.Rounded.DeleteForever
                    } else {
                        Icons.Rounded.DeleteOutline
                    },
                    contentDescription = null,
                    tint = if (permanent) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }
        },
        title = {
            Text(
                text = if (permanent) {
                    stringResource(R.string.dialog_delete_permanent_title)
                } else {
                    stringResource(R.string.dialog_delete_trash_title)
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (permanent) {
                        stringResource(R.string.dialog_delete_permanent_message, itemCount)
                    } else {
                        stringResource(R.string.dialog_delete_trash_message, itemCount)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (canMoveToTrash) {
                    Surface(
                        shape = AppShapes.Medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Medium)
                            .clickable { permanent = !permanent }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_delete_permanent_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Switch(
                                checked = permanent,
                                onCheckedChange = { permanent = it }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(permanent) },
                shape = AppShapes.Pill,
                colors = if (permanent) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (permanent) {
                        stringResource(R.string.action_delete_permanently)
                    } else {
                        stringResource(R.string.action_move_to_trash)
                    }
                )
            }
        }
    )
}

private fun parseBatchTags(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val seen = HashSet<String>()
    val result = mutableListOf<String>()
    for (part in raw.split(batchTagDelimiterRegex)) {
        val cleaned = part.trim().removePrefix("#").trim()
        if (cleaned.isNotEmpty() && seen.add(cleaned.lowercase())) {
            result.add(cleaned)
        }
    }
    return result
}
