package com.example.cashbookbd.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors

/** Customer / Supplier / Both / Advance: what the party will be saved as. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartyTypeTabs(selectedId: String?, onSelect: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        CLIENT_TYPES.forEach { type ->
            FilterChip(
                selected = type.id == selectedId,
                onClick = { onSelect(type.id) },
                label = { Text(type.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.appColors.action,
                    selectedLabelColor = MaterialTheme.appColors.onAction,
                ),
            )
        }
    }
}
