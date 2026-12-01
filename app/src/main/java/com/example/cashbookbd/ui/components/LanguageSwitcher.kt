package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * English | বাংলা, in the top bar — the app's copy of the web's
 * `Header/LanguageSwitcher`.
 *
 * Only drawn while the company runs a local language; the caller checks
 * `companyLocalLanguage` and passes [visible] accordingly, so a company that
 * has not switched it on sees the header exactly as it was before.
 *
 * The active half is filled with the app's primary colour, the other half stays
 * quiet, exactly like the web pill. "English" is always written in English (the
 * web hardcodes it); the local half carries its own native name ("বাংলা").
 */
@Composable
fun LanguageSwitcher(
    isBangla: Boolean,
    localLabel: String,
    onSelect: (Boolean) -> Unit,
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    /** The left half; the Menu Style row reuses this pill as Normal | Modern. */
    firstLabel: String = "English",
) {
    if (!visible) return

    val shape = RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        LanguageOption(
            label = firstLabel,
            active = !isBangla,
            onClick = { onSelect(false) },
        )
        LanguageOption(
            label = localLabel,
            active = isBangla,
            onClick = { onSelect(true) },
        )
    }
}

@Composable
private fun LanguageOption(label: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (active) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
