package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.appColors

/**
 * A row's action in a list or table: the icon alone, no border or tile (owner,
 * 2026-12-07), in a 36dp touch box. [tone] is the palette colour it carries --
 * the action colour unless it is a delete or a warning; [label] names it for
 * TalkBack; [isLoading] swaps the icon for the loader while its call is out.
 * Put them in a Row with `Arrangement.spacedBy(...)`. Every such icon is this
 * one component, so their look changes here.
 */
@Composable
fun RowIconButton(
    icon: ImageVector,
    label: String?,
    tone: Color = MaterialTheme.appColors.actionInk,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    onClick: () -> Unit,
) {
    if (isLoading) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { AppLoader(Modifier.size(18.dp), color = tone) }
        return
    }
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(icon, contentDescription = label, tint = if (enabled) tone else tone.copy(alpha = 0.4f), modifier = Modifier.size(22.dp))
    }
}
