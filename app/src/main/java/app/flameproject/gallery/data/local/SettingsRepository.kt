package app.flameproject.gallery.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "flame_gallery_settings")

/**
 * Persists appearance, gallery display, playback, and local/custom AI preferences.
 */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val PALETTE_SEED = stringPreferencesKey("palette_seed")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val CUSTOM_HEX = stringPreferencesKey("custom_hex")
        val LANGUAGE = stringPreferencesKey("language")

        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val SHOW_VIDEOS = booleanPreferencesKey("show_videos")
        val FOLDER_SORT_ORDER = stringPreferencesKey("folder_sort_order")
        val HIDDEN_BUCKET_IDS = stringSetPreferencesKey("hidden_bucket_ids")
        val PINNED_BUCKET_IDS = stringSetPreferencesKey("pinned_bucket_ids")
        val VIDEO_LONG_PRESS_SPEED = floatPreferencesKey("video_long_press_speed")
        val VIDEO_SUBTITLE_SCALE = floatPreferencesKey("video_subtitle_scale")

        val AI_ENGINE_MODE = stringPreferencesKey("ai_engine_mode")
        val LOCAL_MODEL_PRESET = stringPreferencesKey("local_model_preset")
        val IMPORTED_MODEL_PATH = stringPreferencesKey("imported_model_path")
        val HF_MIRROR_BASE_URL = stringPreferencesKey("hf_mirror_base_url")
        val HF_ACCESS_TOKEN = stringPreferencesKey("hf_access_token")
        val CUSTOM_AI_BASE_URL = stringPreferencesKey("custom_ai_base_url")
        val CUSTOM_AI_MODEL = stringPreferencesKey("custom_ai_model")
        val CUSTOM_AI_API_KEY = stringPreferencesKey("custom_ai_api_key")
        val AI_MAX_IMAGE_DIMENSION = intPreferencesKey("ai_max_image_dimension")
        val CUSTOM_ENDPOINT_WARNING_ACKED = booleanPreferencesKey("custom_endpoint_warning_acked")
    }

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            darkMode = parseEnum(prefs[Keys.DARK_MODE], DarkModePreference.SYSTEM),
            pureBlack = prefs[Keys.PURE_BLACK] ?: false,
            paletteSeed = parseEnum(prefs[Keys.PALETTE_SEED], PaletteSeed.DYNAMIC),
            paletteStyle = parseEnum(prefs[Keys.PALETTE_STYLE], PaletteStyle.TONAL_SPOT),
            customColorHex = prefs[Keys.CUSTOM_HEX] ?: "#009688",
            language = parseEnum(prefs[Keys.LANGUAGE], AppLanguage.SYSTEM),
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(3, 5),
            showVideos = prefs[Keys.SHOW_VIDEOS] ?: true,
            folderSortOrder = parseEnum(prefs[Keys.FOLDER_SORT_ORDER], FolderSortOrder.RECENT),
            hiddenBucketIds = prefs[Keys.HIDDEN_BUCKET_IDS].orEmpty(),
            pinnedBucketIds = prefs[Keys.PINNED_BUCKET_IDS].orEmpty(),
            videoLongPressSpeed = (prefs[Keys.VIDEO_LONG_PRESS_SPEED] ?: 2.0f).coerceIn(1.5f, 8.0f),
            videoSubtitleScale = (prefs[Keys.VIDEO_SUBTITLE_SCALE] ?: 1.0f).coerceIn(0.8f, 1.6f),
            aiEngineMode = parseEnum(prefs[Keys.AI_ENGINE_MODE], AiEngineMode.LOCAL_GEMMA),
            localModelPreset = parseEnum(prefs[Keys.LOCAL_MODEL_PRESET], LocalModelPreset.GEMMA_4_E2B),
            importedModelPath = prefs[Keys.IMPORTED_MODEL_PATH].orEmpty(),
            hfMirrorBaseUrl = prefs[Keys.HF_MIRROR_BASE_URL]
                ?.takeIf { it.isNotBlank() }
                ?: UserPreferences.DEFAULT_HF_MIRROR_BASE_URL,
            hfAccessToken = prefs[Keys.HF_ACCESS_TOKEN].orEmpty(),
            customAiBaseUrl = prefs[Keys.CUSTOM_AI_BASE_URL].orEmpty(),
            customAiModel = prefs[Keys.CUSTOM_AI_MODEL].orEmpty(),
            customAiApiKey = prefs[Keys.CUSTOM_AI_API_KEY].orEmpty(),
            aiMaxImageDimension = (prefs[Keys.AI_MAX_IMAGE_DIMENSION] ?: 768).coerceIn(512, 1024),
            customEndpointWarningAcked = prefs[Keys.CUSTOM_ENDPOINT_WARNING_ACKED] ?: false
        )
    }

    suspend fun setDarkMode(value: DarkModePreference) = editKey(Keys.DARK_MODE, value.name)

    suspend fun setPureBlack(value: Boolean) = editKey(Keys.PURE_BLACK, value)

    suspend fun setPaletteSeed(value: PaletteSeed) = editKey(Keys.PALETTE_SEED, value.name)

    suspend fun setPaletteStyle(value: PaletteStyle) = editKey(Keys.PALETTE_STYLE, value.name)

    suspend fun setCustomColorHex(value: String) = editKey(Keys.CUSTOM_HEX, value)

    suspend fun setLanguage(value: AppLanguage) = editKey(Keys.LANGUAGE, value.name)

    suspend fun setGridColumns(columns: Int) = editKey(Keys.GRID_COLUMNS, columns.coerceIn(3, 5))

    suspend fun setShowVideos(show: Boolean) = editKey(Keys.SHOW_VIDEOS, show)

    suspend fun setFolderSortOrder(order: FolderSortOrder) = editKey(Keys.FOLDER_SORT_ORDER, order.name)

    suspend fun toggleHiddenBucket(bucketId: String) {
        if (bucketId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_BUCKET_IDS].orEmpty().toMutableSet()
            if (!current.add(bucketId)) {
                current.remove(bucketId)
            }
            prefs[Keys.HIDDEN_BUCKET_IDS] = current
        }
    }

    suspend fun setBucketHidden(bucketId: String, hidden: Boolean) {
        if (bucketId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_BUCKET_IDS].orEmpty().toMutableSet()
            if (hidden) current.add(bucketId) else current.remove(bucketId)
            prefs[Keys.HIDDEN_BUCKET_IDS] = current
        }
    }

    suspend fun unhideAllBuckets() {
        dataStore.edit { prefs ->
            prefs[Keys.HIDDEN_BUCKET_IDS] = emptySet()
        }
    }

    suspend fun togglePinnedBucket(bucketId: String) {
        if (bucketId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_BUCKET_IDS].orEmpty().toMutableSet()
            if (!current.add(bucketId)) {
                current.remove(bucketId)
            }
            prefs[Keys.PINNED_BUCKET_IDS] = current
        }
    }

    suspend fun setBucketPinned(bucketId: String, pinned: Boolean) {
        if (bucketId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_BUCKET_IDS].orEmpty().toMutableSet()
            if (pinned) current.add(bucketId) else current.remove(bucketId)
            prefs[Keys.PINNED_BUCKET_IDS] = current
        }
    }

    suspend fun setVideoLongPressSpeed(speed: Float) =
        editKey(Keys.VIDEO_LONG_PRESS_SPEED, speed.coerceIn(1.5f, 8.0f))

    suspend fun setVideoSubtitleScale(scale: Float) =
        editKey(Keys.VIDEO_SUBTITLE_SCALE, scale.coerceIn(0.8f, 1.6f))

    suspend fun setAiEngineMode(mode: AiEngineMode) = editKey(Keys.AI_ENGINE_MODE, mode.name)

    suspend fun setLocalModelPreset(preset: LocalModelPreset) = editKey(Keys.LOCAL_MODEL_PRESET, preset.name)

    suspend fun setImportedModelPath(path: String) = editKey(Keys.IMPORTED_MODEL_PATH, path.trim())

    suspend fun setHfMirrorBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/').ifBlank { UserPreferences.DEFAULT_HF_MIRROR_BASE_URL }
        editKey(Keys.HF_MIRROR_BASE_URL, cleaned)
    }

    suspend fun setHfAccessToken(token: String) = editKey(Keys.HF_ACCESS_TOKEN, token.trim())

    suspend fun setCustomAiBaseUrl(url: String) = editKey(Keys.CUSTOM_AI_BASE_URL, url.trim())

    suspend fun setCustomAiModel(model: String) = editKey(Keys.CUSTOM_AI_MODEL, model.trim())

    suspend fun setCustomAiApiKey(apiKey: String) = editKey(Keys.CUSTOM_AI_API_KEY, apiKey.trim())

    suspend fun setCustomAiConfig(baseUrl: String, model: String, apiKey: String) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_AI_BASE_URL] = baseUrl.trim()
            prefs[Keys.CUSTOM_AI_MODEL] = model.trim()
            prefs[Keys.CUSTOM_AI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setAiMaxImageDimension(dimension: Int) =
        editKey(Keys.AI_MAX_IMAGE_DIMENSION, dimension.coerceIn(512, 1024))

    suspend fun setCustomEndpointWarningAcked(acked: Boolean) =
        editKey(Keys.CUSTOM_ENDPOINT_WARNING_ACKED, acked)

    private suspend fun <T> editKey(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
