package com.example.cashbookbd.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A row action drawn as a bordered chip -- the web's ROW_ICON_CHIP (ba7dd515,
 * 2db448b3). Put chips in a Row with `Arrangement.spacedBy(8.dp)` so a row's
 * icons never sit glued together.
 */
@Composable
fun Modifier.rowIconChip(): Modifier = this
    .size(36.dp)
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
