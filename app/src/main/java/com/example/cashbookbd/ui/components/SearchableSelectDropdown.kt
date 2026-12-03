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
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.cashbookbd.ui.reports.model.SelectorOption
import kotlinx.coroutines.delay

/**
 * A self-contained searchable dropdown over [SelectorOption] — the generic twin
 * of [SearchableLedgerDropdown], used by report filters whose source searches
 * server-side (product, labour). It owns its own query/debounce/loading state and
 * simply asks the caller to run [search] and receive the chosen option.
 *
 * @param selected the current selection (drives the field text); null when none.
 * @param onSelected called with the chosen [SelectorOption].
 * @param search suspend search — typically a ViewModel call that hits the source's
 *   DDL endpoint with the typed keyword and returns a [Resource].
 * @param emptyText message shown when a search returns no rows.
 * @param minSearchChars characters required before searching (default [MIN_SEARCH_CHARS]).
 * @param onCleared called when the field's clear (x) is tapped; drop the selection
 *   here. Without it the x only empties the typed text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchableSelectDropdown(
    selected: SelectorOption?,
    onSelected: (SelectorOption) -> Unit,
    search: suspend (String) -> Resource<List<SelectorOption>>,
    modifier: Modifier = Modifier,
    label: String = "Search",
    placeholder: String = "Type to search…",
    emptyText: String = "No match found",
    debounceMs: Long = SEARCH_DEBOUNCE_MS,
    minSearchChars: Int = MIN_SEARCH_CHARS,
    onCleared: (() -> Unit)? = null,
) {
    var query by remember { mutableStateOf(selected?.label.orEmpty()) }
    var searchKey by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(selected) {
        query = selected?.label.orEmpty()
        searchKey = ""
        expanded = false
    }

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
        when (val outcome = search(keyword)) {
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

    val menuVisible = expanded && searchKey.isNotBlank()

    ExposedDropdownMenuBox(
        expanded = menuVisible,
        onExpandedChange = { expanded = it && searchKey.isNotBlank() },
        modifier = modifier,
    ) {
        FieldFrame(
            label = label,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                .fillMaxWidth(),
            trailingIcon = {
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (query.isNotEmpty() && onCleared != null) {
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
                // not "no match found".
                searchKey.trim().length < minSearchChars -> AppMenuInfoRow {
                    Text(
                        text = "Type at least $minSearchChars characters",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                isSearching -> AppMenuInfoRow {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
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
                        text = emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> results.forEachIndexed { index, item ->
                    AppMenuOption(
                        label = item.label,
                        sublabel = item.sublabel,
                        selected = item.id == selected?.id,
                        showDivider = index < results.lastIndex,
                        onClick = {
                            expanded = false
                            searchKey = ""
                            query = item.label
                            results = emptyList()
                            onSelected(item)
                        },
                    )
                }
            }
        }
    }
}
