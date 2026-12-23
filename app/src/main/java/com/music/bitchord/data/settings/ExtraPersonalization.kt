package com.music.bitchord.data.settings

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.music.bitchord.ui.theme.DesignStyle
import com.music.bitchord.ui.theme.FontZone
import com.music.bitchord.ui.theme.StyleZone
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * "Personalización extra": the photo behind the app, imported fonts and a design
 * per zone. Photos and fonts are copied into the app's own storage, so deleting
 * the original from the gallery or Downloads changes nothing.
 */
object ExtraPersonalization {

    data class Config(
        val backgroundFile: String? = null,
        val dim: Float = 0.45f,
        val fonts: Map<FontZone, String> = emptyMap(),
        val styles: Map<StyleZone, DesignStyle> = emptyMap(),
        val importedFonts: List<String> = emptyList(),
    )

    val config = MutableStateFlow(Config())

    private lateinit var prefs: SharedPreferences
    private lateinit var root: File

    private val fontDir get() = File(root, "fonts")

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val app = context.applicationContext
        root = File(app.filesDir, "extra_look").apply { mkdirs() }
        fontDir.mkdirs()
        prefs = app.getSharedPreferences("bitchord_extra_look", Context.MODE_PRIVATE)
        val fonts = listFonts()
        config.value = Config(
            backgroundFile = prefs.getString("background", null)?.takeIf { File(root, it).isFile },
            dim = prefs.getFloat("dim", 0.45f),
            fonts = FontZone.entries.mapNotNull { zone ->
                prefs.getString("font_${zone.name}", null)?.takeIf { it in fonts }?.let { zone to it }
            }.toMap(),
            styles = StyleZone.entries.mapNotNull { zone ->
                val name = prefs.getString("style_${zone.name}", null)
                DesignStyle.entries.firstOrNull { it.name == name }?.let { zone to it }
            }.toMap(),
            importedFonts = fonts,
        )
    }

    fun backgroundPath(name: String): File = File(root, name)
    fun fontPath(name: String): File = File(fontDir, name)

    private fun listFonts() = fontDir.list().orEmpty().filterNot { it.startsWith(".") }.sorted()

    /** Copies the picked photo, scaled down. False if it couldn't be read. */
    suspend fun setBackground(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(context, uri) ?: return@runCatching false
            val name = "background_${System.currentTimeMillis()}.jpg"
            File(root, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            val old = config.value.backgroundFile
            prefs.edit().putString("background", name).apply()
            config.update { it.copy(backgroundFile = name) }
            old?.let { File(root, it).delete() }
            true
        }.getOrDefault(false)
    }

    private fun decode(context: Context, uri: Uri): Bitmap? {
        val max = 2048
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > max) {
                    decoder.setTargetSize(info.size.width * max / longest, info.size.height * max / longest)
                }
            }
        }
        // Android 8: no ImageDecoder. EXIF rotation is not applied on this path.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > max) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    fun clearBackground() {
        config.value.backgroundFile?.let { File(root, it).delete() }
        prefs.edit().remove("background").apply()
        config.update { it.copy(backgroundFile = null) }
    }

    fun setDim(value: Float) {
        prefs.edit().putFloat("dim", value).apply()
        config.update { it.copy(dim = value) }
    }

    /** Imports a .ttf or .otf. False if the file isn't a font Android can open. */
    suspend fun importFont(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val temp = File(fontDir, ".import")
        runCatching {
            val shown = context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                .orEmpty()
            val extension = shown.substringAfterLast('.', "").lowercase()
            if (extension != "ttf" && extension != "otf") return@runCatching false
            context.contentResolver.openInputStream(uri)!!.use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            if (Typeface.Builder(temp).build() == null) return@runCatching false
            val base = shown.substringBeforeLast('.')
                .replace(Regex("[^\\p{L}\\p{N} _-]"), "")
                .trim()
                .ifEmpty { "fuente" }
            if (!temp.renameTo(File(fontDir, "$base.$extension"))) return@runCatching false
            config.update { it.copy(importedFonts = listFonts()) }
            true
        }.getOrDefault(false).also { temp.delete() }
    }

    /** Null puts the zone back on the app's own font. */
    fun setFont(zone: FontZone, name: String?) {
        prefs.edit().putString("font_${zone.name}", name).apply()
        config.update { it.copy(fonts = if (name == null) it.fonts - zone else it.fonts + (zone to name)) }
    }

    fun setStyle(zone: StyleZone, style: DesignStyle) {
        prefs.edit().putString("style_${zone.name}", style.name).apply()
        config.update { it.copy(styles = it.styles + (zone to style)) }
    }

    fun reset() {
        clearBackground()
        prefs.edit().clear().apply()
        config.update { Config(importedFonts = it.importedFonts) }
    }
}
