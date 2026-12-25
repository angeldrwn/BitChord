package com.music.bitchord.ui.story

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.PersonalizationStore
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.loadBitmap
import com.music.bitchord.ui.replay.saveToGallery
import com.music.bitchord.ui.replay.sendIntent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which song the story studio is open for. */
object StoryStudio {
    private val _song = MutableStateFlow<Song?>(null)
    val song = _song.asStateFlow()

    fun open(song: Song) {
        _song.value = song
    }

    fun close() {
        _song.value = null
    }
}

@Composable
fun StoryStudioHost() {
    val song by StoryStudio.song.collectAsStateWithLifecycle()
    val current = song ?: return
    Dialog(
        onDismissRequest = StoryStudio::close,
        // A back press closes it; a stray tap must not throw the design away.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        key(current.videoId) { Studio(current) }
    }
}

private enum class Tab(val label: Int) {
    BACKGROUND(R.string.story_tab_background),
    SONG(R.string.story_tab_song),
    TEXT(R.string.story_tab_text),
    STICKERS(R.string.story_tab_stickers),
}

private val Gradients = listOf(
    0xFF241332 to 0xFF09070D,
    0xFF681B32 to 0xFF160811,
    0xFF9B466C to 0xFF32172F,
    0xFF174A63 to 0xFF091B2D,
    0xFF17634D to 0xFF071D19,
    0xFFFF8A65 to 0xFF6A1B9A,
    0xFF64B5F6 to 0xFF81C784,
    0xFF343434 to 0xFF080808,
).map { (top, bottom) -> top.toInt() to bottom.toInt() }

private val Inks = listOf(
    0xFFFFFFFF, 0xFF111111, 0xFFFFC1D9, 0xFFFF4D6D, 0xFFFFE066, 0xFF80DEEA, 0xFFBFA2FF, 0xFF9CFF8F,
).map { it.toInt() }

@Composable
private fun Studio(song: Song) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val personal by PersonalizationStore.state.collectAsStateWithLifecycle()
    var design by remember {
        mutableStateOf(
            personal.wallpaperTint?.let { StoryDesign(top = it, bottom = 0xFF09070D.toInt()) } ?: StoryDesign(),
        )
    }
    var selected by remember { mutableStateOf<Int?>(null) }
    var nextId by remember { mutableStateOf(1) }
    var tab by remember { mutableStateOf(Tab.BACKGROUND) }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    // The id of the text being typed, -1 for a new one, null while closed.
    var typing by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { cover = song.thumbnailUrl?.let { loadBitmap(context, it) } }

    val faces = remember { mutableMapOf<String, Typeface>() }
    val renderer = remember(cover, personal.generalFont) {
        faces.clear()
        StoryRenderer(cover, song.title, song.artist) { name ->
            faces.getOrPut(name) { typefaceFor(context, name, personal.generalFont) }
        }
    }

    fun toast(message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun update(id: Int, change: (Piece) -> Piece) {
        design = design.copy(pieces = design.pieces.map { if (it.id == id) change(it) else it })
    }
    fun add(piece: (Int) -> Piece) {
        val id = nextId++
        design = design.copy(pieces = design.pieces + piece(id))
        selected = id
    }
    fun render(): Bitmap = Bitmap.createBitmap(STORY_W, STORY_H, Bitmap.Config.ARGB_8888)
        .also { renderer.draw(Canvas(it), design) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val image = readImage(context, uri)
            if (image == null) toast(R.string.story_failed)
            else design = design.copy(background = StoryBackground.PHOTO, photo = image)
        }
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val image = readImage(context, uri)
            if (image == null) toast(R.string.story_failed) else add { Piece(id = it, sticker = image) }
        }
    }
    val pickImage = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = StoryStudio::close) { Text(stringResource(R.string.story_close)) }
                Text(
                    stringResource(R.string.story_title),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val uri = cacheForSharing(context, render(), "story.png")
                            if (uri == null) toast(R.string.story_failed)
                            else context.startActivity(Intent.createChooser(sendIntent(uri), song.title))
                            busy = false
                        }
                    },
                ) { Text(stringResource(R.string.story_share)) }
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val drawn by rememberUpdatedState(design)
                val hit by rememberUpdatedState(renderer)
                ComposeCanvas(
                    Modifier
                        .aspectRatio(STORY_W.toFloat() / STORY_H)
                        .clip(MaterialTheme.shapes.large)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val perPixel = STORY_W.toFloat() / size.width
                                selected = hit.pieceAt(drawn, down.position.x * perPixel, down.position.y * perPixel)
                                do {
                                    val event = awaitPointerEvent()
                                    val id = selected ?: continue
                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    val turn = event.calculateRotation()
                                    update(id) {
                                        it.copy(
                                            x = (it.x + pan.x * perPixel).coerceIn(0f, STORY_W.toFloat()),
                                            y = (it.y + pan.y * perPixel).coerceIn(0f, STORY_H.toFloat()),
                                            scale = (it.scale * zoom).coerceIn(0.2f, 4f),
                                            rotation = it.rotation + turn,
                                        )
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                        },
                ) {
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        canvas.save()
                        canvas.scale(size.width / STORY_W, size.height / STORY_H)
                        renderer.draw(canvas, design, selected)
                        canvas.restore()
                    }
                }
            }

            Text(
                stringResource(R.string.story_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(start = 16.dp, top = 6.dp, end = 16.dp),
            )
            ToolRow {
                Tab.entries.forEach { Chip(stringResource(it.label), tab == it) { tab = it } }
            }

            val piece = design.pieces.firstOrNull { it.id == selected }
            when (tab) {
                Tab.BACKGROUND -> {
                    ToolRow {
                        Chip(stringResource(R.string.story_bg_cover), design.background == StoryBackground.COVER) {
                            design = design.copy(background = StoryBackground.COVER)
                        }
                        Chip(stringResource(R.string.story_bg_photo), design.background == StoryBackground.PHOTO) {
                            photoPicker.launch(pickImage)
                        }
                    }
                    ToolRow {
                        Gradients.forEach { (top, bottom) ->
                            Swatch(top) {
                                design = design.copy(background = StoryBackground.GRADIENT, top = top, bottom = bottom)
                            }
                        }
                    }
                }
                Tab.SONG -> ToolRow {
                    listOf(
                        CardStyle.CARD to R.string.story_card_card,
                        CardStyle.POLAROID to R.string.story_card_polaroid,
                        CardStyle.COVER_ONLY to R.string.story_card_cover,
                    ).forEach { (style, label) ->
                        Chip(stringResource(label), design.card == style) { design = design.copy(card = style) }
                    }
                }
                Tab.TEXT -> {
                    ToolRow {
                        TextButton(onClick = { typing = -1 }) { Text(stringResource(R.string.story_add_text)) }
                        if (piece?.text != null) {
                            TextButton(onClick = { typing = piece.id }) { Text(stringResource(R.string.story_edit_text)) }
                        }
                    }
                    if (piece?.text != null) {
                        ToolRow {
                            val app = stringResource(R.string.story_font_app)
                            val fonts = listOf("app" to app, "serif" to "Serif", "mono" to "Mono") +
                                personal.importedFonts.map { it to it.substringBeforeLast('.') }
                            fonts.forEach { (name, label) ->
                                Chip(label, piece.font == name) { update(piece.id) { it.copy(font = name) } }
                            }
                        }
                        ToolRow {
                            Inks.forEach { ink -> Swatch(ink) { update(piece.id) { it.copy(color = ink) } } }
                        }
                    }
                }
                Tab.STICKERS -> {
                    ToolRow {
                        TextButton(onClick = { stickerPicker.launch(pickImage) }) {
                            Text(stringResource(R.string.story_add_sticker))
                        }
                    }
                    ToolRow {
                        listOf("♥", "★", "✦", "♫", "🎀", "🔥", "🦋", "💿").forEach { symbol ->
                            TextButton(onClick = { add { Piece(id = it, text = symbol, scale = 2f) } }) {
                                Text(symbol, style = MaterialTheme.typography.headlineMedium)
                            }
                        }
                    }
                }
            }

            ToolRow {
                if (piece != null && !piece.isSong) {
                    TextButton(onClick = {
                        design = design.copy(pieces = design.pieces.filterNot { it.id == piece.id })
                        selected = null
                    }) { Text(stringResource(R.string.story_delete)) }
                }
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val label = "${song.videoId}-${System.currentTimeMillis()}"
                            val saved = saveToGallery(context, render(), label, prefix = "bitchord-story")
                            toast(if (saved) R.string.story_saved else R.string.story_failed)
                            busy = false
                        }
                    },
                ) { Text(stringResource(R.string.story_save)) }
                if (song.videoId.isNotBlank()) {
                    TextButton(onClick = {
                        val link = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}")
                        context.startActivity(Intent.createChooser(link, song.title))
                    }) { Text(stringResource(R.string.story_link)) }
                }
            }
        }
    }

    typing?.let { id ->
        var value by remember(id) { mutableStateOf(design.pieces.firstOrNull { it.id == id }?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { typing = null },
            text = { OutlinedTextField(value = value, onValueChange = { value = it.take(200) }) },
            confirmButton = {
                TextButton(onClick = {
                    if (value.isNotBlank()) {
                        if (id < 0) add { Piece(id = it, text = value, y = STORY_H * 0.16f) }
                        else update(id) { it.copy(text = value) }
                    }
                    typing = null
                }) { Text(stringResource(R.string.story_ok)) }
            },
        )
    }
}

@Composable
private fun ToolRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun Swatch(color: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(vertical = 6.dp)
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(color))
            .clickable(onClick = onClick),
    )
}

private fun typefaceFor(context: Context, name: String, general: String?): Typeface = runCatching {
    when (name) {
        "serif" -> Typeface.SERIF
        "mono" -> Typeface.MONOSPACE
        "app" -> general?.let { Typeface.createFromFile(PersonalizationStore.fontFile(it)) }
            ?: ResourcesCompat.getFont(context, R.font.sf_pro_display_semibold)!!
        else -> Typeface.createFromFile(PersonalizationStore.fontFile(name))
    }
}.getOrDefault(Typeface.DEFAULT)

/** A picture from the gallery, downsampled, or null if it cannot be read. */
private suspend fun readImage(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    val copy = File(context.cacheDir, "story-pick")
    runCatching {
        context.contentResolver.openInputStream(uri)!!.use { input ->
            copy.outputStream().use { output -> input.copyTo(output) }
        }
        PersonalizationStore.decode(copy)?.asAndroidBitmap()
    }.getOrNull().also { copy.delete() }
}
