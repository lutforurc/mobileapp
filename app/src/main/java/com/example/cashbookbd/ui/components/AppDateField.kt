package com.example.cashbookbd.ui.components

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import android.app.DatePickerDialog as PlatformDatePickerDialog
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberDatePickerState
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.SheetCornerRadius
import com.example.cashbookbd.ui.theme.appColors
import java.util.Calendar
import java.util.TimeZone

/**
 * The app's one date field: a read-only [FieldFrame] that opens
 * [AppDatePickerDialog] when tapped, so a date picker is the same box as every
 * typed field and dropdown on the screen.
 *
 * [onPicked] is only called when the user confirms (or taps a preset);
 * dismissing the dialog leaves the current date untouched.
 *
 * @param onRangePicked set on the two fields of a date range: the dialog then
 *   also offers Today / Yesterday / This month / Last month, which hand back
 *   both ends at once.
 */
@Composable
fun AppDateField(
    label: String,
    date: SimpleDate?,
    onPicked: (SimpleDate) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    onRangePicked: ((start: SimpleDate, end: SimpleDate) -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    // In a compact filter bar the calendar glyph goes: the width is the date's.
    val compact = LocalFieldDensity.current == FieldDensity.Compact
    FieldFrame(
        label = label,
        modifier = modifier,
        onClick = if (enabled) ({ open = true }) else null,
        trailingIcon = if (compact) null else {
            {
                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        if (date == null) {
            Text(
                text = placeholder,
                style = fieldPlaceholderTextStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            // A date is never shortened to "03/12/2…": it is shown whole.
            Text(
                text = date.toDisplay(),
                style = fieldValueTextStyle(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (open) {
        AppDatePickerDialog(
            current = date,
            onPicked = onPicked,
            onDismiss = { open = false },
            onRangePicked = onRangePicked,
        )
    }
}

/**
 * The app's date dialog: quick presets above a Material calendar, in the
 * shared dialog look (28dp corner, flat surface, PrimaryButton / LinkButton).
 *
 * It is Material's own DatePickerDialog rather than [AppDialogFrame]: the
 * calendar grid is 7 x 48dp and needs the full 360dp, which an AlertDialog's
 * 24dp content padding inside the platform dialog width cannot give on a phone.
 *
 * Presets act at once and close the dialog. A single date gets Today and
 * Yesterday; with [onRangePicked] the presets set both ends of the range.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    current: SimpleDate?,
    onPicked: (SimpleDate) -> Unit,
    onDismiss: () -> Unit,
    onRangePicked: ((start: SimpleDate, end: SimpleDate) -> Unit)? = null,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (current ?: SimpleDate.today()).toUtcMillis(),
    )
    // A range counts from the branch's business date and the company's financial year.
    val settings = ServiceLocator.provideSessionManager(LocalContext.current.applicationContext).state.value.settings
    val presetBase = if (onRangePicked != null) SimpleDate.fromDisplay(settings?.transactionDate) ?: SimpleDate.today() else SimpleDate.today()
    val fyStart = settings?.fyStartMonth?.takeIf { it in 1..12 } ?: 7
    val app = MaterialTheme.appColors
    val colors = DatePickerDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surface,
        selectedDayContainerColor = app.action,
        selectedDayContentColor = app.onAction,
        todayContentColor = app.actionInk,
        todayDateBorderColor = app.actionInk,
        selectedYearContainerColor = app.action,
        selectedYearContentColor = app.onAction,
        currentYearContentColor = app.actionInk,
    )
    // The dialog is opened from inside a field, possibly a compact one: its own
    // buttons are always the regular size.
    CompositionLocalProvider(LocalFieldDensity provides FieldDensity.Regular) {
        // Our own frame rather than M3's DatePickerDialog, which pins itself to
        // 360dp: every pop-up is the screen's full width, square (owner, 30 Dec 2026).
        androidx.compose.ui.window.Dialog(
            onDismissRequest = onDismiss,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
          androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.ui.graphics.RectangleShape,
            color = MaterialTheme.colorScheme.surface,
          ) {
          Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                datePresets(presetBase, range = onRangePicked != null, fyStartMonth = fyStart).forEach { preset ->
                    SecondaryButton(
                        text = stringResource(preset.labelRes),
                        onClick = {
                            if (onRangePicked != null) onRangePicked(preset.start, preset.end)
                            else onPicked(preset.start)
                            onDismiss()
                        },
                        compact = true,
                    )
                }
            }
            DatePicker(state = state, colors = colors, title = null)
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinkButton(text = stringResource(R.string.common_cancel), onClick = onDismiss)
                PrimaryButton(
                    text = stringResource(R.string.common_ok),
                    onClick = {
                        state.selectedDateMillis?.let { onPicked(it.utcMillisToSimpleDate()) }
                        onDismiss()
                    },
                    enabled = state.selectedDateMillis != null,
                    compact = true,
                )
            }
          }
          }
        }
    }
}

/** One quick choice in the date dialog; a single-date preset has [start] == [end]. */
internal data class DatePreset(@StringRes val labelRes: Int, val start: SimpleDate, val end: SimpleDate)

/**
 * The presets offered on [today] (a range uses the branch's business date).
 * Same list and maths as the web's datePresets.ts: "This month" runs from the
 * 1st to today, "Last month" is the whole previous calendar month, "This
 * financial year" runs from the 1st of [fyStartMonth] to today.
 */
internal fun datePresets(today: SimpleDate, range: Boolean, fyStartMonth: Int = 7): List<DatePreset> {
    val yesterday = today.plusDays(-1)
    val monthStart = today.copy(day = 1)
    val lastMonthEnd = monthStart.plusDays(-1)
    val fyYear = if (today.month >= fyStartMonth) today.year else today.year - 1
    return listOf(
        DatePreset(R.string.preset_today, today, today),
        DatePreset(R.string.preset_yesterday, yesterday, yesterday),
    ) + if (!range) emptyList() else listOf(
        DatePreset(R.string.preset_this_month, monthStart, today),
        DatePreset(R.string.preset_last_month, lastMonthEnd.copy(day = 1), lastMonthEnd),
        DatePreset(R.string.preset_this_fy, SimpleDate(fyYear, fyStartMonth, 1), today),
    )
}

// Material's picker speaks UTC-midnight millis; SimpleDate is a plain calendar day.
private fun utcCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear() }

private fun SimpleDate.toUtcMillis(): Long {
    val c = utcCalendar()
    c.set(year, month - 1, day)
    return c.timeInMillis
}

private fun Long.utcMillisToSimpleDate(): SimpleDate = utcCalendar().let { c ->
    c.timeInMillis = this
    SimpleDate(year = c.get(Calendar.YEAR), month = c.get(Calendar.MONTH) + 1, day = c.get(Calendar.DAY_OF_MONTH))
}

/**
 * Opens the platform date picker, defaulting to [current] (or today) and handing
 * back a 1-based-month [SimpleDate]. For callers that hold only a Context (a
 * click handler outside composition); a composable should draw [AppDateField]
 * or [AppDatePickerDialog] instead, which carry the app's look and the presets.
 */
fun showDatePicker(
    context: Context,
    current: SimpleDate?,
    onPicked: (SimpleDate) -> Unit,
) {
    val start = current ?: SimpleDate.today()
    PlatformDatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onPicked(SimpleDate(year = year, month = month + 1, day = dayOfMonth))
        },
        start.year,
        start.month - 1,
        start.day,
    ).show()
}
