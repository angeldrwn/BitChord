package com.music.bitchord.ui.player.stories

enum class StoryBackgroundType {
    GRADIENT,
    SOLID,
    IMAGE,
    ALBUM_ART
}

enum class StoryFont {
    DEFAULT,
    SERIF,
    SANS_SERIF,
    MONOSPACE
}

enum class StoryTextAlignment {
    LEFT,
    CENTER,
    RIGHT
}

data class StorySticker(
    val id: String,
    val uri: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f
)

data class StoryEditorState(
    val backgroundType: StoryBackgroundType = StoryBackgroundType.GRADIENT,
    val backgroundColor: Long = 0xFF171020,
    val gradientStart: Long = 0xFF241332,
    val gradientEnd: Long = 0xFF09070D,
    val backgroundImageUri: String? = null,

    val font: StoryFont = StoryFont.DEFAULT,
    val textColor: Long = 0xFFFFFFFF,
    val textSize: Float = 32f,
    val textAlignment: StoryTextAlignment = StoryTextAlignment.CENTER,

    val stickers: List<StorySticker> = emptyList(),
    val showAlbumCover: Boolean = true
)
