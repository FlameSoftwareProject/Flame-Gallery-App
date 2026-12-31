package app.flameproject.gallery.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flameproject.gallery.BuildConfig
import app.flameproject.gallery.R
import app.flameproject.gallery.data.ai.DeviceAiCapability
import app.flameproject.gallery.data.ai.DownloadStatus
import app.flameproject.gallery.data.ai.LocalModelSpec
import app.flameproject.gallery.data.ai.ModelCatalog
import app.flameproject.gallery.data.ai.ModelDownloadProgress
import app.flameproject.gallery.data.local.AiEngineMode
import app.flameproject.gallery.data.local.AppLanguage
import app.flameproject.gallery.data.local.DarkModePreference
import app.flameproject.gallery.data.local.LocalModelPreset
import app.flameproject.gallery.data.local.PaletteSeed
import app.flameproject.gallery.data.local.PaletteStyle
import app.flameproject.gallery.data.local.UserPreferences
import app.flameproject.gallery.data.media.MediaFolder
import app.flameproject.gallery.data.update.UpdateChecker
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.GalleryUiState
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import app.flameproject.gallery.ui.theme.generateColorScheme
import app.flameproject.gallery.ui.theme.resolveColorSeed
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    hiddenFolders: List<MediaFolder>,
    indexedPhotoCount: Int,
    totalMediaCount: Int,
    deviceAiCapability: DeviceAiCapability,
    downloadProgressMap: Map<String, ModelDownloadProgress>,
    installedModelSizes: Map<String, Long>,
    partialDownloadModelIds: Set<String>,
    isLocalModelLoadedInRam: Boolean,
    isImportingModel: Boolean,
    modelImportProgressText: String,
    isTestingCustomEndpoint: Boolean,
    customEndpointTestResult: String?,
    customEndpointTestSuccess: Boolean?,
    onDarkModeChanged: (DarkModePreference) -> Unit,
    onPureBlackChanged: (Boolean) -> Unit,
    onPaletteSeedChanged: (PaletteSeed) -> Unit,
    onPaletteStyleChanged: (PaletteStyle) -> Unit,
    onCustomColorHexChanged: (String) -> Unit,
    onLanguageChanged: (AppLanguage) -> Unit,
    onGridColumnsChanged: (Int) -> Unit,
    onShowVideosChanged: (Boolean) -> Unit,
    onVideoLongPressSpeedChanged: (Float) -> Unit,
    onUnhideFolder: (String) -> Unit,
    onUnhideAllFolders: () -> Unit,
    onClearAllAiAnalysis: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onAiEngineModeChanged: (AiEngineMode) -> Unit,
    onLocalModelPresetChanged: (LocalModelPreset) -> Unit,
    onStartModelDownload: (String) -> Unit,
    onPauseModelDownload: (String) -> Unit,
    onCancelModelDownload: (String) -> Unit,
    onDeleteLocalModel: (String) -> Unit,
    onImportLocalModel: (Uri) -> Unit,
    onDeleteImportedModel: () -> Unit,
    onUnloadLocalModel: () -> Unit,
    onHfMirrorBaseUrlChanged: (String) -> Unit,
    onHfAccessTokenChanged: (String) -> Unit,
    onCustomAiConfigChanged: (baseUrl: String, model: String, apiKey: String) -> Unit,
    onTestCustomEndpoint: (baseUrl: String, model: String, apiKey: String) -> Unit,
    onAiMaxImageDimensionChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var languageDialogOpen by remember { mutableStateOf(false) }
    var aboutDialogOpen by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val scope = rememberCoroutineScope()
    var colorPickerOpen by remember { mutableStateOf(false) }
    var hiddenFoldersDialogOpen by remember { mutableStateOf(false) }
    var clearAiConfirmOpen by remember { mutableStateOf(false) }
    var pendingDeleteModel by remember { mutableStateOf<DeleteModelTarget?>(null) }

    val context = LocalContext.current
    val isDarkMode = when (preferences.darkMode) {
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
        DarkModePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val dynamicScheme = remember(context, isDarkMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDarkMode) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    val importModelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportLocalModel(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Card 1: Appearance (Flame baseline)
        item {
            SettingsCard {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SectionHeader(icon = Icons.Filled.Palette, title = stringResource(R.string.settings_dark_mode))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModeSegment(
                            icon = Icons.Filled.BrightnessAuto,
                            label = stringResource(R.string.theme_system),
                            selected = preferences.darkMode == DarkModePreference.SYSTEM,
                            onClick = { onDarkModeChanged(DarkModePreference.SYSTEM) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeSegment(
                            icon = Icons.Filled.LightMode,
                            label = stringResource(R.string.theme_light),
                            selected = preferences.darkMode == DarkModePreference.LIGHT,
                            onClick = { onDarkModeChanged(DarkModePreference.LIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeSegment(
                            icon = Icons.Filled.DarkMode,
                            label = stringResource(R.string.theme_dark),
                            selected = preferences.darkMode == DarkModePreference.DARK,
                            onClick = { onDarkModeChanged(DarkModePreference.DARK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SubLabel(text = stringResource(R.string.settings_palette))
                    AnimatedVisibility(
                        visible = preferences.paletteSeed != PaletteSeed.DYNAMIC,
                        enter = expandVertically(AppMotion.spatialSpec()) + fadeIn(),
                        exit = shrinkVertically(AppMotion.spatialSpec()) + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ColorStyleOption(
                                    label = stringResource(R.string.style_tonal_spot),
                                    selected = preferences.paletteStyle == PaletteStyle.TONAL_SPOT,
                                    onClick = { onPaletteStyleChanged(PaletteStyle.TONAL_SPOT) },
                                    modifier = Modifier.weight(1f)
                                )
                                ColorStyleOption(
                                    label = stringResource(R.string.style_fidelity),
                                    selected = preferences.paletteStyle == PaletteStyle.FIDELITY,
                                    onClick = { onPaletteStyleChanged(PaletteStyle.FIDELITY) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ColorStyleOption(
                                    label = stringResource(R.string.style_expressive),
                                    selected = preferences.paletteStyle == PaletteStyle.EXPRESSIVE,
                                    onClick = { onPaletteStyleChanged(PaletteStyle.EXPRESSIVE) },
                                    modifier = Modifier.weight(1f)
                                )
                                ColorStyleOption(
                                    label = stringResource(R.string.style_vibrant),
                                    selected = preferences.paletteStyle == PaletteStyle.VIBRANT,
                                    onClick = { onPaletteStyleChanged(PaletteStyle.VIBRANT) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.DYNAMIC, preferences.customColorHex),
                                label = stringResource(R.string.theme_system),
                                overrideScheme = dynamicScheme,
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.DYNAMIC,
                                onClick = { onPaletteSeedChanged(PaletteSeed.DYNAMIC) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.LAVENDER, preferences.customColorHex),
                                label = stringResource(R.string.seed_lavender),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.LAVENDER,
                                onClick = { onPaletteSeedChanged(PaletteSeed.LAVENDER) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.MINT, preferences.customColorHex),
                                label = stringResource(R.string.seed_mint),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.MINT,
                                onClick = { onPaletteSeedChanged(PaletteSeed.MINT) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.MATCHA, preferences.customColorHex),
                                label = stringResource(R.string.seed_matcha),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.MATCHA,
                                onClick = { onPaletteSeedChanged(PaletteSeed.MATCHA) }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.MARIGOLD, preferences.customColorHex),
                                label = stringResource(R.string.seed_marigold),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.MARIGOLD,
                                onClick = { onPaletteSeedChanged(PaletteSeed.MARIGOLD) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.ROSE, preferences.customColorHex),
                                label = stringResource(R.string.seed_rose),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.ROSE,
                                onClick = { onPaletteSeedChanged(PaletteSeed.ROSE) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.OCEAN, preferences.customColorHex),
                                label = stringResource(R.string.seed_ocean),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.OCEAN,
                                onClick = { onPaletteSeedChanged(PaletteSeed.OCEAN) }
                            )
                            PaletteSwatch(
                                seed = resolveColorSeed(PaletteSeed.CUSTOM, preferences.customColorHex),
                                label = stringResource(R.string.seed_custom),
                                isDark = isDarkMode,
                                style = preferences.paletteStyle,
                                selected = preferences.paletteSeed == PaletteSeed.CUSTOM,
                                onClick = { onPaletteSeedChanged(PaletteSeed.CUSTOM) },
                                badge = {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = CircleShape
                                            )
                                            .clickable { colorPickerOpen = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_pure_black),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = preferences.pureBlack,
                            onCheckedChange = onPureBlackChanged,
                            thumbContent = {
                                Icon(
                                    if (preferences.pureBlack) Icons.Filled.Check else Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        // Card 2: Gallery & Storage
        item {
            GalleryStorageSettingsCard(
                preferences = preferences,
                hiddenFoldersCount = hiddenFolders.size,
                indexedPhotoCount = indexedPhotoCount,
                totalMediaCount = totalMediaCount,
                onGridColumnsChanged = onGridColumnsChanged,
                onShowVideosChanged = onShowVideosChanged,
                onVideoLongPressSpeedChanged = onVideoLongPressSpeedChanged,
                onManageHiddenFolders = { hiddenFoldersDialogOpen = true },
                onRequestClearAiIndex = { clearAiConfirmOpen = true },
                onExportBackupClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    exportBackupLauncher.launch("flame-gallery-backup-$stamp.json")
                },
                onImportBackupClick = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                }
            )
        }

        // Card 3: Privacy-First AI
        item {
            PrivacyAiSettingsCard(
                preferences = preferences,
                deviceAiCapability = deviceAiCapability,
                downloadProgressMap = downloadProgressMap,
                installedModelSizes = installedModelSizes,
                partialDownloadModelIds = partialDownloadModelIds,
                isLocalModelLoadedInRam = isLocalModelLoadedInRam,
                isImportingModel = isImportingModel,
                modelImportProgressText = modelImportProgressText,
                isTestingCustomEndpoint = isTestingCustomEndpoint,
                customEndpointTestResult = customEndpointTestResult,
                customEndpointTestSuccess = customEndpointTestSuccess,
                onAiEngineModeChanged = onAiEngineModeChanged,
                onLocalModelPresetChanged = onLocalModelPresetChanged,
                onStartModelDownload = onStartModelDownload,
                onPauseModelDownload = onPauseModelDownload,
                onCancelModelDownload = onCancelModelDownload,
                onRequestDeleteOfficialModel = { spec ->
                    pendingDeleteModel = DeleteModelTarget.Official(spec)
                },
                onPickLocalModel = { importModelLauncher.launch(arrayOf("*/*")) },
                onRequestDeleteImportedModel = { fileName ->
                    pendingDeleteModel = DeleteModelTarget.Imported(fileName)
                },
                onUnloadLocalModel = onUnloadLocalModel,
                onHfMirrorBaseUrlChanged = onHfMirrorBaseUrlChanged,
                onHfAccessTokenChanged = onHfAccessTokenChanged,
                onCustomAiConfigChanged = onCustomAiConfigChanged,
                onTestCustomEndpoint = onTestCustomEndpoint,
                onAiMaxImageDimensionChanged = onAiMaxImageDimensionChanged
            )
        }

        // Card 4: Language (Flame baseline)
        item {
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { languageDialogOpen = true }
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Text(text = stringResource(R.string.settings_language), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Text(
                        text = languageLabel(preferences.language),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Card 5: About (Flame baseline, Gallery repo, no web companion / short links)
        item {
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { aboutDialogOpen = true }
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(text = stringResource(R.string.settings_about), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    if (languageDialogOpen) {
        AlertDialog(
            onDismissRequest = { languageDialogOpen = false },
            shape = AppShapes.Dialog,
            title = { Text(text = stringResource(R.string.settings_language), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { language ->
                        val selected = preferences.language == language
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable {
                                    onLanguageChanged(language)
                                    languageDialogOpen = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = languageLabel(language),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { languageDialogOpen = false }) {
                    Text(stringResource(R.string.action_got_it))
                }
            }
        )
    }

    if (aboutDialogOpen) {
        AlertDialog(
            onDismissRequest = { aboutDialogOpen = false },
            shape = AppShapes.Dialog,
            title = { Text(text = stringResource(R.string.settings_about), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.about_privacy_statement),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = stringResource(R.string.about_datasource_statement),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        lineHeight = 16.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { safeOpenUrl(context, "https://flameproject.net") }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = stringResource(R.string.link_main_site), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (val state = updateState) {
                                    is UpdateState.Available -> safeOpenUrl(context, state.htmlUrl)
                                    UpdateState.Checking -> Unit
                                    else -> scope.launch {
                                        updateState = UpdateState.Checking
                                        updateState = runCatching { UpdateChecker.fetchLatestRelease() }.fold(
                                            onSuccess = { release ->
                                                when {
                                                    release == null -> UpdateState.NoRelease
                                                    UpdateChecker.isNewer(release.tagName, BuildConfig.VERSION_NAME) ->
                                                        UpdateState.Available(release.tagName, release.htmlUrl)
                                                    else -> UpdateState.UpToDate
                                                }
                                            },
                                            onFailure = { UpdateState.Failed }
                                        )
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(text = stringResource(R.string.check_updates), fontSize = 13.sp)
                        }
                        Text(
                            text = "v" + BuildConfig.VERSION_NAME,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when (val state = updateState) {
                        UpdateState.Checking -> Row(
                            modifier = Modifier.padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LoadingIndicator(modifier = Modifier.size(14.dp))
                        }
                        is UpdateState.Available -> Text(
                            text = stringResource(R.string.update_available, state.tagName),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        UpdateState.UpToDate -> Text(
                            text = stringResource(R.string.update_latest),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        UpdateState.NoRelease -> Text(
                            text = stringResource(R.string.update_none),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        UpdateState.Failed -> Text(
                            text = stringResource(R.string.update_failed),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        UpdateState.Idle -> Unit
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { safeOpenUrl(context, "https://github.com/FlameSoftwareProject/Flame-Gallery-App") }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painter = painterResource(id = R.drawable.github), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                            Text(text = stringResource(R.string.github_repository), fontSize = 13.sp)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { aboutDialogOpen = false }) {
                    Text(stringResource(R.string.btn_close))
                }
            }
        )
    }

    if (colorPickerOpen) {
        CustomColorPickerDialog(
            initialHex = preferences.customColorHex,
            onDismiss = { colorPickerOpen = false },
            onConfirm = { hex ->
                onCustomColorHexChanged(hex)
                onPaletteSeedChanged(PaletteSeed.CUSTOM)
                colorPickerOpen = false
            }
        )
    }

    if (hiddenFoldersDialogOpen) {
        SettingsHiddenFoldersDialog(
            hiddenFolders = hiddenFolders,
            onUnhideFolder = { bucketId ->
                onUnhideFolder(bucketId)
                if (hiddenFolders.size <= 1) {
                    hiddenFoldersDialogOpen = false
                }
            },
            onUnhideAll = {
                hiddenFoldersDialogOpen = false
                onUnhideAllFolders()
            },
            onDismiss = { hiddenFoldersDialogOpen = false }
        )
    }

    if (clearAiConfirmOpen) {
        AlertDialog(
            onDismissRequest = { clearAiConfirmOpen = false },
            shape = AppShapes.Dialog,
            title = {
                Text(
                    text = stringResource(R.string.settings_clear_ai_confirm_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_clear_ai_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { clearAiConfirmOpen = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clearAiConfirmOpen = false
                        onClearAllAiAnalysis()
                    },
                    shape = AppShapes.Pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.settings_clear_ai_index))
                }
            }
        )
    }

    pendingDeleteModel?.let { target ->
        val modelName = when (target) {
            is DeleteModelTarget.Official -> target.spec.displayName
            is DeleteModelTarget.Imported -> target.fileName
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteModel = null },
            shape = AppShapes.Dialog,
            title = {
                Text(
                    text = stringResource(R.string.settings_ai_delete_model_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_ai_delete_model_body, modelName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteModel = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (target) {
                            is DeleteModelTarget.Official -> onDeleteLocalModel(target.spec.id)
                            is DeleteModelTarget.Imported -> onDeleteImportedModel()
                        }
                        pendingDeleteModel = null
                    },
                    shape = AppShapes.Pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        )
    }
}

@Composable
private fun GalleryStorageSettingsCard(
    preferences: UserPreferences,
    hiddenFoldersCount: Int,
    indexedPhotoCount: Int,
    totalMediaCount: Int,
    onGridColumnsChanged: (Int) -> Unit,
    onShowVideosChanged: (Boolean) -> Unit,
    onVideoLongPressSpeedChanged: (Float) -> Unit,
    onManageHiddenFolders: () -> Unit,
    onRequestClearAiIndex: () -> Unit,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit
) {
    SettingsCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionHeader(icon = Icons.Rounded.PhotoLibrary, title = stringResource(R.string.settings_gallery_title))

            SubLabel(text = stringResource(R.string.settings_grid_columns))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UserPreferences.SUPPORTED_GRID_COLUMNS.forEach { cols ->
                    ColorStyleOption(
                        label = stringResource(R.string.settings_columns_option, cols),
                        selected = preferences.gridColumns == cols,
                        onClick = { onGridColumnsChanged(cols) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_show_videos),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = preferences.showVideos,
                    onCheckedChange = onShowVideosChanged,
                    thumbContent = {
                        Icon(
                            if (preferences.showVideos) Icons.Filled.Check else Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                )
            }

            SubLabel(text = stringResource(R.string.settings_video_long_press_speed))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UserPreferences.SUPPORTED_VIDEO_SPEEDS.chunked(4).forEach { speedRow ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        speedRow.forEach { speed ->
                            ColorStyleOption(
                                label = stringResource(R.string.video_speed_label, formatSpeedValue(speed)),
                                selected = abs(preferences.videoLongPressSpeed - speed) < 0.05f,
                                onClick = { onVideoLongPressSpeedChanged(speed) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = AppShapes.Medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_hidden_folders),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (hiddenFoldersCount > 0) {
                                stringResource(R.string.settings_hidden_folders_count, hiddenFoldersCount)
                            } else {
                                stringResource(R.string.settings_hidden_folders_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hiddenFoldersCount > 0) {
                        FilledTonalButton(
                            onClick = onManageHiddenFolders,
                            shape = AppShapes.Pill,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(stringResource(R.string.settings_manage_hidden_folders))
                        }
                    }
                }
            }

            Surface(
                shape = AppShapes.Medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InfoLine(
                        label = stringResource(R.string.settings_ai_index_status),
                        value = stringResource(R.string.settings_ai_index_count, indexedPhotoCount, totalMediaCount)
                    )
                    OutlinedButton(
                        onClick = onRequestClearAiIndex,
                        enabled = indexedPhotoCount > 0,
                        shape = AppShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_clear_ai_index))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SubLabel(text = stringResource(R.string.settings_backup_title))
                Text(
                    text = stringResource(R.string.settings_backup_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onExportBackupClick,
                        shape = AppShapes.Pill,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_backup_export),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onImportBackupClick,
                        shape = AppShapes.Pill,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_backup_import),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyAiSettingsCard(
    preferences: UserPreferences,
    deviceAiCapability: DeviceAiCapability,
    downloadProgressMap: Map<String, ModelDownloadProgress>,
    installedModelSizes: Map<String, Long>,
    partialDownloadModelIds: Set<String>,
    isLocalModelLoadedInRam: Boolean,
    isImportingModel: Boolean,
    modelImportProgressText: String,
    isTestingCustomEndpoint: Boolean,
    customEndpointTestResult: String?,
    customEndpointTestSuccess: Boolean?,
    onAiEngineModeChanged: (AiEngineMode) -> Unit,
    onLocalModelPresetChanged: (LocalModelPreset) -> Unit,
    onStartModelDownload: (String) -> Unit,
    onPauseModelDownload: (String) -> Unit,
    onCancelModelDownload: (String) -> Unit,
    onRequestDeleteOfficialModel: (LocalModelSpec) -> Unit,
    onPickLocalModel: () -> Unit,
    onRequestDeleteImportedModel: (String) -> Unit,
    onUnloadLocalModel: () -> Unit,
    onHfMirrorBaseUrlChanged: (String) -> Unit,
    onHfAccessTokenChanged: (String) -> Unit,
    onCustomAiConfigChanged: (baseUrl: String, model: String, apiKey: String) -> Unit,
    onTestCustomEndpoint: (baseUrl: String, model: String, apiKey: String) -> Unit,
    onAiMaxImageDimensionChanged: (Int) -> Unit
) {
    var mirrorSectionExpanded by remember { mutableStateOf(false) }
    var mirrorUrlDraft by remember { mutableStateOf(preferences.hfMirrorBaseUrl) }
    var hfTokenDraft by remember { mutableStateOf(preferences.hfAccessToken) }
    var showHfToken by remember { mutableStateOf(false) }

    var customBaseUrlDraft by remember { mutableStateOf(preferences.customAiBaseUrl) }
    var customModelDraft by remember { mutableStateOf(preferences.customAiModel) }
    var customApiKeyDraft by remember { mutableStateOf(preferences.customAiApiKey) }
    var showCustomApiKey by remember { mutableStateOf(false) }

    LaunchedEffect(preferences.hfMirrorBaseUrl) {
        if (mirrorUrlDraft.trim().trimEnd('/') != preferences.hfMirrorBaseUrl.trimEnd('/')) {
            mirrorUrlDraft = preferences.hfMirrorBaseUrl
        }
    }
    LaunchedEffect(preferences.hfAccessToken) {
        if (hfTokenDraft.trim() != preferences.hfAccessToken) {
            hfTokenDraft = preferences.hfAccessToken
        }
    }
    LaunchedEffect(preferences.customAiBaseUrl) {
        if (customBaseUrlDraft.trim() != preferences.customAiBaseUrl) {
            customBaseUrlDraft = preferences.customAiBaseUrl
        }
    }
    LaunchedEffect(preferences.customAiModel) {
        if (customModelDraft.trim() != preferences.customAiModel) {
            customModelDraft = preferences.customAiModel
        }
    }
    LaunchedEffect(preferences.customAiApiKey) {
        if (customApiKeyDraft.trim() != preferences.customAiApiKey) {
            customApiKeyDraft = preferences.customAiApiKey
        }
    }

    SettingsCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionHeader(
                icon = Icons.Filled.AutoAwesome,
                title = stringResource(R.string.settings_ai_privacy_title)
            )

            // Privacy statement notice
            Surface(
                shape = AppShapes.Large,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_ai_privacy_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        lineHeight = 18.sp
                    )
                }
            }

            // Engine mode selector
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeSegment(
                    icon = Icons.Rounded.Memory,
                    label = stringResource(R.string.ai_engine_local),
                    selected = preferences.aiEngineMode == AiEngineMode.LOCAL_GEMMA,
                    onClick = { onAiEngineModeChanged(AiEngineMode.LOCAL_GEMMA) },
                    modifier = Modifier.weight(1f)
                )
                ModeSegment(
                    icon = Icons.Rounded.CloudQueue,
                    label = stringResource(R.string.ai_engine_custom),
                    selected = preferences.aiEngineMode == AiEngineMode.CUSTOM_ENDPOINT,
                    onClick = { onAiEngineModeChanged(AiEngineMode.CUSTOM_ENDPOINT) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (preferences.aiEngineMode == AiEngineMode.LOCAL_GEMMA) {
                if (!deviceAiCapability.is64BitSupported) {
                    Surface(
                        shape = AppShapes.Large,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_ai_32bit_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.settings_ai_32bit_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                } else {
                    val ramText = String.format(Locale.US, "%.1f", deviceAiCapability.totalRamGb)
                    val recommendedName = ModelCatalog.findById(deviceAiCapability.recommendedModelId)?.displayName
                        ?: ModelCatalog.GEMMA_4_E2B.displayName

                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.settings_ai_device_ram_hint, ramText, recommendedName),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ModelCatalog.OFFICIAL_MODELS.forEach { spec ->
                        val preset = if (spec.id == ModelCatalog.GEMMA_4_E4B.id) {
                            LocalModelPreset.GEMMA_4_E4B
                        } else {
                            LocalModelPreset.GEMMA_4_E2B
                        }
                        val installedBytes = installedModelSizes[spec.id] ?: 0L
                        val progress = downloadProgressMap[spec.id]
                        val hasPartial = spec.id in partialDownloadModelIds

                        OfficialLocalModelCard(
                            spec = spec,
                            isRecommended = spec.id == deviceAiCapability.recommendedModelId,
                            isSelected = preferences.localModelPreset == preset,
                            installedBytes = installedBytes,
                            hasPartialOnDisk = hasPartial,
                            downloadProgress = progress,
                            onSelect = { onLocalModelPresetChanged(preset) },
                            onDownload = { onStartModelDownload(spec.id) },
                            onPause = { onPauseModelDownload(spec.id) },
                            onCancel = { onCancelModelDownload(spec.id) },
                            onDelete = { onRequestDeleteOfficialModel(spec) }
                        )
                    }

                    // Import custom .litertlm model card
                    val importedSize = installedModelSizes[GalleryUiState.IMPORTED_MODEL_SIZE_KEY] ?: 0L
                    val hasImported = preferences.importedModelPath.isNotBlank() && importedSize > 0L
                    val importedFileName = remember(preferences.importedModelPath) {
                        File(preferences.importedModelPath).name
                    }

                    ImportedLocalModelCard(
                        hasImported = hasImported,
                        fileName = importedFileName,
                        installedBytes = importedSize,
                        isSelected = preferences.localModelPreset == LocalModelPreset.CUSTOM_IMPORTED,
                        isImporting = isImportingModel,
                        importProgressText = modelImportProgressText,
                        onSelect = { onLocalModelPresetChanged(LocalModelPreset.CUSTOM_IMPORTED) },
                        onImportClick = onPickLocalModel,
                        onDeleteClick = { onRequestDeleteImportedModel(importedFileName) }
                    )

                    AnimatedVisibility(
                        visible = isLocalModelLoadedInRam,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FilledTonalButton(
                            onClick = onUnloadLocalModel,
                            shape = AppShapes.Pill,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_ai_unload_ram))
                        }
                    }

                    // Expandable Download Mirror & Token panel
                    val isOfficialMirror = ModelCatalog.isOfficialMirror(mirrorUrlDraft)
                    Surface(
                        shape = AppShapes.Large,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { mirrorSectionExpanded = !mirrorSectionExpanded }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_ai_mirror_section_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = AppShapes.Pill,
                                        color = if (isOfficialMirror) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (isOfficialMirror) {
                                                    R.string.settings_ai_mirror_badge_official
                                                } else {
                                                    R.string.settings_ai_mirror_badge_custom
                                                }
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOfficialMirror) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (mirrorSectionExpanded) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(
                                visible = mirrorSectionExpanded,
                                enter = expandVertically(AppMotion.spatialSpec()) + fadeIn(),
                                exit = shrinkVertically(AppMotion.spatialSpec()) + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SettingsInputField(
                                        value = mirrorUrlDraft,
                                        onValueChange = { value ->
                                            mirrorUrlDraft = value
                                            onHfMirrorBaseUrlChanged(value)
                                        },
                                        label = stringResource(R.string.settings_ai_mirror_url_label),
                                        placeholder = UserPreferences.DEFAULT_HF_MIRROR_BASE_URL,
                                        keyboardType = KeyboardType.Uri
                                    )

                                    if (!isOfficialMirror) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    mirrorUrlDraft = UserPreferences.DEFAULT_HF_MIRROR_BASE_URL
                                                    onHfMirrorBaseUrlChanged(UserPreferences.DEFAULT_HF_MIRROR_BASE_URL)
                                                }
                                            ) {
                                                Text(stringResource(R.string.settings_ai_mirror_reset))
                                            }
                                        }
                                    }

                                    // Explicit mirror trust warning
                                    Surface(
                                        shape = AppShapes.Medium,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier
                                                    .padding(top = 1.dp)
                                                    .size(17.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_ai_mirror_trust_warning),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                lineHeight = 17.sp
                                            )
                                        }
                                    }

                                    SettingsInputField(
                                        value = hfTokenDraft,
                                        onValueChange = { value ->
                                            hfTokenDraft = value
                                            onHfAccessTokenChanged(value)
                                        },
                                        label = stringResource(R.string.settings_ai_hf_token_label),
                                        placeholder = "hf_...",
                                        isPassword = true,
                                        passwordVisible = showHfToken,
                                        onTogglePasswordVisible = { showHfToken = !showHfToken }
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_ai_hf_token_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Custom endpoint mode
                Surface(
                    shape = AppShapes.Large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(19.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_ai_custom_trust_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            lineHeight = 18.sp
                        )
                    }
                }

                SettingsInputField(
                    value = customBaseUrlDraft,
                    onValueChange = { value ->
                        customBaseUrlDraft = value
                        onCustomAiConfigChanged(value, customModelDraft, customApiKeyDraft)
                    },
                    label = stringResource(R.string.field_base_url),
                    placeholder = "http://192.168.1.5:11434/v1",
                    keyboardType = KeyboardType.Uri
                )

                SettingsInputField(
                    value = customModelDraft,
                    onValueChange = { value ->
                        customModelDraft = value
                        onCustomAiConfigChanged(customBaseUrlDraft, value, customApiKeyDraft)
                    },
                    label = stringResource(R.string.field_model),
                    placeholder = "gemma4 / llava / qwen2.5vl"
                )

                SettingsInputField(
                    value = customApiKeyDraft,
                    onValueChange = { value ->
                        customApiKeyDraft = value
                        onCustomAiConfigChanged(customBaseUrlDraft, customModelDraft, value)
                    },
                    label = stringResource(R.string.settings_ai_api_key_optional),
                    placeholder = stringResource(R.string.settings_ai_api_key_optional_hint),
                    isPassword = true,
                    passwordVisible = showCustomApiKey,
                    onTogglePasswordVisible = { showCustomApiKey = !showCustomApiKey }
                )
                Text(
                    text = stringResource(R.string.settings_ai_api_key_optional_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FilledTonalButton(
                    onClick = {
                        onTestCustomEndpoint(customBaseUrlDraft, customModelDraft, customApiKeyDraft)
                    },
                    enabled = !isTestingCustomEndpoint &&
                        customBaseUrlDraft.isNotBlank() &&
                        customModelDraft.isNotBlank(),
                    shape = AppShapes.Pill,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    if (isTestingCustomEndpoint) {
                        LoadingIndicator(modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_testing))
                    } else {
                        Text(stringResource(R.string.action_test_connection))
                    }
                }

                if (customEndpointTestResult != null && customEndpointTestSuccess != null) {
                    Surface(
                        shape = AppShapes.Medium,
                        color = if (customEndpointTestSuccess) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (customEndpointTestSuccess) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.ErrorOutline
                                },
                                contentDescription = null,
                                tint = if (customEndpointTestSuccess) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = customEndpointTestResult,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (customEndpointTestSuccess) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                        }
                    }
                }
            }

            // Shared AI Image Size setting
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SubLabel(text = stringResource(R.string.settings_ai_image_size))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UserPreferences.SUPPORTED_AI_IMAGE_DIMENSIONS.forEach { dim ->
                        ColorStyleOption(
                            label = stringResource(R.string.settings_ai_image_size_px, dim),
                            selected = preferences.aiMaxImageDimension == dim,
                            onClick = { onAiMaxImageDimensionChanged(dim) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_ai_image_size_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OfficialLocalModelCard(
    spec: LocalModelSpec,
    isRecommended: Boolean,
    isSelected: Boolean,
    installedBytes: Long,
    hasPartialOnDisk: Boolean,
    downloadProgress: ModelDownloadProgress?,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val isInstalled = installedBytes > 0L
    val status = downloadProgress?.status ?: DownloadStatus.IDLE
    val isDownloading = status == DownloadStatus.PREPARING || status == DownloadStatus.DOWNLOADING
    val isPausedOrPartial = !isInstalled && !isDownloading &&
        (status == DownloadStatus.PAUSED || hasPartialOnDisk)

    val borderColor by animateColorAsState(
        targetValue = if (isSelected && isInstalled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ModelCardBorder"
    )

    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected && isInstalled) 1.5.dp else 1.dp,
                color = borderColor,
                shape = AppShapes.Large
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = spec.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isRecommended) {
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ai_model_recommended),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = spec.repoId,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (isInstalled) {
                        GalleryFormatters.formatFileSize(installedBytes)
                    } else {
                        "~${GalleryFormatters.formatFileSize(spec.approximateBytes)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isInstalled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (isDownloading || status == DownloadStatus.PAUSED) {
                val totalBytes = (downloadProgress?.totalBytes ?: 0L).takeIf { it > 0L } ?: spec.approximateBytes
                val downloadedBytes = downloadProgress?.downloadedBytes ?: 0L

                if (status == DownloadStatus.PREPARING) {
                    LinearProgressIndicator(
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(AppShapes.Pill)
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { downloadProgress?.progressFraction ?: 0f },
                        strokeCap = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(AppShapes.Pill)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${GalleryFormatters.formatFileSize(downloadedBytes)} / ${GalleryFormatters.formatFileSize(totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (status == DownloadStatus.DOWNLOADING) {
                        val threads = (downloadProgress?.activeThreads ?: 0).coerceAtLeast(1)
                        val speedLabel = GalleryFormatters.formatSpeed(downloadProgress?.speedBytesPerSec ?: 0L)
                        Text(
                            text = "$speedLabel · ${stringResource(R.string.settings_ai_threads_count, threads)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (status == DownloadStatus.PREPARING) {
                        Text(
                            text = stringResource(R.string.settings_ai_download_preparing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.settings_ai_download_paused),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (status == DownloadStatus.FAILED && !downloadProgress?.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = AppShapes.Small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = downloadProgress?.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isInstalled -> {
                        if (isSelected) {
                            Button(
                                onClick = {},
                                shape = AppShapes.Pill,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_ai_model_selected))
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onSelect,
                                shape = AppShapes.Pill,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(stringResource(R.string.settings_ai_model_select))
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    isDownloading -> {
                        FilledTonalButton(
                            onClick = onPause,
                            shape = AppShapes.Pill,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_pause))
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = AppShapes.Pill,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }

                    isPausedOrPartial -> {
                        Button(
                            onClick = onDownload,
                            shape = AppShapes.Pill,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_resume))
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            shape = AppShapes.Pill,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }

                    else -> {
                        FilledTonalButton(
                            onClick = onDownload,
                            shape = AppShapes.Pill,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_ai_download_model))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportedLocalModelCard(
    hasImported: Boolean,
    fileName: String,
    installedBytes: Long,
    isSelected: Boolean,
    isImporting: Boolean,
    importProgressText: String,
    onSelect: () -> Unit,
    onImportClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected && hasImported) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ImportedCardBorder"
    )

    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected && hasImported) 1.5.dp else 1.dp,
                color = borderColor,
                shape = AppShapes.Large
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_ai_import_model_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasImported) {
                            fileName
                        } else {
                            stringResource(R.string.settings_ai_import_model_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasImported) {
                    Text(
                        text = GalleryFormatters.formatFileSize(installedBytes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isImporting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LoadingIndicator(modifier = Modifier.size(20.dp))
                    Text(
                        text = if (importProgressText.isNotBlank()) {
                            "${stringResource(R.string.settings_ai_importing_model)} · $importProgressText"
                        } else {
                            stringResource(R.string.settings_ai_importing_model)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasImported) {
                    if (isSelected) {
                        Button(
                            onClick = {},
                            shape = AppShapes.Pill,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.settings_ai_model_selected), maxLines = 1)
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onSelect,
                            shape = AppShapes.Pill,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(stringResource(R.string.settings_ai_model_select), maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onImportClick,
                        enabled = !isImporting,
                        shape = AppShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(stringResource(R.string.settings_ai_import_replace), maxLines = 1)
                    }
                    IconButton(onClick = onDeleteClick, enabled = !isImporting) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onImportClick,
                        enabled = !isImporting,
                        shape = AppShapes.Pill,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_ai_import_button))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisible: (() -> Unit)? = null
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        shape = AppShapes.Input,
        label = { Text(label) },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else keyboardType
        ),
        trailingIcon = if (isPassword && onTogglePasswordVisible != null) {
            {
                IconButton(onClick = onTogglePasswordVisible) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = stringResource(
                            if (passwordVisible) R.string.hide_password else R.string.show_password
                        )
                    )
                }
            }
        } else {
            null
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SettingsHiddenFoldersDialog(
    hiddenFolders: List<MediaFolder>,
    onUnhideFolder: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        title = {
            Text(
                text = stringResource(R.string.folders_hidden_dialog_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (hiddenFolders.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_hidden_folders_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hiddenFolders, key = { it.bucketId }) { folder ->
                        Surface(
                            shape = AppShapes.Medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.photos_item_count, folder.itemCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onUnhideFolder(folder.bucketId) },
                                    shape = AppShapes.Pill,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(stringResource(R.string.folders_unhide))
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close))
            }
        },
        confirmButton = {
            if (hiddenFolders.isNotEmpty()) {
                Button(
                    onClick = onUnhideAll,
                    shape = AppShapes.Pill
                ) {
                    Text(stringResource(R.string.folders_unhide_all))
                }
            }
        }
    )
}

private fun formatSpeedValue(speed: Float): String {
    return String.format(Locale.US, "%.1f", speed).removeSuffix(".0")
}

private sealed interface DeleteModelTarget {
    data class Official(val spec: LocalModelSpec) : DeleteModelTarget
    data class Imported(val fileName: String) : DeleteModelTarget
}

// Flame baseline helpers preserved verbatim

@Composable
private fun languageLabel(language: AppLanguage): String = stringResource(
    when (language) {
        AppLanguage.SYSTEM -> R.string.language_system
        AppLanguage.EN -> R.string.language_en
        AppLanguage.ZH_HANS -> R.string.language_zh_hans
        AppLanguage.ZH_HANT -> R.string.language_zh_hant
        AppLanguage.JA -> R.string.language_ja
        AppLanguage.KO -> R.string.language_ko
        AppLanguage.RU -> R.string.language_ru
        AppLanguage.ES -> R.string.language_es
    }
)

@Composable
private fun SettingsCard(
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        content()
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun SubLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ModeSegment(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surface,
        animationSpec = AppMotion.spatialSpec(),
        label = "ModeContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        animationSpec = AppMotion.spatialSpec(),
        label = "ModeContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.outlineVariant,
        animationSpec = AppMotion.spatialSpec(),
        label = "ModeBorder"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = AppMotion.spatialSpec(),
        label = "ModeScale"
    )
    val segmentShape = animatedUniformShape(if (selected) 20.dp else 12.dp, label = "ModeMorph")
    Box(
        modifier = modifier
            .clip(segmentShape)
            .background(containerColor)
            .border(1.dp, borderColor, segmentShape)
            .semantics { this.selected = selected }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .bounceClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ColorStyleOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = AppMotion.spatialSpec(),
        label = "ColorStyleContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = AppMotion.spatialSpec(),
        label = "ColorStyleContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.outlineVariant,
        animationSpec = AppMotion.spatialSpec(),
        label = "ColorStyleBorder"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = AppMotion.spatialSpec(),
        label = "ColorStyleScale"
    )
    val optionShape = animatedUniformShape(if (selected) 20.dp else 12.dp, label = "ColorStyleMorph")
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(optionShape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = optionShape)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .semantics { this.selected = selected }
            .bounceClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PaletteSwatch(
    seed: Color,
    label: String,
    overrideScheme: ColorScheme? = null,
    isDark: Boolean = false,
    style: PaletteStyle = PaletteStyle.TONAL_SPOT,
    selected: Boolean,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null
) {
    val scheme: ColorScheme = overrideScheme ?: remember(seed, isDark, style) { generateColorScheme(seed, isDark, style) }
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = AppMotion.spatialSpec(),
        label = "SwatchBorder"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = 2.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .bounceClickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    drawArc(
                        color = scheme.primary,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = true,
                        style = Fill,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, size.height)
                    )
                    drawArc(
                        color = scheme.secondary,
                        startAngle = 90f,
                        sweepAngle = 90f,
                        useCenter = true,
                        style = Fill,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, size.height)
                    )
                    drawArc(
                        color = scheme.primaryContainer,
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = true,
                        style = Fill,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, size.height)
                    )
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            badge?.let {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    it()
                }
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Hue wheel and saturation-value square picker for the custom palette seed.
 */
@Composable
private fun CustomColorPickerDialog(
    initialHex: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val initialArgb = remember(initialHex) {
        runCatching { android.graphics.Color.parseColor(initialHex) }.getOrDefault(android.graphics.Color.parseColor("#009688"))
    }
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb, it) }
    }
    var hue by remember(initialHex) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialHex) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initialHex) { mutableFloatStateOf(initialHsv[2]) }
    val currentColor = Color.hsv(hue, saturation, value)
    val hexString = String.format("#%06X", 0xFFFFFF and currentColor.toArgb())
    val isColorDark = (0.299f * currentColor.red + 0.587f * currentColor.green + 0.114f * currentColor.blue) < 0.5f
    val hexTextColor = if (isColorDark) Color.White else Color.Black

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        title = { Text(stringResource(R.string.dialog_custom_color), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val pos = change.position
                                    val dx = pos.x - centerX
                                    val dy = pos.y - centerY
                                    val radius = sqrt(dx * dx + dy * dy)
                                    val outerRadius = minOf(size.width, size.height) / 2f
                                    val innerRadius = outerRadius - 32.dp.toPx()
                                    if (radius in innerRadius..outerRadius) {
                                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        if (angle < 0) angle += 360f
                                        hue = angle
                                    }
                                }
                            }
                    ) {
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val center = Offset(centerX, centerY)
                        val outerRadius = minOf(size.width, size.height) / 2f
                        val strokeWidth = 28.dp.toPx()
                        val innerRadius = outerRadius - strokeWidth / 2f
                        val sweepGradient = Brush.sweepGradient(
                            colors = listOf(
                                Color.Red, Color.Yellow, Color.Green,
                                Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                            ),
                            center = center
                        )
                        drawCircle(
                            brush = sweepGradient,
                            radius = innerRadius,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth)
                        )
                        val rad = Math.toRadians(hue.toDouble())
                        val handleX = centerX + innerRadius * cos(rad).toFloat()
                        val handleY = centerY + innerRadius * sin(rad).toFloat()
                        drawCircle(color = Color.White, radius = 10.dp.toPx(), center = Offset(handleX, handleY))
                        drawCircle(color = Color.hsv(hue, 1f, 1f), radius = 7.dp.toPx(), center = Offset(handleX, handleY))
                    }
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    if (w > 0 && h > 0) {
                                        saturation = (change.position.x / w).coerceIn(0f, 1f)
                                        value = (1f - change.position.y / h).coerceIn(0f, 1f)
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.White, Color.hsv(hue, 1f, 1f))
                                )
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black)
                                )
                            )
                            val handlePos = Offset(saturation * size.width, (1f - value) * size.height)
                            drawCircle(color = Color.White, radius = 8.dp.toPx(), center = handlePos, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                            drawCircle(color = Color.hsv(hue, saturation, value), radius = 6.dp.toPx(), center = handlePos)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .background(currentColor)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, AppShapes.Pill)
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = hexString,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = hexTextColor,
                        fontSize = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hexString) }) {
                Text(stringResource(R.string.btn_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun safeOpenUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object NoRelease : UpdateState
    data object Failed : UpdateState
    data class Available(val tagName: String, val htmlUrl: String) : UpdateState
}
