package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.asTint

/**
 * The icon tile: a flat square with the small 12dp corner (design C), washed in
 * [color] at tint strength, with
 * the icon itself in full [color] (see app-redesign-v2-plan.md). Used by the
 * drawer, the section-menu tiles and the dashboard cards, so the look of every
 * icon tile changes here.
 *
 * Pass [background] and [tint] to draw it solid instead -- the selected drawer
 * row uses that.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = size * 0.56f,
    background: Color = color.asTint(),
    tint: Color = color,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(SmallShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}
