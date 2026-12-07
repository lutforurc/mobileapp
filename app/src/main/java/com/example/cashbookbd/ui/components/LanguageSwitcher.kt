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
 * Design C: a borderless soft-fill pill, 32dp tall; the active half is a solid action-colour chip inset in it, the other
 * half stays quiet. Short codes, EN | BN (owner's choice, 2026-12-03), so the
 * row's "Language" label keeps its room.
 */
@Composable
fun LanguageSwitcher(
    isBangla: Boolean,
    localLabel: String,
    onSelect: (Boolean) -> Unit,
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    /** The left half; the Menu Style row reuses this pill as Normal | Modern. */
    firstLabel: String = "EN",
) {
    if (!visible) return

    SegmentedPill(
        labels = listOf(firstLabel, localLabel),
        selected = if (isBangla) 1 else 0,
        onSelect = { onSelect(it == 1) },
        modifier = modifier,
    )
}

/**
 * The pill itself, for any number of choices: EN | BN, Normal | Modern, and
 * the account menu's Light | Dark | Modern. One at a time; [selected] is lit.
 */
@Composable
fun SegmentedPill(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(MaterialTheme.appColors.fieldFill),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            LanguageOption(
                label = label,
                active = index == selected,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun LanguageOption(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.appColors
    // A slim 32dp pill (owner, 2026-12-03); the menu row it sits in toggles on
    // a tap anywhere too, so the row is the full touch target.
    Box(
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .heightIn(min = 32.dp)
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 26.dp)
                .background(if (active) colors.action else Color.Transparent, PillShape)
                .padding(horizontal = 12.dp),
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
