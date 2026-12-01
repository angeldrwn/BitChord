package com.music.bitchord.ui.player.stories

data class StoryPalette(
    val name: String,
    val startColor: Long,
    val endColor: Long
)

object StoryPalettes {
    val presets = listOf(
        StoryPalette("Midnight", 0xFF171020, 0xFF09070D),
        StoryPalette("Blood Moon", 0xFF681B32, 0xFF160811),
        StoryPalette("Violet", 0xFF542C83, 0xFF140D29),
        StoryPalette("Rose", 0xFF9B466C, 0xFF32172F),
        StoryPalette("Ocean", 0xFF174A63, 0xFF091B2D),
        StoryPalette("Emerald", 0xFF17634D, 0xFF071D19),
        StoryPalette("Obsidian", 0xFF343434, 0xFF080808),
        StoryPalette("Crimson", 0xFF9B2020, 0xFF290707)
    )
}
