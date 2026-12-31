package app.flameproject.gallery.data.local

enum class DarkModePreference {
    SYSTEM,
    LIGHT,
    DARK
}

enum class PaletteSeed {
    DYNAMIC,
    LAVENDER,
    MINT,
    MATCHA,
    MARIGOLD,
    ROSE,
    OCEAN,
    CUSTOM
}

enum class PaletteStyle {
    TONAL_SPOT,
    FIDELITY,
    EXPRESSIVE,
    VIBRANT
}

enum class AppLanguage(val code: String) {
    SYSTEM(""),
    EN("en"),
    ZH_HANS("zh-Hans"),
    ZH_HANT("zh-Hant"),
    JA("ja"),
    KO("ko"),
    RU("ru"),
    ES("es")
}

enum class FolderSortOrder {
    RECENT,
    NAME,
    COUNT
}

enum class AiEngineMode {
    LOCAL_GEMMA,
    CUSTOM_ENDPOINT
}

enum class LocalModelPreset {
    GEMMA_4_E2B,
    GEMMA_4_E4B,
    CUSTOM_IMPORTED
}

data class UserPreferences(
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    val pureBlack: Boolean = false,
    val paletteSeed: PaletteSeed = PaletteSeed.DYNAMIC,
    val paletteStyle: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val customColorHex: String = "#009688",
    val language: AppLanguage = AppLanguage.SYSTEM,
    val gridColumns: Int = 3,
    val showVideos: Boolean = true,
    val folderSortOrder: FolderSortOrder = FolderSortOrder.RECENT,
    val hiddenBucketIds: Set<String> = emptySet(),
    val pinnedBucketIds: Set<String> = emptySet(),
    val videoLongPressSpeed: Float = 2.0f,
    val videoSubtitleScale: Float = 1.0f,
    val aiEngineMode: AiEngineMode = AiEngineMode.LOCAL_GEMMA,
    val localModelPreset: LocalModelPreset = LocalModelPreset.GEMMA_4_E2B,
    val importedModelPath: String = "",
    val hfMirrorBaseUrl: String = DEFAULT_HF_MIRROR_BASE_URL,
    val hfAccessToken: String = "",
    val customAiBaseUrl: String = "",
    val customAiModel: String = "",
    val customAiApiKey: String = "",
    val aiMaxImageDimension: Int = 768,
    val customEndpointWarningAcked: Boolean = false
) {
    companion object {
        const val DEFAULT_HF_MIRROR_BASE_URL = "https://huggingface.co"
        val SUPPORTED_GRID_COLUMNS = listOf(3, 4, 5)
        val SUPPORTED_VIDEO_SPEEDS = listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f, 5.0f, 6.0f, 8.0f)
        val SUPPORTED_AI_IMAGE_DIMENSIONS = listOf(512, 768, 1024)
    }
}
