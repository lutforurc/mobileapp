package com.example.cashbookbd.ui.reports

import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.components.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.example.cashbookbd.R
import com.example.cashbookbd.ui.components.CompactFields
import com.example.cashbookbd.ui.components.FilterActions
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.ReportRepository
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.EmptyState
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/*
 * The pieces every report and form of the 2026-10 parity pass starts with:
 * the branch the user is in, the branch's business (transaction) date the
 * web opens its date boxes on, and the small effects each screen repeats.
 */

/** The branch box's state: what can be picked, what is, and the business date. */
data class BranchPick(
    val loading: Boolean = true,
    val branches: List<BranchOption> = emptyList(),
    val selected: BranchOption? = null,
    /** The branch's transaction date — where the web's date boxes open. */
    val trxDate: SimpleDate? = null,
) {
    val selectedId: Long? get() = selected?.id

    fun pick(id: String): BranchPick =
        copy(selected = branches.firstOrNull { it.id.toString() == id } ?: selected)
}

/**
 * Loads the branch list with the user's own branch selected — the web's
 * `setBranchId(user.branch_id)` — and the business date beside it.
 */
suspend fun ReportRepository.loadBranchPick(ownBranchId: Long?): Resource<BranchPick> =
    when (val result = getBranches()) {
        is Resource.Success -> Resource.Success(
            BranchPick(
                loading = false,
                branches = result.data.branches,
                selected = result.data.branches.firstOrNull { it.id == ownBranchId }
                    ?: result.data.branches.firstOrNull(),
                trxDate = result.data.transactionDate,
            )
        )
        is Resource.Error -> result
        Resource.Loading -> Resource.Loading
    }

/** Bounces to login once when the session lapses. */
@Composable
fun LogoutOnExpiry(expired: Boolean, onHandled: () -> Unit, onLogout: () -> Unit) {
    LaunchedEffect(expired) {
        if (expired) {
            onHandled()
            onLogout()
        }
    }
}

/** Shows [message] once in [host], then clears it. */
@Composable
fun SnackOnMessage(message: String?, host: SnackbarHostState, onShown: () -> Unit) {
    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        host.showSnackbar(text)
        onShown()
    }
}

@Composable
fun BranchField(
    pick: BranchPick,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Select Branch",
) {
    // A report's filter bar is drawn at the compact 44dp field size.
    CompactFields {
        AppSelectDropdown(
            label = label,
            options = pick.branches.map { SelectorOption(it.id.toString(), it.name) },
            selected = pick.selected?.let { SelectorOption(it.id.toString(), it.name) },
            onSelected = { onSelected(it.id) },
            placeholder = if (pick.loading) "Loading…" else "Pick a branch",
            modifier = modifier.fillMaxWidth(),
        )
    }
}

/** One date box opening the shared picker. */
@Composable
fun DateField(
    label: String,
    date: SimpleDate?,
    onPicked: (SimpleDate) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
) {
    AppDateField(
        label = label,
        date = date,
        onPicked = onPicked,
        modifier = modifier,
        placeholder = placeholder,
    )
}

/**
 * A report filter's date range, at the compact 44dp field size: start and end
 * side by side, each opening the date dialog with the Today / Yesterday /
 * This month / Last month presets that set both ends at once.
 *
 * Pass [onApply] to put the filter's Apply on the same row (design C's Cash
 * Book). It only goes there when the two dates still show in full beside it --
 * a 360dp phone at the normal font size; on a narrower screen or a larger font
 * it drops to its own row below, still 44dp. A filter that also has a Reset
 * keeps calling [FilterActions] itself.
 */
@Composable
fun DateRangeFields(
    start: SimpleDate?,
    end: SimpleDate?,
    onStart: (SimpleDate) -> Unit,
    onEnd: (SimpleDate) -> Unit,
    startLabel: String = "Start Date",
    endLabel: String = "End Date",
    onApply: (() -> Unit)? = null,
    canApply: Boolean = true,
    isApplying: Boolean = false,
    applyText: String? = null,
) {
    // A preset moves both ends. They go to the caller one at a time, in the
    // order that never leaves start after end in between.
    val onRange = { s: SimpleDate, e: SimpleDate ->
        if (end == null || s.toApi() <= end.toApi()) {
            onStart(s); onEnd(e)
        } else {
            onEnd(e); onStart(s)
        }
    }
    CompactFields {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // 320dp: two dates of ~94dp text each, an Apply of 76dp, two 8dp gaps.
            val applyInline = onApply != null && maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.05f
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppDateField(startLabel, start, onStart, Modifier.weight(1f), onRangePicked = onRange)
                    AppDateField(endLabel, end, onEnd, Modifier.weight(1f), onRangePicked = onRange)
                    if (onApply != null && applyInline) {
                        PrimaryButton(
                            text = applyText ?: stringResource(R.string.common_apply),
                            onClick = onApply,
                            modifier = Modifier.widthIn(min = 76.dp),
                            enabled = canApply,
                            isLoading = isApplying,
                        )
                    }
                }
                if (onApply != null && !applyInline) {
                    FilterActions(
                        onApply = onApply,
                        modifier = Modifier.fillMaxWidth(),
                        canApply = canApply,
                        isLoading = isApplying,
                        applyText = applyText,
                    )
                }
            }
        }
    }
}

/**
 * What a report puts in the [com.example.cashbookbd.ui.components.HeroSheet]
 * blue zone: the closing [figure] with its [label] once a result is loaded,
 * the quiet [placeholder] (the period, the title) until then.
 */
@Composable
fun ReportHero(
    figure: String?,
    label: String,
    placeholder: String,
    /** A second, smaller line under the figure (the bank side of a two-column book). */
    note: String? = null,
) {
    val colors = MaterialTheme.appColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenGutter, end = ScreenGutter, top = Spacing.xs, bottom = Spacing.md),
    ) {
        if (figure == null) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onHeroZoneMuted,
            )
        } else {
            // The caption sits on its own line so the figure has the full width,
            // and a money figure is never ellipsised: a long one steps down a
            // size, and wraps as the last resort.
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onHeroZoneMuted,
                )
            }
            Text(
                text = figure,
                style = when {
                    figure.length > 17 -> MaterialTheme.typography.titleLarge
                    figure.length > 13 -> MaterialTheme.typography.headlineSmall
                    else -> MaterialTheme.typography.headlineMedium
                },
                fontWeight = AppFontWeight.Bold,
                // The headline's negative tracking pinches Bangla digits.
                letterSpacing = 0.sp,
                color = colors.onHeroZone,
                modifier = Modifier.fillMaxWidth(),
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onHeroZoneMuted,
                )
            }
        }
    }
}

/** "01/11/2026 – 30/11/2026" — the hero's placeholder before a report is run. */
fun kitRangeText(start: SimpleDate?, end: SimpleDate?): String =
    listOfNotNull(start?.toDisplay(), end?.toDisplay()).joinToString(" – ")

/** A quiet centred line: "choose filters", "nothing found". */
@Composable
fun ReportNote(text: String, modifier: Modifier = Modifier) {
    EmptyState(text = text, modifier = modifier)
}

@Composable
fun ReportError(text: String, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    ErrorState(text = text, modifier = modifier, onRetry = onRetry)
}

@Composable
fun ReportLoading(modifier: Modifier = Modifier) {
    LoadingState(modifier = modifier)
}

/** The web's thousandSeparator with a zero written as a dash. */
fun kitMoneyDash(value: Double): String = if (value == 0.0) "-" else AmountFormat.format(value)

/** The web's thousandSeparator, a zero written as a nought. */
fun kitMoney(value: Double): String = AmountFormat.format(value)
