package com.example.cashbookbd.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.Resource
import kotlinx.coroutines.delay

/**
 * The value a caller receives when a ledger is chosen. Use [id] as the
 * `ledger_id` when calling report APIs.
 *
 * [code]/[fatherName]/[address] are the party details the web prints in the
 * same box (its `DdlMultiline` lines: father, mobile, address); they are all
 * optional, because a bare ledger head carries none of them.
 */
data class LedgerDropdownItem(
    val id: Int,
    val name: String,
    val mobile: String?,
    /** The party's own code, shown in brackets after the name — "A/R Abdur Roshid (7394)". */
    val code: String? = null,
    /** The relation's name (`label_5`); [fatherLabel] says what it is to the party. */
    val fatherName: String? = null,
    /** "Father" unless the party filed that name as a husband/mother/… */
    val fatherLabel: String = "Father",
    val address: String? = null,
) {
    /** The name as the list and the filled box show it: `Name (code)`. */
    val title: String get() = if (code != null) "$name ($code)" else name

    /**
     * The lines under the name, in the web's order — father, mobile, address —
     * each dropped when the party has nothing for it. A blank mobile is
     * dropped (the chart sends a space there).
     */
    val detailLines: List<String>
        get() = listOfNotNull(
            fatherName?.let { "$fatherLabel: $it" },
            mobile?.trim()?.takeIf { it.isNotEmpty() }?.let { "Mobile: $it" },
            address?.let { "Address: $it" },
        )
}

/**
 * A self-contained, reusable searchable dropdown for ledger/account selection.
 *
 * Drop it into any screen — it owns its own search state (query text, debounce,
 * loading / empty / error) and simply asks the caller to run the search and to
 * receive the chosen item. It contains **no** screen-specific logic.
 *
 * Behaviour:
 * - Searching starts only once [minSearchChars] characters are typed; below that
 *   the menu says so instead of querying the server.
 * - Each further keystroke triggers [searchLedgers] after a [debounceMs] pause.
 * - A spinner shows while searching; "No ledger found" when empty; the returned
 *   [Resource.Error.message] when the search fails.
 * - Each result shows the ledger name with the party's code in brackets, then —
 *   when the party has them — the father's name, mobile and address on muted
 *   lines beneath, exactly the lines the web's `DdlMultiline` draws.
 * - After selection the field shows the name and code (never the party lines).
 *
 * All colours come from [MaterialTheme.colorScheme], so it follows light/dark.
 *
 * @param selectedLedger the current selection (drives the field text); null when none.
 * @param onLedgerSelected called with the chosen [LedgerDropdownItem].
 * @param searchLedgers suspend search — typically a repository/ViewModel call
 *   that hits `GET /chart_of_accounts/ddl/l4-list?searchName=<query>&acType=`
 *   (auth handled by the network layer) and returns a [Resource].
 * @param label field label. @param placeholder empty-field hint.
 * @param enabled when false the field is read-only and won't open.
 * @param errorMessage an external (e.g. validation) error shown under the field.
 * @param debounceMs keystroke debounce in millis (default [SEARCH_DEBOUNCE_MS]).
 * @param minSearchChars characters required before searching (default [MIN_SEARCH_CHARS]).
 * @param onCleared called when the field's clear (x) is tapped; drop the selection
 *   here. Without it the x only empties the typed text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableLedgerDropdown(
    selectedLedger: LedgerDropdownItem?,
    onLedgerSelected: (LedgerDropdownItem) -> Unit,
    searchLedgers: suspend (String) -> Resource<List<LedgerDropdownItem>>,
    modifier: Modifier = Modifier,
    label: String = "Select Ledger",
    placeholder: String = "Type to search ledger…",
    enabled: Boolean = true,
    errorMessage: String? = null,
    debounceMs: Long = SEARCH_DEBOUNCE_MS,
    minSearchChars: Int = MIN_SEARCH_CHARS,
    onCleared: (() -> Unit)? = null,
) {
    // The text shown in the field (typed keyword, or the selected name).
    var query by remember { mutableStateOf(selectedLedger?.name.orEmpty()) }
    // The value we actually debounce/search on — only changed by user typing, so
    // programmatically setting the field on selection never re-triggers a search.
    var searchKey by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<LedgerDropdownItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    // Reflect an externally set / cleared selection in the field text.
    LaunchedEffect(selectedLedger) {
        query = selectedLedger?.title.orEmpty()
        searchKey = ""
        expanded = false
    }

    // Debounced search: LaunchedEffect cancels the previous run whenever the key
    // changes, so rapid typing collapses into a single call after [debounceMs].
    LaunchedEffect(searchKey) {
        val keyword = searchKey.trim()
        // Below the threshold there is nothing to do — and crucially isSearching
        // stays false, so the field shows the search icon rather than a spinner
        // that would never resolve.
        if (keyword.length < minSearchChars) {
            results = emptyList()
            isSearching = false
            searchError = null
            return@LaunchedEffect
        }
        isSearching = true
        searchError = null
        delay(debounceMs)
        when (val outcome = searchLedgers(keyword)) {
            is Resource.Success -> {
                results = outcome.data
                isSearching = false
                searchError = null
            }

            is Resource.Error -> {
                results = emptyList()
                isSearching = false
                searchError = outcome.message
            }

            Resource.Loading -> Unit
        }
    }

    val menuVisible = enabled && expanded && searchKey.isNotBlank()

    ExposedDropdownMenuBox(
        expanded = menuVisible,
        onExpandedChange = { if (enabled) expanded = it && searchKey.isNotBlank() },
        modifier = modifier,
    ) {
        FieldFrame(
            label = label,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = enabled)
                .fillMaxWidth(),
            trailingIcon = {
                if (isSearching) {
                    AppLoader(
                        modifier = Modifier.size(20.dp),
                    )
                } else if (query.isNotEmpty() && enabled && onCleared != null) {
                    // Clear: empties the box, and the selection too when the
                    // caller listens. Same 48dp target and edge nudge as
                    // [PasswordToggle].
                    IconButton(
                        onClick = {
                            query = ""
                            searchKey = ""
                            results = emptyList()
                            expanded = false
                            onCleared?.invoke()
                        },
                        modifier = Modifier.offset(x = 12.dp),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        ) {
            FieldTextInput(
                value = query,
                onValueChange = {
                    query = it
                    searchKey = it
                    expanded = true
                },
                placeholder = placeholder,
                enabled = enabled,
            )
        }

        errorMessage?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp),
            )
        }

        ExposedDropdownMenu(
            expanded = menuVisible,
            onDismissRequest = { expanded = false },
            shape = AppMenuShape,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = MenuDefaults.ShadowElevation,
            border = appMenuBorder(),
        ) {
            when {
                // Ahead of the empty branch: too few characters mean "keep typing",
                // not "no ledger found".
                searchKey.trim().length < minSearchChars -> AppMenuInfoRow {
                    Text(
                        text = "Type at least $minSearchChars characters",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                isSearching -> AppMenuInfoRow {
                    AppLoader(
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Searching…", style = MaterialTheme.typography.bodyMedium)
                }

                searchError != null -> AppMenuInfoRow {
                    Text(
                        text = searchError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                results.isEmpty() -> AppMenuInfoRow {
                    Text(
                        text = "No ledger found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> results.forEachIndexed { index, item ->
                    // Name (code) on line 1; then father / mobile / address when
                    // the party has them — the web's multiline party row.
                    AppMenuOption(
                        label = item.title,
                        detailLines = item.detailLines,
                        selected = item.id == selectedLedger?.id,
                        showDivider = index < results.lastIndex,
                        onClick = {
                            expanded = false
                            searchKey = ""          // stop searching + hide menu
                            query = item.title      // show only the name + code
                            results = emptyList()
                            onLedgerSelected(item)
                        },
                    )
                }
            }
        }
    }
}
