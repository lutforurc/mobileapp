package com.example.cashbookbd.ui.production

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/*
 * The Production screens' card look (web b07ecc8c / 6d3b8267): square cards,
 * each a numbered step, a receipt-style sum with a coloured Due band beside
 * Save, and an Edit chip while a saved voucher is open. Display only — every
 * figure drawn here is one the screen already holds.
 */

/** The small round number (or a tick once the step holds something). */
@Composable
internal fun ProdStepBadge(n: Int, done: Boolean = false, size: Int = 22) {
    val colors = MaterialTheme.appColors
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(if (done) colors.successTint else colors.primaryTint, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.success, modifier = Modifier.size((size - 8).dp))
        } else {
            Text(
                text = n.toString(),
                fontSize = 11.sp,
                fontWeight = AppFontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** A card's heading: its number, its name, and anything riding at the far end. */
@Composable
internal fun ProdStepHead(n: Int?, title: String, aside: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (n != null) ProdStepBadge(n)
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = AppFontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        aside?.invoke()
    }
}

/** One numbered step of a form, as a square card of its own. */
@Composable
internal fun ProdStepCard(
    n: Int?,
    title: String,
    modifier: Modifier = Modifier,
    aside: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProdStepHead(n, title, aside)
            content()
        }
    }
}

/** A plain square card (no heading) — the sum card, the rule line. */
@Composable
internal fun ProdPlainCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

/** One line of the sum above the Due band: a coloured dot, the label, the figure. */
@Composable
internal fun ProdSummaryRow(label: String, amount: Double, dot: Color, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) AppFontWeight.SemiBold else null,
            color = if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.appColors.textMuted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AmountFormat.format(amount),
            style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (strong) AppFontWeight.Bold else AppFontWeight.SemiBold,
        )
    }
}

/** How the band is coloured: money still owed, settled, or nothing priced yet. */
internal enum class DueTone { OWED, SETTLED, EMPTY }

internal fun dueTone(due: Double, net: Double): DueTone = when {
    due > 0 -> DueTone.OWED
    net > 0 -> DueTone.SETTLED
    else -> DueTone.EMPTY
}

/** The big coloured band: the one figure the form is for. */
@Composable
internal fun ProdDueBand(label: String, amount: Double, tone: DueTone) {
    val colors = MaterialTheme.appColors
    val (fill, ink) = when (tone) {
        DueTone.OWED -> colors.dangerTint to colors.dangerText
        DueTone.SETTLED -> colors.successTint to colors.success
        DueTone.EMPTY -> colors.cardRow to MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = AppFontWeight.SemiBold,
            color = ink,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AmountFormat.format(amount),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = AppFontWeight.Bold,
            color = ink,
        )
    }
}

/** "Editing 3-261000001" with its Cancel — shown while a saved voucher is open. */
@Composable
internal fun ProdEditChip(text: String, onCancel: () -> Unit) {
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.primaryTint)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            .padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        LinkButton(text = stringResource(R.string.production_cancel_edit), onClick = onCancel)
    }
}

/** A small tinted chip: a label and its value (Recipe's "Materials 3"). */
@Composable
internal fun ProdStatChip(label: String, value: String) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.appColors.cardRow)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        Spacer(Modifier.size(4.dp))
        Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = AppFontWeight.SemiBold)
    }
}

/**
 * One card of Production Entry's step strip: badge (or tick), title and a
 * one-line summary; the open one takes the primary edge.
 */
@Composable
internal fun ProdStepTile(
    mark: Int?,
    title: String,
    summary: String,
    active: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.appColors
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .background(if (active) colors.primaryTint else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (active) primary else colors.cardBorder)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null || filled) {
            ProdStepBadge(mark ?: 0, done = filled, size = 24)
        } else {
            // The register is the list, not a step: a list glyph, no number.
            Box(
                modifier = Modifier.size(24.dp).background(colors.primaryTint, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.List,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = AppFontWeight.SemiBold,
                color = if (active) primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
