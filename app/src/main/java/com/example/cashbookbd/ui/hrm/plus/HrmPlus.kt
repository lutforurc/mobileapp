package com.example.cashbookbd.ui.hrm.plus

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jAsObj
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjects
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.data.remote.WebApi
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The 2026-12-30 HRM screens (dashboard, profile, career, separation, earned
 * leave), on the mobile staff app as on the web. They read the server's JSON as
 * it comes, through [WebApi], instead of a model class for every answer.
 * Labels are the web's own English, so the shared English → Bangla table
 * (scripts/sync-i18n.mjs) puts them in Bangla.
 */
object HrmPlusRoutes {
    const val DASHBOARD = "hrm/dashboard"
    const val SEPARATIONS = "hrm/separations"
    const val SEPARATION_FORM = "hrm/separation?id={id}&employee={employee}"
    const val EARNED_LEAVE = "hrm/earned-leave"

    /** The employee list's name links here: the list engine adds "/{id}/{name}". */
    const val PROFILE_PREFIX = "hrm/profile"
    const val PROFILE = "$PROFILE_PREFIX/{id}/{label}"

    fun profile(id: Long) = "$PROFILE_PREFIX/$id/-"
    fun separation(id: Long? = null, employee: Long? = null) = "hrm/separation?id=${id ?: ""}&employee=${employee ?: ""}"
}

/** `foundData` wraps the payload twice: `{data: {data: …}}`. */
internal fun JsonObject.payload(): JsonObject? = jObj("data")?.jObj("data")
internal fun JsonObject.payloadList(): List<JsonObject> = jObj("data")?.jArr("data")?.jObjects().orEmpty()

@Composable
internal fun isBangla(): Boolean = LocalConfiguration.current.locales.get(0).language == "bn"

/** The `<key>_local` twin in Bangla when it is filled, else the English. */
internal fun JsonObject.local(key: String, bangla: Boolean): String =
    if (bangla) jStr("${key}_local").ifBlank { jStr(key) } else jStr(key)

internal fun money(value: Double): String = AmountFormat.format(value).let { if (it == "-") "0" else it }

internal fun options(items: List<JsonObject>, bangla: Boolean, label: String = "name"): List<SelectorOption> =
    items.map { SelectorOption(it.jStr("id"), it.local(label, bangla)) }

@Stable
internal class Loaded(val body: JsonObject?, val error: String?, val loading: Boolean) {
    val data: JsonObject? get() = body?.payload()
}

/** Loads once per [keys] and again on the returned reload. A lapsed session goes to [onLogout]. */
@Composable
internal fun rememberLoad(
    vararg keys: Any?,
    onLogout: () -> Unit,
    fetch: suspend WebApi.() -> Resource<JsonObject>,
): Pair<Loaded, () -> Unit> {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    var tick by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(Loaded(null, null, true)) }
    LaunchedEffect(keys = arrayOf(*keys, tick)) {
        state = Loaded(state.body, null, true)
        state = when (val r = api.fetch()) {
            is Resource.Success -> Loaded(r.data, null, false)
            is Resource.Error -> {
                if (r.isUnauthorized) onLogout()
                Loaded(state.body, r.message, false)
            }
            Resource.Loading -> state
        }
    }
    return state to { tick++ }
}

/** One write at a time; the server's own sentence is shown either way. */
@Stable
internal class HrmActions(
    private val api: WebApi,
    private val scope: CoroutineScope,
    private val context: Context,
    private val onLogout: () -> Unit,
) {
    var busy by mutableStateOf(false)
        private set

    fun run(call: suspend WebApi.() -> Resource<JsonObject>, quiet: Boolean = false, onOk: (JsonObject) -> Unit = {}) {
        if (busy) return
        busy = true
        scope.launch {
            val r = api.call()
            busy = false
            when (r) {
                is Resource.Success -> {
                    if (!quiet) toast(r.data.jStr("message"))
                    onOk(r.data)
                }
                is Resource.Error -> if (r.isUnauthorized) onLogout() else toast(r.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun toast(text: String) {
        if (text.isNotBlank()) Toast.makeText(context, NavigationLabels.of(text), Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun rememberActions(onLogout: () -> Unit): HrmActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember { HrmActions(ServiceLocator.provideWebApi(context), scope, context, onLogout) }
}

/** A titled card; [trailing] sits at the title's end (a button, a chip). */
@Composable
internal fun Section(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold)
            trailing()
        }
        HorizontalDivider(color = MaterialTheme.appColors.divider)
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Label on the left, value on the right. */
@Composable
internal fun Line(label: String, value: String, valueColor: Color = Color.Unspecified, bold: Boolean = false, labelColor: Color = Color.Unspecified, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label, Modifier.weight(1f),
            color = if (labelColor == Color.Unspecified) MaterialTheme.appColors.textMuted else labelColor,
            fontWeight = if (labelColor == Color.Unspecified) null else AppFontWeight.SemiBold,
        )
        Text(value.ifBlank { "—" }, color = valueColor, fontWeight = if (bold) AppFontWeight.Bold else AppFontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable
internal fun Muted(text: String, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) =
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted)

/** A JSON array of objects under [key] (`[]` when absent). */
internal fun JsonObject.list(key: String): List<JsonObject> = get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.jAsObj() }.orEmpty()
