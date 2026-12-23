package com.music.bitchord.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.ExtraPersonalization
import com.music.bitchord.ui.theme.DesignStyle
import com.music.bitchord.ui.theme.FontZone
import com.music.bitchord.ui.theme.StyleZone
import kotlinx.coroutines.launch

@Composable
internal fun ExtraPersonalizationPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by ExtraPersonalization.config.collectAsStateWithLifecycle()
    var fontZone by remember { mutableStateOf<FontZone?>(null) }
    var styleZone by remember { mutableStateOf<StyleZone?>(null) }
    var allStyles by remember { mutableStateOf(false) }

    fun warn(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!ExtraPersonalization.setBackground(context, uri)) warn("No se pudo abrir esa imagen")
        }
    }
    // Font MIME types differ between file managers, so everything is offered
    // and the file is checked after it is picked.
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            if (!ExtraPersonalization.importFont(context, uri)) warn("Ese archivo no es una fuente .ttf u .otf válida")
        }
    }

    SettingsGroup(header = "Fondo", topSpacing = 0.dp) {
        SettingsRow(
            title = "Elegir foto de la galería",
            subtitle = if (config.backgroundFile == null) "Fondo original" else "Foto personalizada",
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        if (config.backgroundFile != null) {
            RowDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                var dim by remember(config.dim) { mutableStateOf(config.dim) }
                Text("Atenuación del fondo", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = dim,
                    onValueChange = { dim = it },
                    onValueChangeFinished = { ExtraPersonalization.setDim(dim) },
                    valueRange = 0f..0.85f,
                )
            }
            RowDivider()
            SettingsRow(title = "Quitar foto", onClick = ExtraPersonalization::clearBackground)
        }
    }

    SettingsGroup(header = "Fuentes", footer = "Importa archivos .ttf u .otf que hayas descargado.") {
        SettingsRow(title = "Importar fuente", onClick = { fontPicker.launch(arrayOf("*/*")) })
        FontZone.entries.forEach { zone ->
            RowDivider()
            SettingsRow(
                title = zone.label,
                value = config.fonts[zone]?.substringBeforeLast('.') ?: "Original",
                onClick = { fontZone = zone },
            )
        }
    }

    SettingsGroup(header = "Diseños", footer = "El reproductor, las letras y la cola no cambian.") {
        SettingsRow(title = "Aplicar un diseño a todo", onClick = { allStyles = true })
        StyleZone.entries.forEach { zone ->
            RowDivider()
            SettingsRow(
                title = zone.label,
                value = (config.styles[zone] ?: DesignStyle.ORIGINAL).label,
                onClick = { styleZone = zone },
            )
        }
    }

    SettingsGroup {
        SettingsRow(title = "Restablecer todo", onClick = ExtraPersonalization::reset)
    }

    fontZone?.let { zone ->
        PickDialog(
            title = zone.label,
            options = listOf<String?>(null) + config.importedFonts,
            label = { it?.substringBeforeLast('.') ?: "Original" },
            onDismiss = { fontZone = null },
            onPick = { ExtraPersonalization.setFont(zone, it) },
        )
    }
    styleZone?.let { zone ->
        PickDialog(
            title = zone.label,
            options = DesignStyle.entries,
            label = { it.label },
            onDismiss = { styleZone = null },
            onPick = { ExtraPersonalization.setStyle(zone, it) },
        )
    }
    if (allStyles) {
        PickDialog(
            title = "Diseño para todo",
            options = DesignStyle.entries,
            label = { it.label },
            onDismiss = { allStyles = false },
            onPick = { style -> StyleZone.entries.forEach { ExtraPersonalization.setStyle(it, style) } },
        )
    }
}

@Composable
private fun <T> PickDialog(
    title: String,
    options: List<T>,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Text(
                        text = label(option),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onPick(option)
                                onDismiss()
                            }
                            .padding(vertical = 14.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}
