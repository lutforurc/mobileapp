package com.example.cashbookbd.ui.help

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.MenuListRow
import com.example.cashbookbd.ui.components.SectionHeading
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.ReportColWidth
import com.example.cashbookbd.ui.reports.ReportColumn
import com.example.cashbookbd.ui.reports.ReportNote
import com.example.cashbookbd.ui.reports.ReportTable
import com.example.cashbookbd.ui.reports.cellText
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** The Help menu's route (web routes.help). */
const val HELP_ROUTE = "help"

/**
 * The web's Help page (react HelpPage / public/help): the user manual, one
 * topic per screen, grouped by module, with a search over every word.
 *
 * ⚠️ The text is a COPY of the web's `public/help/` JSON in `assets/help/`
 * (the web serves it as static files from its own host, which the app does
 * not know). Re-copy the folder when the web's help changes.
 */
private data class HelpTopic(val id: String, val module: String, val json: JsonObject, val text: String)

private fun loadTopics(context: Context): List<HelpTopic> = runCatching {
    fun read(file: String) = context.assets.open("help/$file").bufferedReader(Charsets.UTF_8).use { JsonParser.parseReader(it).asJsonObject }
    read("index.json").jObjs("modules").flatMap { module ->
        val doc = runCatching { read(module.jStr("file")) }.getOrNull() ?: return@flatMap emptyList()
        val ids = module.jArr("topics").mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }
        ids.mapNotNull { id ->
            doc.jObj(id)?.let { HelpTopic(id, module.jStr("title"), it, searchText(it)) }
        }
    }
}.getOrDefault(emptyList())

/** Every word of a topic, lower-cased, for the search box (web topicText). */
private fun searchText(t: JsonObject): String = buildList {
    add(t.jStr("title")); add(t.jStr("module")); add(t.jStr("intro"))
    t.jObjs("sections").forEach { s ->
        add(s.jStr("heading")); add(s.jStr("menu")); add(s.jStr("warning"))
        s.jArr("steps").forEach { add(it.asString) }
        s.jObj("table")?.let { table ->
            table.jArr("headers").forEach { add(it.asString) }
            table.jArr("rows").forEach { row -> row.asJsonArray.forEach { add(it.asString) } }
        }
    }
}.joinToString(" ").lowercase()

@Composable
fun HelpScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val topics = remember { loadTopics(context) }
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<HelpTopic?>(null) }
    BackHandler(enabled = open != null) { open = null }

    AuthenticatedShell(title = "Help", currentRoute = HELP_ROUTE, navController = navController, onLogout = onLogout) {
        val topic = open
        if (topic != null) {
            HelpTopicView(topic.json)
            return@AuthenticatedShell
        }
        val q = query.trim().lowercase()
        val shown = if (q.isEmpty()) topics else topics.filter { q in it.text }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item { AppTextField(value = query, onValueChange = { query = it }, label = "Search help", modifier = Modifier.fillMaxWidth()) }
            if (topics.isEmpty()) item { ReportNote("সহায়তা এখন খোলা যাচ্ছে না। একটু পরে আবার চেষ্টা করুন।") }
            else if (shown.isEmpty()) item { ReportNote("No topic matches.") }
            shown.groupBy { it.module }.forEach { (module, list) ->
                item(key = "m:$module") { SectionHeading(module) }
                items(list, key = { it.id }) { t -> MenuListRow(title = t.json.jStr("title"), onClick = { open = t }) }
            }
        }
    }
}

@Composable
private fun HelpTopicView(t: JsonObject) {
    val context = LocalContext.current
    val colors = MaterialTheme.appColors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t.jStr("title"), style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.SemiBold)
        t.jStr("updated").takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        }
        t.jStr("video").takeIf { it.isNotBlank() }?.let { url ->
            LinkButton(text = "Watch the video", onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            })
        }
        t.jStr("intro").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        t.jObjs("sections").forEach { s ->
            SectionHeading(s.jStr("heading"))
            s.jStr("menu").takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
            }
            s.jArr("steps").forEachIndexed { i, step ->
                Text("${i + 1}. ${step.asString}", style = MaterialTheme.typography.bodyMedium)
            }
            s.jObj("table")?.let { table ->
                val headers = table.jArr("headers").map { it.asString }
                val rows = table.jArr("rows").map { r -> r.asJsonArray.map { it.asString } }
                ReportTable(
                    columns = headers.mapIndexed { i, h ->
                        ReportColumn<List<String>>(h, ReportColWidth.Weight(1f)) { row, _ -> cellText(row.getOrElse(i) { "" }, maxLines = 6) }
                    },
                    data = rows,
                    scrollable = false,
                )
            }
            s.jStr("warning").takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.danger)
            }
        }
    }
}
