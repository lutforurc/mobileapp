package com.example.cashbookbd.ui.invoice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.Card
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.delay

/**
 * A text box that offers what was typed in it before (the web invoice forms'
 * `<datalist>` on Vehicle Number and Notes): 250 ms after typing stops it asks
 * [path] (`trading/sales|purchase|combined/suggestions`) with `field` and `q`,
 * and lists up to five matches under the box; a tap fills the box.
 */
@Composable
fun SuggestTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    path: String,
    field: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
) {
    val context = LocalContext.current
    val repository = remember { ServiceLocator.provideInvoiceRepository(context.applicationContext) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    // The value a tap just filled in: no list for it until the user types again.
    var picked by remember { mutableStateOf<String?>(null) }
    // Only what the user types asks the server; a value set by the form does not.
    var typed by remember { mutableStateOf(false) }

    LaunchedEffect(value, typed) {
        if (!typed || value.isBlank() || value == picked) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        suggestions = repository.fetchSuggestions(path, field, value)
            // The box already says it: nothing to offer.
            .filter { it != value }
    }

    Column(modifier = modifier) {
        AppTextField(
            value = value,
            onValueChange = {
                typed = true
                picked = null
                onValueChange(it)
            },
            label = label,
            enabled = enabled,
            imeAction = imeAction,
            modifier = Modifier.fillMaxWidth(),
        )
        if (suggestions.isNotEmpty() && enabled) {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    suggestions.take(5).forEachIndexed { index, suggestion ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.appColors.divider)
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    picked = suggestion
                                    suggestions = emptyList()
                                    onValueChange(suggestion)
                                }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
