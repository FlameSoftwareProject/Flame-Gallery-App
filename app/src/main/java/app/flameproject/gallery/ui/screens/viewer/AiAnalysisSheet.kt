package app.flameproject.gallery.ui.screens.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.ai.AiAnalysisResult
import app.flameproject.gallery.data.ai.AiChatMessage
import app.flameproject.gallery.data.local.AiEngineMode
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.ActiveAiPanelState
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.theme.AppShapes
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAnalysisSheet(
    item: MediaItem,
    annotation: MediaAnnotation?,
    aiState: ActiveAiPanelState,
    defaultEngineMode: AiEngineMode,
    isLocalLlmSupported: Boolean,
    isLocalModelReady: Boolean,
    isCustomEndpointConfigured: Boolean,
    onSelectEngineOverride: (useLocal: Boolean) -> Unit,
    onAnalyze: () -> Unit,
    onSendFollowUp: (question: String) -> Unit,
    onRemoveAiTag: (tag: String) -> Unit,
    onSaveAsVideoBookmark: (positionMs: Long, note: String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val framePositionMs = aiState.videoFramePositionMs
    val isVideoFrame = framePositionMs != null
    val effectiveUseLocal = aiState.useLocalEngineOverride
        ?: (defaultEngineMode == AiEngineMode.LOCAL_GEMMA)

    val effectiveResult = remember(item.id, aiState.mediaId, aiState.result, isVideoFrame, annotation) {
        when {
            aiState.mediaId == item.id && aiState.result != null -> aiState.result
            !isVideoFrame && annotation?.hasAiAnalysis == true -> AiAnalysisResult(
                summary = annotation.aiSummary,
                tags = annotation.aiTags,
                ocrText = annotation.aiOcrText,
                sceneNotes = annotation.aiSceneNotes,
                modelLabel = annotation.aiModelUsed
            )
            else -> null
        }
    }

    val removedTags = remember(item.id, effectiveResult?.tags) { mutableStateListOf<String>() }
    val visibleTags = remember(effectiveResult?.tags, removedTags.size) {
        effectiveResult?.tags.orEmpty().filterNot { tag ->
            removedTags.any { it.equals(tag, ignoreCase = true) }
        }
    }

    var summaryCopied by remember { mutableStateOf(false) }
    var ocrCopied by remember { mutableStateOf(false) }
    var savedBookmarkForFrame by remember(item.id, framePositionMs, effectiveResult) {
        mutableStateOf(false)
    }
    var followUpInput by remember(item.id, framePositionMs) { mutableStateOf("") }

    LaunchedEffect(summaryCopied) {
        if (summaryCopied) {
            delay(1800L)
            summaryCopied = false
        }
    }
    LaunchedEffect(ocrCopied) {
        if (ocrCopied) {
            delay(1800L)
            ocrCopied = false
        }
    }

    fun submitFollowUp() {
        val question = followUpInput.trim()
        if (question.isEmpty() || aiState.isAnalyzing || aiState.isChatLoading) return
        followUpInput = ""
        onSendFollowUp(question)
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (framePositionMs != null) {
                            stringResource(
                                R.string.ai_sheet_title_video_frame,
                                GalleryFormatters.formatDuration(framePositionMs)
                            )
                        } else {
                            stringResource(R.string.ai_sheet_title_photo)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        val activeEngineText = if (effectiveUseLocal) {
                            stringResource(R.string.ai_engine_local)
                        } else {
                            stringResource(R.string.ai_engine_custom)
                        }
                        val chipLabel = effectiveResult?.modelLabel
                            ?.takeIf { it.isNotBlank() }
                            ?.let { "$activeEngineText · $it" }
                            ?: activeEngineText
                        Text(
                            text = chipLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            EngineSwitchPill(
                useLocal = effectiveUseLocal,
                isLocalSupported = isLocalLlmSupported,
                onSelect = onSelectEngineOverride
            )

            if (!isLocalLlmSupported) {
                Text(
                    text = stringResource(R.string.ai_local_unsupported_32bit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            AnimatedVisibility(visible = !effectiveUseLocal) {
                Surface(
                    shape = AppShapes.Medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_custom_privacy_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            val missingLocalConfig = effectiveUseLocal && isLocalLlmSupported && !isLocalModelReady
            val missingCustomConfig = !effectiveUseLocal && !isCustomEndpointConfigured
            if (!aiState.isAnalyzing && aiState.errorMessage == null && (missingLocalConfig || missingCustomConfig)) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (missingLocalConfig) {
                                stringResource(R.string.ai_local_model_missing)
                            } else {
                                stringResource(R.string.ai_custom_endpoint_missing)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = onOpenAiSettings,
                            shape = AppShapes.Pill
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_open_settings))
                        }
                    }
                }
            }

            Button(
                onClick = onAnalyze,
                enabled = !aiState.isAnalyzing && (!effectiveUseLocal || isLocalLlmSupported),
                shape = AppShapes.Pill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (effectiveResult != null) Icons.Rounded.Refresh else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (effectiveResult != null) {
                        stringResource(R.string.ai_action_reanalyze)
                    } else {
                        stringResource(R.string.ai_action_analyze)
                    }
                )
            }

            if (aiState.errorMessage != null) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = aiState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenAiSettings,
                            shape = AppShapes.Pill
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_open_settings))
                        }
                    }
                }
            }

            if (aiState.isAnalyzing) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LoadingIndicator(modifier = Modifier.size(32.dp))
                            Text(
                                text = if (isVideoFrame) {
                                    stringResource(R.string.ai_analyzing_video_frame)
                                } else {
                                    stringResource(R.string.ai_analyzing_photo)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (aiState.streamingPreview.isNotBlank()) {
                            Surface(
                                shape = AppShapes.Large,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_streaming_preview),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = aiState.streamingPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (effectiveResult != null) {
                if (effectiveResult.summary.isNotBlank()) {
                    val summaryLabel = stringResource(R.string.ai_section_summary)
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = summaryLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = {
                                        copyAiText(context, summaryLabel, effectiveResult.summary)
                                        summaryCopied = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (summaryCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            SelectionContainer {
                                Text(
                                    text = effectiveResult.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (visibleTags.isNotEmpty()) {
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_section_tags),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                visibleTags.forEach { tag ->
                                    RemovableTagPill(
                                        label = tag,
                                        isAiTag = true,
                                        onRemove = {
                                            removedTags.add(tag)
                                            onRemoveAiTag(tag)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (effectiveResult.ocrText.isNotBlank()) {
                    val ocrLabel = stringResource(R.string.ai_section_ocr)
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ocrLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FilledTonalButton(
                                    onClick = {
                                        copyAiText(context, ocrLabel, effectiveResult.ocrText)
                                        ocrCopied = true
                                    },
                                    shape = AppShapes.Pill
                                ) {
                                    Icon(
                                        imageVector = if (ocrCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (ocrCopied) {
                                            stringResource(R.string.ai_copied)
                                        } else {
                                            stringResource(R.string.action_copy)
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            Surface(
                                shape = AppShapes.Medium,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = effectiveResult.ocrText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (effectiveResult.sceneNotes.isNotBlank()) {
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_section_scene_notes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SelectionContainer {
                                Text(
                                    text = effectiveResult.sceneNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                val bookmarkNote = effectiveResult.summary.ifBlank { effectiveResult.ocrText }
                if (framePositionMs != null && bookmarkNote.isNotBlank()) {
                    FilledTonalButton(
                        onClick = {
                            if (!savedBookmarkForFrame) {
                                onSaveAsVideoBookmark(framePositionMs, bookmarkNote)
                                savedBookmarkForFrame = true
                            }
                        },
                        shape = AppShapes.Pill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (savedBookmarkForFrame) {
                                Icons.Rounded.BookmarkAdded
                            } else {
                                Icons.Rounded.BookmarkAdd
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (savedBookmarkForFrame) {
                                stringResource(R.string.ai_saved_as_bookmark)
                            } else {
                                stringResource(
                                    R.string.ai_save_as_bookmark,
                                    GalleryFormatters.formatDuration(framePositionMs)
                                )
                            }
                        )
                    }
                }
            } else if (!aiState.isAnalyzing && aiState.errorMessage == null) {
                Surface(
                    shape = AppShapes.Card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.ai_empty_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }

            Surface(
                shape = AppShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_followup_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (aiState.chatMessages.isNotEmpty() || aiState.isChatLoading) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            aiState.chatMessages.forEach { message ->
                                FollowUpChatBubble(message = message)
                            }
                            if (aiState.isChatLoading) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Surface(
                                        shape = AppShapes.Large,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                            LoadingIndicator(modifier = Modifier.size(22.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = followUpInput,
                            onValueChange = { followUpInput = it },
                            placeholder = { Text(stringResource(R.string.ai_followup_placeholder)) },
                            singleLine = true,
                            shape = AppShapes.Pill,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitFollowUp() }),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = { submitFollowUp() },
                            enabled = followUpInput.isNotBlank() && !aiState.isAnalyzing && !aiState.isChatLoading,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.ai_followup_send)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineSwitchPill(
    useLocal: Boolean,
    isLocalSupported: Boolean,
    onSelect: (useLocal: Boolean) -> Unit
) {
    Surface(
        shape = AppShapes.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EngineOptionSegment(
                label = stringResource(R.string.ai_engine_local),
                icon = Icons.Rounded.Memory,
                selected = useLocal,
                enabled = isLocalSupported,
                onClick = { onSelect(true) },
                modifier = Modifier.weight(1f)
            )
            EngineOptionSegment(
                label = stringResource(R.string.ai_engine_custom),
                icon = Icons.Rounded.CloudQueue,
                selected = !useLocal,
                enabled = true,
                onClick = { onSelect(false) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EngineOptionSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = AppShapes.Pill,
        color = containerColor,
        modifier = modifier
            .clip(AppShapes.Pill)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FollowUpChatBubble(message: AiChatMessage) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = AppShapes.Large,
            color = if (message.isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            SelectionContainer {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private fun copyAiText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
