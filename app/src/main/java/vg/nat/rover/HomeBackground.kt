package vg.nat.rover

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun HomeBackground(settings: AppSettings, generation: Int, onReady: (Int) -> Unit) {
    val application = LocalContext.current.applicationContext as RoverApplication
    val palette = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = with(LocalDensity.current) { maxWidth.roundToPx() }
        val height = with(LocalDensity.current) { maxHeight.roundToPx() }
        val file = settings.backgroundOptions.image?.let(application.assets::resolve)
        val version = if (file?.isFile == true) file.lastModified() else 0L
        var image by remember(settings.backgroundType, settings.backgroundOptions, width, height, palette.background, version) {
            mutableStateOf(if (settings.backgroundType == "image") application.backgrounds.cached(
                settings.backgroundOptions, width, height, palette.background.toArgb())?.asImageBitmap() else null)
        }
        var ready by remember(settings.backgroundType, settings.backgroundOptions, width, height, palette.background, version) {
            mutableStateOf(settings.backgroundType != "image" || image != null)
        }
        LaunchedEffect(settings.backgroundType, settings.backgroundOptions, width, height, palette.background, version, generation) {
            if (!ready) {
                image = withContext(Dispatchers.IO) {
                    runCatching { application.backgrounds.load(settings.backgroundOptions, width, height, palette.background.toArgb())?.asImageBitmap() }.getOrNull()
                }
                ready = true
            }
        }
        if (ready) SideEffect { onReady(generation) }
        image?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
        val scrim = settings.backgroundOptions
        if (scrim.scrimOpacity > 0f) {
            Box(Modifier.fillMaxSize().background(Color(android.graphics.Color.parseColor(scrim.scrimColor)).copy(alpha = scrim.scrimOpacity)))
        }
    }
}
