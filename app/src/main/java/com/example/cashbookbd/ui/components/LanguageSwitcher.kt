package com.example.cashbookbd.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors
import kotlin.math.roundToInt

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
 *
 * The lit chip slides between the choices (web 91e4fe6e): equal columns, so
 * the chip keeps one width and only moves, over 300 ms with a small
 * overshoot. Placed with placeRelative, so a right-to-left layout slides the
 * right way.
 */
@Composable
fun SegmentedPill(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.appColors
    val position by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = tween(durationMillis = 300, easing = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)),
        label = "segmentedPill",
    )
    Layout(
        modifier = modifier
            .clip(PillShape)
            .background(colors.fieldFill),
        content = {
            // The lit chip, drawn under the labels.
            Box(Modifier.background(colors.action, PillShape))
            labels.forEachIndexed { index, label ->
                LanguageOption(
                    label = label,
                    active = index == selected,
                    onClick = { onSelect(index) },
                )
            }
        },
    ) { measurables, constraints ->
        val inset = OptionInset.roundToPx()
        val options = measurables.drop(1)
        val count = options.size.coerceAtLeast(1)
        var slot = options.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        if (constraints.hasBoundedWidth) slot = slot.coerceAtMost(constraints.maxWidth / count)
        val placeables = options.map { it.measure(Constraints.fixedWidth(slot)) }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        val chip = measurables.first().measure(
            Constraints.fixed((slot - 2 * inset).coerceAtLeast(0), (height - 2 * inset).coerceAtLeast(0)),
        )
        layout(slot * count, height) {
            chip.placeRelative(inset + (position * slot).roundToInt(), inset)
            placeables.forEachIndexed { index, placeable -> placeable.placeRelative(index * slot, 0) }
        }
    }
}

/** The gap between the pill's edge and its lit chip. */
private val OptionInset = 3.dp

@Composable
private fun LanguageOption(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.appColors
    val ink by animateColorAsState(
        targetValue = if (active) colors.onAction else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 300),
        label = "segmentedPillInk",
    )
    // A slim 32dp pill (owner, 2026-12-03); the menu row it sits in toggles on
    // a tap anywhere too, so the row is the full touch target.
    Box(
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .heightIn(min = 32.dp)
            .padding(OptionInset),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 26.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            // One line always: a three-way pill in a narrow menu ("Modern")
            // broke onto two lines (owner, 30 Dec 2026).
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = AppFontWeight.SemiBold,
                color = ink,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
