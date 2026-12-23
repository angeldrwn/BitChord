package com.music.bitchord.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.ExtraPersonalization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The app's own type scale, for what personalisation must not touch. */
private val LocalOriginalTypography = staticCompositionLocalOf<Typography?> { null }

@Composable
fun ProvideExtraLook(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember(context) { ExtraPersonalization.init(context) }
    val config by ExtraPersonalization.config.collectAsStateWithLifecycle()

    val image by produceState<ImageBitmap?>(null, config.backgroundFile) {
        value = config.backgroundFile?.let { name ->
            withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(ExtraPersonalization.backgroundPath(name).path)?.asImageBitmap()
            }
        }
    }
    val fonts = remember(config.fonts) {
        config.fonts.mapValues { (_, name) -> FontFamily(Font(ExtraPersonalization.fontPath(name))) }
    }
    val look = remember(fonts, config.styles, image, config.dim) {
        ExtraLook(fonts, config.styles, image, config.dim)
    }

    val original = MaterialTheme.typography
    val typography = fonts[FontZone.GENERAL]?.let { original.withFamily(it) } ?: original
    CompositionLocalProvider(
        LocalExtraLook provides look,
        LocalOriginalTypography provides original,
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = typography,
            content = content,
        )
    }
}

/** The player, lyrics and queue: drawn as if nothing had been personalised. */
@Composable
fun OriginalLook(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtraLook provides ExtraLook()) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = LocalOriginalTypography.current ?: MaterialTheme.typography,
            content = content,
        )
    }
}
