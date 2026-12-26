package com.music.bitchord.data.settings

import com.music.bitchord.ui.theme.ScreenEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Color
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.music.bitchord.ui.theme.FontZone
import com.music.bitchord.ui.theme.PlayerDesign
import com.music.bitchord.ui.theme.SurfaceStyle
import com.music.bitchord.ui.theme.SurfaceZone
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The listener's own wallpaper, fonts and designs. */
data class PersonalizationState(
    val wallpaper: ImageBitmap? = null,
    val wallpaperDim: Float = DEFAULT_DIM,
    /** The wallpaper's dominant colour, as ARGB. */
    val wallpaperTint: Int? = null,
    val tintApp: Boolean = true,
    /** A colour picked by hand, which wins over the wallpaper's. */
    val accent: Int? = null,
    val wallpaperBlur: Boolean = false,
    /** Everything, covers included, in shades of the one colour. */
    val monochrome: Boolean = false,
    val shelves: Boolean = false,
    val playerDesign: PlayerDesign = PlayerDesign.ORIGINAL,
    val tintCover: Boolean = true,
    val titleScale: Float = 1f,
    val effect: ScreenEffect = ScreenEffect.NONE,
    /** File names of the imported fonts. */
    val importedFonts: List<String> = emptyList(),
    val generalFont: String? = null,
    val zoneFonts: Map<FontZone, String> = emptyMap(),
    val styles: Map<SurfaceZone, SurfaceStyle> = emptyMap(),
) {
    /** The colour the app is painted with, if any. */
    val tint: Int? get() = accent ?: wallpaperTint?.takeIf { tintApp && wallpaper != null }
}

const val DEFAULT_DIM = 0.45f
private const val MAX_WALLPAPER_PX = 2048
private const val MAX_FONT_BYTES = 20L * 1024 * 1024

/**
 * Kept apart from [AppSettings]: the wallpaper and the fonts are files, copied
 * into private storage so they survive the original being moved or deleted.
 */
object PersonalizationStore {
    private const val KEY_WALLPAPER = "wallpaper"
    private const val KEY_DIM = "wallpaper_dim"
    private const val KEY_TINT = "wallpaper_tint"
    private const val KEY_GENERAL_FONT = "font_general"
    private const val KEY_ZONE_FONT = "font_"
    private const val KEY_STYLE = "style_"
    private const val KEY_ACCENT = "accent"
    private const val KEY_BLUR = "wallpaper_blur"
    private const val KEY_MONOCHROME = "monochrome"
    private const val KEY_SHELVES = "shelves"
    private const val KEY_PLAYER = "player_design"
    private const val KEY_TINT_COVER = "tint_cover"
    private const val KEY_TITLE_SCALE = "title_scale"
    private const val KEY_EFFECT = "effect"

    private lateinit var prefs: SharedPreferences
    private lateinit var root: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PersonalizationState())
    val state = _state.asStateFlow()

    private val fontDir get() = File(root, "fonts")

    fun fontFile(name: String) = File(fontDir, name)

    fun init(context: Context) {
        prefs = context.getSharedPreferences("bitchord_personalization", Context.MODE_PRIVATE)
        root = File(context.filesDir, "personalization").apply { mkdirs() }
        fontDir.mkdirs()
        val fonts = listFonts()
        _state.value = PersonalizationState(
            wallpaperDim = prefs.getFloat(KEY_DIM, DEFAULT_DIM),
            tintApp = prefs.getBoolean(KEY_TINT, true),
            accent = if (prefs.contains(KEY_ACCENT)) prefs.getInt(KEY_ACCENT, 0) else null,
            wallpaperBlur = prefs.getBoolean(KEY_BLUR, false),
            monochrome = prefs.getBoolean(KEY_MONOCHROME, false),
            shelves = prefs.getBoolean(KEY_SHELVES, false),
            playerDesign = PlayerDesign.entries.firstOrNull { it.name == prefs.getString(KEY_PLAYER, null) }
                ?: PlayerDesign.ORIGINAL,
            tintCover = prefs.getBoolean(KEY_TINT_COVER, true),
            titleScale = prefs.getFloat(KEY_TITLE_SCALE, 1f),
            effect = ScreenEffect.entries.firstOrNull { it.name == prefs.getString(KEY_EFFECT, null) } ?: ScreenEffect.NONE,
            importedFonts = fonts,
            generalFont = prefs.getString(KEY_GENERAL_FONT, null)?.takeIf { it in fonts },
            zoneFonts = FontZone.entries.mapNotNull { zone ->
                prefs.getString(KEY_ZONE_FONT + zone.name, null)?.takeIf { it in fonts }?.let { zone to it }
            }.toMap(),
            styles = SurfaceZone.entries.mapNotNull { zone ->
                val saved = prefs.getString(KEY_STYLE + zone.name, null)
                SurfaceStyle.entries.firstOrNull { it.name == saved }?.let { zone to it }
            }.toMap(),
        )
        val wallpaper = prefs.getString(KEY_WALLPAPER, null) ?: return
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { decode(File(root, wallpaper)) } ?: return@launch
            show(wallpaper, bitmap)
        }
    }

    /** Puts the saved picture on screen, blurred if that is switched on. */
    private suspend fun show(name: String, picture: ImageBitmap) {
        val blur = _state.value.wallpaperBlur
        val (shown, tint) = withContext(Dispatchers.Default) {
            val drawn = if (blur) softBlur(picture.asAndroidBitmap(), side = 480, radius = 10).asImageBitmap() else picture
            drawn to dominantColor(picture)
        }
        // Unless another picture was chosen, or this one removed, meanwhile.
        if (prefs.getString(KEY_WALLPAPER, null) == name && _state.value.wallpaperBlur == blur) {
            _state.update { it.copy(wallpaper = shown, wallpaperTint = tint) }
        }
    }

    fun setWallpaperBlur(on: Boolean) {
        prefs.edit().putBoolean(KEY_BLUR, on).apply()
        _state.update { it.copy(wallpaperBlur = on) }
        val name = prefs.getString(KEY_WALLPAPER, null) ?: return
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) { decode(File(root, name)) } ?: return@launch
            show(name, bitmap)
        }
    }

    private fun listFonts(): List<String> = fontDir.list()?.sorted().orEmpty()

    /** Copies the picked picture in. False if it could not be read. */
    suspend fun setWallpaper(context: Context, uri: Uri): Boolean {
        val name = "wallpaper-${System.currentTimeMillis()}"
        val file = File(root, name)
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
                decode(file)
            }.getOrNull()
        }
        if (bitmap == null) {
            file.delete()
            return false
        }
        val old = prefs.getString(KEY_WALLPAPER, null)
        prefs.edit().putString(KEY_WALLPAPER, name).apply()
        old?.let { File(root, it).delete() }
        show(name, bitmap)
        return true
    }

    fun clearWallpaper() {
        prefs.getString(KEY_WALLPAPER, null)?.let { File(root, it).delete() }
        prefs.edit().remove(KEY_WALLPAPER).apply()
        _state.update { it.copy(wallpaper = null, wallpaperTint = null) }
    }

    fun setTintApp(on: Boolean) {
        prefs.edit().putBoolean(KEY_TINT, on).apply()
        _state.update { it.copy(tintApp = on) }
    }

    /**
     * The colour that covers most of the picture, counting vivid pixels for
     * more than washed out ones. A picture with no colour to speak of gives its
     * average grey.
     */
    private fun dominantColor(image: ImageBitmap): Int {
        val small = Bitmap.createScaledBitmap(image.asAndroidBitmap(), 64, 64, true)
        val pixels = IntArray(64 * 64)
        small.getPixels(pixels, 0, 64, 0, 0, 64, 64)
        val bins = 24
        val weight = FloatArray(bins)
        val red = FloatArray(bins)
        val green = FloatArray(bins)
        val blue = FloatArray(bins)
        val hsv = FloatArray(3)
        var allRed = 0L
        var allGreen = 0L
        var allBlue = 0L
        for (pixel in pixels) {
            allRed += Color.red(pixel)
            allGreen += Color.green(pixel)
            allBlue += Color.blue(pixel)
            Color.colorToHSV(pixel, hsv)
            if (hsv[1] < 0.18f || hsv[2] < 0.15f) continue
            val bin = (hsv[0] / 360f * bins).toInt().coerceIn(0, bins - 1)
            val w = hsv[1] * hsv[2]
            weight[bin] += w
            red[bin] += Color.red(pixel) * w
            green[bin] += Color.green(pixel) * w
            blue[bin] += Color.blue(pixel) * w
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: 0
        if (weight[best] < pixels.size * 0.01f) {
            val grey = ((allRed + allGreen + allBlue) / (3L * pixels.size)).toInt()
            return Color.rgb(grey, grey, grey)
        }
        return Color.rgb(
            (red[best] / weight[best]).toInt(),
            (green[best] / weight[best]).toInt(),
            (blue[best] / weight[best]).toInt(),
        )
    }

    fun setDim(dim: Float) {
        prefs.edit().putFloat(KEY_DIM, dim).apply()
        _state.update { it.copy(wallpaperDim = dim) }
    }

    /** Copies a .ttf or .otf in. False if Android cannot use the file as a font. */
    suspend fun importFont(context: Context, uri: Uri): Boolean {
        val imported = withContext(Dispatchers.IO) {
            val temp = File(root, "font.tmp")
            runCatching {
                val shown = context.contentResolver
                    .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
                    .orEmpty()
                val name = File(shown).name
                require(name.endsWith(".ttf", true) || name.endsWith(".otf", true))
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                require(temp.length() <= MAX_FONT_BYTES && isFont(temp))
                temp.copyTo(fontFile(name), overwrite = true)
                true
            }.getOrDefault(false).also { temp.delete() }
        }
        if (imported) _state.update { it.copy(importedFonts = listFonts()) }
        return imported
    }

    // Both checks: the builder alone can fall back to the system face silently.
    private fun isFont(file: File): Boolean {
        val magic = ByteArray(4)
        file.inputStream().use { if (it.read(magic) != 4) return false }
        val tag = String(magic, Charsets.ISO_8859_1)
        val known = tag == "OTTO" || tag == "true" || tag == "ttcf" || tag == "\u0000\u0001\u0000\u0000"
        return known && runCatching { Typeface.createFromFile(file) }.isSuccess
    }

    fun deleteFont(name: String) {
        if (_state.value.generalFont == name) setGeneralFont(null)
        _state.value.zoneFonts.filterValues { it == name }.keys.forEach { setZoneFont(it, null) }
        fontFile(name).delete()
        _state.update { it.copy(importedFonts = listFonts()) }
    }

    fun setGeneralFont(name: String?) {
        prefs.edit().putString(KEY_GENERAL_FONT, name).apply()
        _state.update { it.copy(generalFont = name) }
    }

    fun setZoneFont(zone: FontZone, name: String?) {
        prefs.edit().putString(KEY_ZONE_FONT + zone.name, name).apply()
        _state.update {
            it.copy(zoneFonts = if (name == null) it.zoneFonts - zone else it.zoneFonts + (zone to name))
        }
    }

    fun setStyle(zone: SurfaceZone, style: SurfaceStyle) {
        prefs.edit().putString(KEY_STYLE + zone.name, style.name).apply()
        _state.update { it.copy(styles = it.styles + (zone to style)) }
    }

    fun setAccent(color: Int?) {
        prefs.edit().apply { if (color == null) remove(KEY_ACCENT) else putInt(KEY_ACCENT, color) }.apply()
        _state.update { it.copy(accent = color) }
    }

    fun setMonochrome(on: Boolean) {
        prefs.edit().putBoolean(KEY_MONOCHROME, on).apply()
        _state.update { it.copy(monochrome = on) }
    }

    fun setShelves(on: Boolean) {
        prefs.edit().putBoolean(KEY_SHELVES, on).apply()
        _state.update { it.copy(shelves = on) }
    }

    fun setPlayerDesign(design: PlayerDesign) {
        prefs.edit().putString(KEY_PLAYER, design.name).apply()
        _state.update { it.copy(playerDesign = design) }
    }

    fun setTintCover(on: Boolean) {
        prefs.edit().putBoolean(KEY_TINT_COVER, on).apply()
        _state.update { it.copy(tintCover = on) }
    }

    fun setTitleScale(scale: Float) {
        prefs.edit().putFloat(KEY_TITLE_SCALE, scale).apply()
        _state.update { it.copy(titleScale = scale) }
    }

    fun setEffect(effect: ScreenEffect) {
        prefs.edit().putString(KEY_EFFECT, effect.name).apply()
        _state.update { it.copy(effect = effect) }
    }

    /** A ready-made look in one tap. The photo and the fonts stay as they are. */
    fun apply(preset: ThemePreset) {
        SurfaceZone.entries.forEach { setStyle(it, preset.style) }
        setPlayerDesign(preset.player)
        setAccent(preset.accent)
        setShelves(preset.shelves)
        setMonochrome(preset.monochrome)
    }

    /** Back to the app as it came. Imported fonts stay in the list. */
    fun resetAll() {
        apply(ThemePreset.NONE)
        clearWallpaper()
        setWallpaperBlur(false)
        setTintApp(true)
        setTintCover(true)
        setTitleScale(1f)
        setEffect(ScreenEffect.NONE)
        setDim(DEFAULT_DIM)
        setGeneralFont(null)
        FontZone.entries.forEach { setZoneFont(it, null) }
    }

    internal fun decode(file: File): ImageBitmap? = runCatching {
        val bitmap: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder turns the picture the way the camera meant it.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val longest = maxOf(info.size.width, info.size.height)
                var sample = 1
                while (longest / sample > MAX_WALLPAPER_PX) sample *= 2
                decoder.setTargetSampleSize(sample)
                // The pixels are read for the dominant colour and for stories.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_WALLPAPER_PX) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })!!
        }
        bitmap.asImageBitmap()
    }.getOrNull()
}

/** The ready-made looks. */
enum class ThemePreset(
    val style: SurfaceStyle,
    val player: PlayerDesign,
    val accent: Int?,
    val shelves: Boolean = false,
    val monochrome: Boolean = false,
) {
    NONE(SurfaceStyle.ORIGINAL, PlayerDesign.ORIGINAL, null),
    PROFILE(SurfaceStyle.SHELF, PlayerDesign.POLAROID, 0xFF9B1B22.toInt(), shelves = true, monochrome = true),
    GOTHIC(SurfaceStyle.GOTHIC, PlayerDesign.ARCH, 0xFF7A0C18.toInt()),
    AERO(SurfaceStyle.FRUTIGER_AERO, PlayerDesign.CD, 0xFF1E9BE0.toInt()),
    Y2K(SurfaceStyle.Y2K_PINK, PlayerDesign.HEART, 0xFFFF4FB0.toInt()),
    LEOPARD(SurfaceStyle.LEOPARD, PlayerDesign.HEART, 0xFFD9337F.toInt()),
    NEON(SurfaceStyle.NEON, PlayerDesign.CD, 0xFF8A2BE2.toInt()),
    VINYL(SurfaceStyle.SUNSET, PlayerDesign.VINYL, 0xFFD9682B.toInt()),
    CASSETTE(SurfaceStyle.CHROME, PlayerDesign.CASSETTE, 0xFF6C7A99.toInt()),
    RETRO_PC(SurfaceStyle.RETRO_PC, PlayerDesign.RETRO_WINDOW, 0xFF00807F.toInt()),
    COQUETTE(SurfaceStyle.COQUETTE, PlayerDesign.POLAROID, 0xFFE58BA9.toInt()),
    HOLO(SurfaceStyle.HOLOGRAPHIC, PlayerDesign.CD, 0xFF9B8CFF.toInt()),
    SIGIL(SurfaceStyle.SIGIL, PlayerDesign.SIGIL, 0xFF6B4A7D.toInt(), monochrome = true),
}
