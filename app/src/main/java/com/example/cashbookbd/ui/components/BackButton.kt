package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.brand

/**
 * The top bar's back button: a white chevron on a soft rounded tile in the
 * brand's signature gradient, so going back reads as a button, not a glyph.
 * One definition — its look changes here for every page.
 */
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .size(40.dp)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(MaterialTheme.brand.gradient))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBackIos,
            contentDescription = "Back",
            tint = MaterialTheme.brand.onGradient,
            // The iOS chevron sits left of centre in its box; nudge it back.
            modifier = Modifier.size(20.dp).padding(start = 4.dp),
        )
    }
}
