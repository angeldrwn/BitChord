
package com.music.bitchord.ui.player.stories

import androidx.compose.ui.draw.clip

import androidx.compose.ui.draw.rotate

import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign

@Composable
fun StoryEditor(
    state: StoryEditorState,
    onStateChange: (StoryEditorState) -> Unit,
    artworkUrl: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onStateChange(
                state.copy(
                    backgroundType = StoryBackgroundType.IMAGE,
                    backgroundImageUri = it.toString()
                )
            )
        }
    }

    val stickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val sticker = StorySticker(
                id = java.util.UUID.randomUUID().toString(),
                uri = it.toString()
            )
            onStateChange(state.copy(stickers = state.stickers + sticker))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Story Studio",
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = "Personaliza tu historia musical",
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            text = "Vista previa",
            style = MaterialTheme.typography.titleMedium
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    brush = if (state.backgroundType == StoryBackgroundType.GRADIENT) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(state.gradientStart),
                                Color(state.gradientEnd)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(state.backgroundColor),
                                Color(state.backgroundColor)
                            )
                        )
                    },
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            if (state.backgroundType == StoryBackgroundType.ALBUM_ART &&
                artworkUrl != null
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = "Portada del álbum",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (state.backgroundType == StoryBackgroundType.IMAGE &&
                state.backgroundImageUri != null
            ) {
                AsyncImage(
                    model = state.backgroundImageUri,
                    contentDescription = "Fondo personalizado",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            state.stickers.forEach { sticker ->
                AsyncImage(
                    model = sticker.uri,
                    contentDescription = "Sticker",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset(
                            x = maxWidth * sticker.x - 40.dp * sticker.scale,
                            y = maxHeight * sticker.y - 40.dp * sticker.scale
                        )
                        .size(80.dp * sticker.scale)
                        .rotate(sticker.rotation)
                )
            }

            Text(
                modifier = Modifier.fillMaxWidth(),
                text = "Tu música,\ntu historia.",
                color = Color(state.textColor),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = when (state.font) {
                        StoryFont.DEFAULT -> FontFamily.Default
                        StoryFont.SERIF -> FontFamily.Serif
                        StoryFont.SANS_SERIF -> FontFamily.SansSerif
                        StoryFont.MONOSPACE -> FontFamily.Monospace
                    },
                    fontSize = state.textSize.sp,
                    textAlign = when (state.textAlignment) {
                        StoryTextAlignment.LEFT -> TextAlign.Start
                        StoryTextAlignment.CENTER -> TextAlign.Center
                        StoryTextAlignment.RIGHT -> TextAlign.End
                    }
                )
            )
        }

        Text("Stickers PNG", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { stickerPicker.launch("image/png") }) {
            Text("＋ Añadir sticker PNG")
        }
        state.stickers.forEach { sticker ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sticker ${sticker.id.take(8)}", style = MaterialTheme.typography.titleSmall)

                Text("Posición horizontal: ${(sticker.x * 100).toInt()}%")
                Slider(
                    value = sticker.x,
                    onValueChange = { value ->
                        onStateChange(state.copy(stickers = state.stickers.map {
                            if (it.id == sticker.id) it.copy(x = value) else it
                        }))
                    },
                    valueRange = 0f..1f
                )

                Text("Posición vertical: ${(sticker.y * 100).toInt()}%")
                Slider(
                    value = sticker.y,
                    onValueChange = { value ->
                        onStateChange(state.copy(stickers = state.stickers.map {
                            if (it.id == sticker.id) it.copy(y = value) else it
                        }))
                    },
                    valueRange = 0f..1f
                )

                Text("Tamaño: ${(sticker.scale * 100).toInt()}%")
                Slider(
                    value = sticker.scale,
                    onValueChange = { value ->
                        onStateChange(state.copy(stickers = state.stickers.map {
                            if (it.id == sticker.id) it.copy(scale = value) else it
                        }))
                    },
                    valueRange = 0.25f..3f
                )

                Text("Rotación: ${sticker.rotation.toInt()}°")
                Slider(
                    value = sticker.rotation,
                    onValueChange = { value ->
                        onStateChange(state.copy(stickers = state.stickers.map {
                            if (it.id == sticker.id) it.copy(rotation = value) else it
                        }))
                    },
                    valueRange = -180f..180f
                )

                TextButton(onClick = {
                    onStateChange(state.copy(stickers = state.stickers.filterNot {
                        it.id == sticker.id
                    }))
                }) {
                    Text("Eliminar sticker")
                }
            }
        }

        Text(
            text = "Tipografía",
            style = MaterialTheme.typography.titleMedium
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StoryFont.values().forEach { font ->
                FilterChip(
                    selected = state.font == font,
                    onClick = { onStateChange(state.copy(font = font)) },
                    label = { Text(font.name) }
                )
            }
        }

        Text(
            text = "Tamaño del texto: ${state.textSize.toInt()}",
            style = MaterialTheme.typography.bodyMedium
        )

        Slider(
            value = state.textSize,
            onValueChange = {
                onStateChange(state.copy(textSize = it))
            },
            valueRange = 18f..56f
        )

        Text("Color del texto", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                0xFFFFFFFF,
                0xFFFFC1D9,
                0xFFFF5555,
                0xFFBFA2FF,
                0xFF80DEEA
            ).forEach { color ->
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(50),
                    color = Color(color),
                    onClick = { onStateChange(state.copy(textColor = color)) }
                ) {}
            }
        }

        Text("Alineación", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StoryTextAlignment.values().forEach { alignment ->
                FilterChip(
                    selected = state.textAlignment == alignment,
                    onClick = {
                        onStateChange(state.copy(textAlignment = alignment))
                    },
                    label = { Text(alignment.name) }
                )
            }
        }

        if (state.backgroundType == StoryBackgroundType.SOLID) {
            Text("Color del fondo", style = MaterialTheme.typography.titleMedium)

            val solidColors = listOf(
                0xFF09070D, 0xFF241332, 0xFF581525,
                0xFF172B4D, 0xFF145342, 0xFF8A315D,
                0xFF202020, 0xFFEEE5D5
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                solidColors.forEach { color ->
                    Surface(
                        modifier = Modifier
                            .size(34.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(color),
                        onClick = {
                            onStateChange(state.copy(backgroundColor = color))
                        }
                    ) {}
                }
            }
        }

        Text("Imagen personalizada", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { backgroundPicker.launch("image/*") }) {
            Text("Elegir imagen de fondo")
        }

        Text(
            text = "Fondos",
            style = MaterialTheme.typography.titleMedium
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Degradado" to StoryBackgroundType.GRADIENT,
                "Sólido" to StoryBackgroundType.SOLID,
                "Imagen" to StoryBackgroundType.IMAGE,
                "Álbum" to StoryBackgroundType.ALBUM_ART
            ).forEach { (label, type) ->
                FilterChip(
                    selected = state.backgroundType == type,
                    onClick = {
                        onStateChange(state.copy(backgroundType = type))
                    },
                    label = { Text(label) }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StoryPalettes.presets.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { palette ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(palette.startColor),
                            onClick = {
                                onStateChange(
                                    state.copy(
                                        backgroundType = StoryBackgroundType.GRADIENT,
                                        gradientStart = palette.startColor,
                                        gradientEnd = palette.endColor
                                    )
                                )
                            }
                        ) {}
                    }
                }
            }
        }
    }
}
