package com.music.bitchord.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Cuts off what runs past the sides, as a sliding line needs, but lets tall
 * lettering spill over the top and bottom onto its neighbours.
 */
fun Modifier.clipSides(slack: Dp = 0.dp): Modifier = drawWithContent {
    clipRect(
        left = -slack.toPx(),
        top = -size.height * 2,
        right = size.width + slack.toPx(),
        bottom = size.height * 3,
    ) { this@drawWithContent.drawContent() }
}
