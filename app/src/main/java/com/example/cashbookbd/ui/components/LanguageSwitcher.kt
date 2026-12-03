package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors

/**
 * English | বাংলা, in the top bar — the app's copy of the web's
 * `Header/LanguageSwitcher`.
 *
 * Only drawn while the company runs a local language; the caller checks
 * `companyLocalLanguage` and passes [visible] accordingly, so a company that
 * has not switched it on sees the header exactly as it was before.
 *
 * Design C: a borderless soft-fill pill, 48dp tall so each half is a full touch
 * target; the active half is a solid action-colour chip inset in it, the other
 * half stays quiet. "English" is always written in English (the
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

    Row(
        modifier = modifier
            .clip(PillShape)
            .background(MaterialTheme.appColors.fieldFill),
        verticalAlignment = Alignment.CenterVertically,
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
    val colors = MaterialTheme.appColors
    // The whole 48dp half is the touch target; the chip is drawn inset in it.
    Box(
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .background(if (active) colors.action else Color.Transparent, PillShape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = AppFontWeight.SemiBold,
                color = if (active) colors.onAction else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
