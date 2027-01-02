package com.example.cashbookbd.ui.dayclose

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.session.Permissions
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.TimeZone

private const val PREFS = "day_close_reminder"
private const val DAY_MS = 86_400_000L

/** trx_dt arrives as dd/MM/yyyy: its day number since the epoch (min SDK 24, so no java.time). */
private fun dayNumberOf(text: String?): Long? {
    val parts = Regex("""^(\d{2})/(\d{2})/(\d{4})$""").find(text?.trim().orEmpty())?.groupValues ?: return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(parts[3].toInt(), parts[2].toInt() - 1, parts[1].toInt())
    }
    return cal.timeInMillis / DAY_MS
}

private fun ddmmyyyy(dayNumber: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dayNumber * DAY_MS }
    return "%02d/%02d/%04d".format(cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
}

/**
 * One slim strip once the calendar has passed the open transaction date --
 * midnight came and the day was not closed -- on branches that switched it on
 * (Branch -> Feature Controls, settings `day_close_reminder`). A port of the
 * web's DayCloseReminder.tsx.
 *
 * "Today" is the SERVER's date: settings carry the server's clock
 * (`server_time`, `server_tz_offset`), and the gap to the phone's clock is
 * remembered when they arrive, so a phone set to the wrong day still warns at
 * the server's midnight. Hidden by this user for today only; it comes back
 * tomorrow. Holders of `dayclose.create` get the Day Close link.
 *
 * @param onOpenDayClose opens the Day Close screen.
 */
@Composable
fun DayCloseReminder(
    onOpenDayClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val session by remember { ServiceLocator.provideSessionManager(context) }
        .state.collectAsStateWithLifecycle()
    val settings = session.settings ?: return
    if (!settings.dayCloseReminder || settings.dayCloseAuto) return

    // How far this phone's clock is from the server's, taken when settings arrive.
    val skew = remember(settings.serverTimeMs) {
        settings.serverTimeMs?.let { it - System.currentTimeMillis() } ?: 0L
    }
    // Midnight has to show up without reopening the screen.
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            tick = System.currentTimeMillis()
        }
    }

    // The server's wall clock: its UTC instant shifted by its own offset.
    val offsetMinutes = settings.serverTzOffsetMinutes
        ?: (TimeZone.getDefault().getOffset(tick) / 60_000)
    val today = Math.floorDiv(tick + skew + offsetMinutes * 60_000L, DAY_MS)
    val trx = dayNumberOf(settings.transactionDate) ?: return
    val behind = today - trx
    if (behind < 1) return

    val todayText = ddmmyyyy(today)
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val hideKey = "day-close-reminder:${settings.userId ?: ""}:${settings.transactionDate}"
    var hiddenFor by remember(hideKey) { mutableStateOf(prefs.getString(hideKey, "").orEmpty()) }
    if (hiddenFor == todayText) return

    val late = behind > 1
    val colors = MaterialTheme.appColors
    val accent = if (late) colors.danger else colors.warning
    val tint = if (late) colors.dangerTint else colors.warningTint
    val canClose = Permissions.has(settings.permissions, "dayclose.create")
    val digits: (String) -> String = { LocalDigits.of(it) }
    // The sentence is built from pieces, so each piece is looked up on its own.
    val tr: (String) -> String = { com.example.cashbookbd.core.NavigationLabels.of(it) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .background(tint, MaterialTheme.shapes.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The coloured edge, as the web's border-l-4.
        Box(Modifier.size(width = 4.dp, height = 36.dp).background(accent))
        Box(Modifier.size(10.dp).background(accent, CircleShape))
        Text(
            text = buildString {
                append(tr("Transaction date")); append(" ")
                append(digits(settings.transactionDate.orEmpty()))
                append(tr(", today")); append(" ")
                append(digits(todayText))
                append(" — ")
                append(if (late) tr("You are {n} days behind").replace("{n}", digits(behind.toString())) else tr("You are 1 day behind"))
                if (!canClose) append(tr(". Ask the manager to close the day."))
            },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
        )
        if (canClose) {
            TextButton(onClick = onOpenDayClose) { Text("Day Close") }
        }
        IconButton(
            onClick = {
                prefs.edit().putString(hideKey, todayText).apply()
                hiddenFor = todayText
            },
            modifier = Modifier.size(32.dp),
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Hide for today", tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}
