package com.music.bitchord.ui.screens

import com.music.bitchord.ui.theme.ScreenEffect
import com.music.bitchord.ui.theme.PlayerDesign
import com.music.bitchord.data.settings.ThemePreset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.Slider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import com.music.bitchord.ui.components.IosSwitch
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.PersonalizationStore
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.theme.FontZone
import com.music.bitchord.ui.theme.SurfaceStyle
import com.music.bitchord.ui.theme.SurfaceZone
import com.music.bitchord.ui.theme.fontFamilyOf
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private class Choice(val label: String, val selected: Boolean, val font: FontFamily? = null, val pick: () -> Unit)

/** The "Extra personalization" page. */
@Composable
internal fun PersonalizationSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by PersonalizationStore.state.collectAsStateWithLifecycle()
    // What the open dialog is choosing for; null while closed.
    var fontTarget by remember { mutableStateOf<Target?>(null) }
    var styleTarget by remember { mutableStateOf<SurfaceZone?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var styleAll by remember { mutableStateOf(false) }
    var choosingPreset by remember { mutableStateOf(false) }
    var choosingPlayer by remember { mutableStateOf(false) }
    var choosingColor by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var choosingEffect by remember { mutableStateOf(false) }

    fun toast(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!PersonalizationStore.setWallpaper(context, uri)) toast(R.string.personalization_photo_error)
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            if (!PersonalizationStore.importFont(context, uri)) toast(R.string.personalization_font_error)
        }
    }

    SettingsGroup(footer = stringResource(R.string.personalization_presets_footer)) {
        SettingsRow(
            icon = SfIcons.Appearance,
            title = stringResource(R.string.personalization_presets),
            onClick = { choosingPreset = true },
        )
    }

    SettingsGroup(header = stringResource(R.string.personalization_background)) {
        SettingsRow(
            icon = SfIcons.Appearance,
            title = stringResource(R.string.personalization_choose_photo),
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        if (state.wallpaper != null) {
            RowDivider()
            SliderRow(
                icon = SfIcons.Appearance,
                title = stringResource(R.string.personalization_dim),
                value = "${(state.wallpaperDim * 100).roundToInt()} %",
                sliderValue = state.wallpaperDim,
                onSliderValue = PersonalizationStore::setDim,
                valueRange = 0f..0.85f,
                steps = 0,
            )
            RowDivider()
            SettingsRow(
                title = stringResource(R.string.personalization_blur),
                trailing = {
                    IosSwitch(checked = state.wallpaperBlur, onCheckedChange = PersonalizationStore::setWallpaperBlur)
                },
                onClick = { PersonalizationStore.setWallpaperBlur(!state.wallpaperBlur) },
            )
            RowDivider()
            SettingsRow(
                title = stringResource(R.string.personalization_tint),
                subtitle = stringResource(R.string.personalization_tint_subtitle),
                trailing = {
                    IosSwitch(checked = state.tintApp, onCheckedChange = PersonalizationStore::setTintApp)
                },
                onClick = { PersonalizationStore.setTintApp(!state.tintApp) },
            )
            RowDivider()
            SettingsRow(
                title = stringResource(R.string.personalization_remove_photo),
                onClick = PersonalizationStore::clearWallpaper,
            )
        }
    }

    SettingsGroup(
        header = stringResource(R.string.personalization_color),
        footer = stringResource(R.string.personalization_mono_footer),
    ) {
        SettingsRow(
            title = stringResource(R.string.personalization_accent),
            value = stringResource(
                if (state.accent == null) R.string.personalization_accent_auto else R.string.personalization_accent_own,
            ),
            onClick = { choosingColor = true },
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.personalization_mono),
            trailing = {
                IosSwitch(checked = state.monochrome, onCheckedChange = PersonalizationStore::setMonochrome)
            },
            onClick = { PersonalizationStore.setMonochrome(!state.monochrome) },
        )
    }

    SettingsGroup(header = stringResource(R.string.personalization_player)) {
        SettingsRow(
            title = stringResource(R.string.personalization_player_design),
            value = stringResource(state.playerDesign.label),
            onClick = { choosingPlayer = true },
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.personalization_tint_cover),
            trailing = {
                IosSwitch(checked = state.tintCover, onCheckedChange = PersonalizationStore::setTintCover)
            },
            onClick = { PersonalizationStore.setTintCover(!state.tintCover) },
        )
        RowDivider()
        SliderRow(
            icon = SfIcons.Appearance,
            title = stringResource(R.string.personalization_title_size),
            value = "${(state.titleScale * 100).roundToInt()} %",
            sliderValue = state.titleScale,
            onSliderValue = PersonalizationStore::setTitleScale,
            valueRange = 0.8f..2f,
            steps = 0,
        )
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.personalization_effect),
            value = stringResource(state.effect.label),
            onClick = { choosingEffect = true },
        )
    }

    SettingsGroup(
        header = stringResource(R.string.personalization_fonts),
        footer = stringResource(R.string.personalization_fonts_footer),
    ) {
        SettingsRow(
            icon = SfIcons.Download,
            title = stringResource(R.string.personalization_import_font),
            onClick = { fontPicker.launch(arrayOf("*/*")) },
        )
        Target.all.forEach { target ->
            RowDivider()
            val current = if (target.zone == null) state.generalFont else state.zoneFonts[target.zone]
            SettingsRow(
                title = stringResource(target.label),
                value = current?.substringBeforeLast('.') ?: stringResource(
                    if (target.zone == null) R.string.personalization_original else R.string.personalization_as_general,
                ),
                onClick = { fontTarget = target },
            )
        }
        if (state.importedFonts.isNotEmpty()) {
            RowDivider()
            SettingsRow(title = stringResource(R.string.personalization_delete_font), onClick = { deleting = true })
        }
    }

    SettingsGroup(
        header = stringResource(R.string.personalization_designs),
        footer = stringResource(R.string.personalization_designs_footer),
    ) {
        SettingsRow(
            title = stringResource(R.string.personalization_style_all),
            onClick = { styleAll = true },
        )
        SurfaceZone.entries.forEach { zone ->
            RowDivider()
            SettingsRow(
                title = stringResource(zone.label),
                value = stringResource((state.styles[zone] ?: SurfaceStyle.ORIGINAL).label),
                onClick = { styleTarget = zone },
            )
        }
        RowDivider()
        SettingsRow(
            title = stringResource(R.string.personalization_shelves),
            trailing = {
                IosSwitch(checked = state.shelves, onCheckedChange = PersonalizationStore::setShelves)
            },
            onClick = { PersonalizationStore.setShelves(!state.shelves) },
        )
    }

    SettingsGroup {
        SettingsRow(title = stringResource(R.string.personalization_reset), onClick = { resetting = true })
    }

    if (choosingPreset) {
        ChoiceDialog(
            title = stringResource(R.string.personalization_presets),
            choices = ThemePreset.entries.map { preset ->
                Choice(stringResource(preset.label), false) { PersonalizationStore.apply(preset) }
            },
            onDismiss = { choosingPreset = false },
        )
    }
    if (choosingPlayer) {
        ChoiceDialog(
            title = stringResource(R.string.personalization_player_design),
            choices = PlayerDesign.entries.map { design ->
                Choice(stringResource(design.label), state.playerDesign == design) {
                    PersonalizationStore.setPlayerDesign(design)
                }
            },
            onDismiss = { choosingPlayer = false },
        )
    }
    if (choosingEffect) {
        ChoiceDialog(
            title = stringResource(R.string.personalization_effect),
            choices = ScreenEffect.entries.map { effect ->
                Choice(stringResource(effect.label), state.effect == effect) { PersonalizationStore.setEffect(effect) }
            },
            onDismiss = { choosingEffect = false },
        )
    }
    if (choosingColor) {
        ColorDialog(current = state.accent, onDismiss = { choosingColor = false })
    }
    if (resetting) {
        AlertDialog(
            onDismissRequest = { resetting = false },
            text = { Text(stringResource(R.string.personalization_reset_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    PersonalizationStore.resetAll()
                    resetting = false
                }) { Text(stringResource(R.string.personalization_reset)) }
            },
            dismissButton = { TextButton(onClick = { resetting = false }) { Text(stringResource(R.string.close)) } },
        )
    }

    fontTarget?.let { target ->
        val zone = target.zone
        val current = if (zone == null) state.generalFont else state.zoneFonts[zone]
        fun pick(name: String?) {
            if (zone == null) PersonalizationStore.setGeneralFont(name)
            else PersonalizationStore.setZoneFont(zone, name)
        }
        val none = stringResource(
            if (zone == null) R.string.personalization_original else R.string.personalization_as_general,
        )
        ChoiceDialog(
            title = stringResource(target.label),
            choices = listOf(Choice(none, current == null) { pick(null) }) +
                state.importedFonts.map { name ->
                    Choice(name.substringBeforeLast('.'), current == name, fontFamilyOf(name)) { pick(name) }
                },
            onDismiss = { fontTarget = null },
        )
    }
    styleTarget?.let { zone ->
        ChoiceDialog(
            title = stringResource(zone.label),
            choices = SurfaceStyle.entries.map { style ->
                Choice(stringResource(style.label), (state.styles[zone] ?: SurfaceStyle.ORIGINAL) == style) {
                    PersonalizationStore.setStyle(zone, style)
                }
            },
            onDismiss = { styleTarget = null },
        )
    }
    if (styleAll) {
        ChoiceDialog(
            title = stringResource(R.string.personalization_style_all),
            choices = SurfaceStyle.entries.map { style ->
                Choice(stringResource(style.label), false) {
                    SurfaceZone.entries.forEach { PersonalizationStore.setStyle(it, style) }
                }
            },
            onDismiss = { styleAll = false },
        )
    }
    if (deleting) {
        ChoiceDialog(
            title = stringResource(R.string.personalization_delete_font),
            choices = state.importedFonts.map { name ->
                Choice(name, false) { PersonalizationStore.deleteFont(name) }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun ChoiceDialog(title: String, choices: List<Choice>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                choices.forEach { choice ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                choice.pick()
                                onDismiss()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice.selected, onClick = null)
                        Text(
                            text = choice.label,
                            fontFamily = choice.font,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** A colour by hue and strength, or back to the photo's own. */
@Composable
private fun ColorDialog(current: Int?, onDismiss: () -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(current ?: 0xFFB3262E.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    val picked = Color.hsv(hue, saturation, 0.8f)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.personalization_accent)) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(picked))
                Text(stringResource(R.string.personalization_hue), Modifier.padding(top = 16.dp))
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f % 360f, 0.9f, 0.9f) })),
                )
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..359f)
                Text(stringResource(R.string.personalization_saturation))
                Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..1f)
                TextButton(onClick = {
                    PersonalizationStore.setAccent(null)
                    onDismiss()
                }) { Text(stringResource(R.string.personalization_accent_auto)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                PersonalizationStore.setAccent(picked.toArgb())
                onDismiss()
            }) { Text(stringResource(R.string.story_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

private val PlayerDesign.label: Int
    get() = when (this) {
        PlayerDesign.ORIGINAL -> R.string.personalization_original
        PlayerDesign.VINYL -> R.string.personalization_player_vinyl
        PlayerDesign.CD -> R.string.personalization_player_cd
        PlayerDesign.CASSETTE -> R.string.personalization_player_cassette
        PlayerDesign.POLAROID -> R.string.story_card_polaroid
        PlayerDesign.RETRO_WINDOW -> R.string.personalization_style_retro
        PlayerDesign.ARCH -> R.string.personalization_player_arch
        PlayerDesign.HEART -> R.string.personalization_player_heart
        PlayerDesign.SIGIL -> R.string.personalization_style_sigil
    }

private val ScreenEffect.label: Int
    get() = when (this) {
        ScreenEffect.NONE -> R.string.personalization_effect_none
        ScreenEffect.SPARKLES -> R.string.personalization_effect_sparkles
        ScreenEffect.HEARTS -> R.string.personalization_effect_hearts
        ScreenEffect.SNOW -> R.string.personalization_effect_snow
    }

private val ThemePreset.label: Int
    get() = when (this) {
        ThemePreset.NONE -> R.string.personalization_original
        ThemePreset.PROFILE -> R.string.personalization_style_shelf
        ThemePreset.GOTHIC -> R.string.personalization_style_gothic
        ThemePreset.AERO -> R.string.personalization_style_aero
        ThemePreset.Y2K -> R.string.personalization_style_y2k
        ThemePreset.LEOPARD -> R.string.personalization_style_leopard
        ThemePreset.NEON -> R.string.personalization_style_neon
        ThemePreset.VINYL -> R.string.personalization_player_vinyl
        ThemePreset.CASSETTE -> R.string.personalization_player_cassette
        ThemePreset.RETRO_PC -> R.string.personalization_style_retro
        ThemePreset.COQUETTE -> R.string.personalization_style_coquette
        ThemePreset.HOLO -> R.string.personalization_style_holo
        ThemePreset.SIGIL -> R.string.personalization_style_sigil
    }

/** A font slot: a null [zone] is the whole app. */
private class Target(val zone: FontZone?, val label: Int) {
    companion object {
        val all = listOf(Target(null, R.string.personalization_font_general)) + FontZone.entries.map { zone ->
            Target(
                zone,
                when (zone) {
                    FontZone.SCREEN_TITLES -> R.string.personalization_font_screen_titles
                    FontZone.SECTION_HEADINGS -> R.string.personalization_font_headings
                    FontZone.PLAYLIST_NAMES -> R.string.personalization_font_playlists
                    FontZone.SONG_TITLES -> R.string.personalization_font_songs
                    FontZone.NAV_LABELS -> R.string.personalization_font_nav
                    FontZone.NOW_PLAYING -> R.string.personalization_font_now_playing
                    FontZone.LYRICS -> R.string.personalization_font_lyrics
                },
            )
        }
    }
}

private val SurfaceZone.label: Int
    get() = when (this) {
        SurfaceZone.CARDS -> R.string.personalization_zone_cards
        SurfaceZone.ROWS -> R.string.personalization_zone_rows
        SurfaceZone.CHIPS -> R.string.personalization_zone_chips
        SurfaceZone.NAV_BAR -> R.string.personalization_zone_nav
    }

private val SurfaceStyle.label: Int
    get() = when (this) {
        SurfaceStyle.ORIGINAL -> R.string.personalization_original
        SurfaceStyle.SHELF -> R.string.personalization_style_shelf
        SurfaceStyle.GOTHIC -> R.string.personalization_style_gothic
        SurfaceStyle.FRUTIGER_AERO -> R.string.personalization_style_aero
        SurfaceStyle.GLASS -> R.string.personalization_style_glass
        SurfaceStyle.Y2K_PINK -> R.string.personalization_style_y2k
        SurfaceStyle.NEON -> R.string.personalization_style_neon
        SurfaceStyle.HOLOGRAPHIC -> R.string.personalization_style_holo
        SurfaceStyle.CHROME -> R.string.personalization_style_chrome
        SurfaceStyle.RETRO_PC -> R.string.personalization_style_retro
        SurfaceStyle.COQUETTE -> R.string.personalization_style_coquette
        SurfaceStyle.LEOPARD -> R.string.personalization_style_leopard
        SurfaceStyle.SUNSET -> R.string.personalization_style_sunset
        SurfaceStyle.SIGIL -> R.string.personalization_style_sigil
    }
