package app.flameproject.gallery

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.flameproject.gallery.data.local.AppLanguage
import app.flameproject.gallery.data.local.DarkModePreference
import app.flameproject.gallery.data.local.SettingsRepository
import app.flameproject.gallery.ui.GalleryViewModel
import app.flameproject.gallery.ui.locale.localized
import app.flameproject.gallery.ui.screens.MainScreen
import app.flameproject.gallery.ui.theme.GalleryTheme
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private val viewModel: GalleryViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val language = runBlocking {
            runCatching { SettingsRepository(newBase).preferences.first().language }
                .getOrDefault(AppLanguage.SYSTEM)
        }
        super.attachBaseContext(newBase.localized(language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureImageLoader()
        enableEdgeToEdge()
        setContent {
            AppRoot(viewModel)
        }
    }

    private fun configureImageLoader() {
        SingletonImageLoader.setSafe { appContext ->
            ImageLoader.Builder(appContext)
                .components {
                    add(VideoFrameDecoder.Factory())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(AnimatedImageDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .crossfade(true)
                .build()
        }
    }
}

@Composable
private fun AppRoot(viewModel: GalleryViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences = uiState.prefs
    val baseContext = LocalContext.current
    val systemConfig = LocalConfiguration.current
    val view = LocalView.current

    val localizedContext = remember(preferences.language, baseContext, systemConfig) {
        val configContext = baseContext.localized(preferences.language, systemConfig)
        if (configContext === baseContext) {
            baseContext
        } else {
            LocalizedActivityContextWrapper(baseContext, configContext)
        }
    }
    val localizedConfig = remember(localizedContext, systemConfig) {
        localizedContext.resources.configuration
    }

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (preferences.darkMode) {
        DarkModePreference.SYSTEM -> systemDark
        DarkModePreference.LIGHT -> false
        DarkModePreference.DARK -> true
    }

    LaunchedEffect(darkTheme, view) {
        if (!view.isInEditMode) {
            val window = (baseContext as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext
    ) {
        GalleryTheme(
            seed = preferences.paletteSeed,
            customHex = preferences.customColorHex,
            colorStyle = preferences.paletteStyle,
            pureBlack = preferences.pureBlack,
            darkTheme = darkTheme
        ) {
            MainScreen(viewModel = viewModel)
        }
    }
}

private class LocalizedActivityContextWrapper(
    base: Context,
    private val localizedConfigContext: Context
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedConfigContext.resources
    override fun getAssets(): AssetManager = localizedConfigContext.assets
}
