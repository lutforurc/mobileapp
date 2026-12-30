package com.example.cashbookbd.ui.customer

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.window.DialogProperties
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.CustomerRepository
import com.example.cashbookbd.data.repository.CustomerRow
import com.example.cashbookbd.data.repository.TransactionRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import kotlinx.coroutines.launch

private const val DUES_PER_PAGE = 50

/** A typed receipt; the party rides along so it survives a page change. */
data class DueEntry(val row: CustomerRow, val amount: String = "", val remarks: String = "")

/** Web Transaction → Due Collection: those who owe, a page at a time, saved together. */
class DueCollectionViewModel(
    private val customers: CustomerRepository,
    private val transactions: TransactionRepository,
) : ViewModel() {
    var rows by mutableStateOf<List<CustomerRow>>(emptyList())
        private set
    var entries by mutableStateOf<Map<String, DueEntry>>(emptyMap())
        private set
    var search by mutableStateOf("")
    var page by mutableStateOf(1)
        private set
    var lastPage by mutableStateOf(1)
        private set
    var loading by mutableStateOf(true)
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var sessionExpired by mutableStateOf(false)
        private set

    private var applied = ""

    val picked: List<DueEntry>
        get() = entries.values.filter { (it.amount.toDoubleOrNull() ?: 0.0) > 0 }

    init {
        load(1)
    }

    fun find() {
        applied = search.trim()
        load(1)
    }

    fun load(target: Int) {
        loading = true
        viewModelScope.launch {
            when (val result = customers.loadCustomers(target, DUES_PER_PAGE, applied, duesOnly = true)) {
                is Resource.Success -> {
                    // A server without the dues filter sends everyone; keep only those who owe.
                    rows = result.data.rows.filter { it.balance > 0 && it.coa4Id.isNotBlank() }
                    page = target
                    lastPage = result.data.lastPage.coerceAtLeast(1)
                }
                is Resource.Error -> {
                    message = result.message
                    sessionExpired = sessionExpired || result.isUnauthorized
                }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }

    fun edit(row: CustomerRow, change: (DueEntry) -> DueEntry) {
        entries = entries + (row.id to change(entries[row.id] ?: DueEntry(row)))
    }

    /** One voucher each, one at a time; a saved amount is cleared at once, so a retry posts only the rest. */
    fun save() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            var saved = 0
            var failure: String? = null
            for (entry in picked) {
                when (val result = transactions.receiveDue(entry.row.coa4Id, entry.row.name, entry.amount, entry.remarks)) {
                    is Resource.Success -> {
                        saved++
                        entries = entries - entry.row.id
                    }
                    is Resource.Error -> {
                        failure = "${entry.row.name}: ${result.message}"
                        sessionExpired = sessionExpired || result.isUnauthorized
                    }
                    Resource.Loading -> Unit
                }
                if (sessionExpired) break
            }
            message = failure ?: "Receipts saved: $saved"
            saving = false
            load(page)
        }
    }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                DueCollectionViewModel(
                    ServiceLocator.provideCustomerRepository(context.applicationContext),
                    ServiceLocator.provideTransactionRepository(context.applicationContext),
                )
            }
        }
    }
}

@Composable
fun DueCollectionScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    viewModel: DueCollectionViewModel = viewModel(factory = DueCollectionViewModel.provideFactory(LocalContext.current)),
) {
    var confirming by remember { mutableStateOf(false) }
    val picked = viewModel.picked
    val total = picked.sumOf { it.amount.toDouble() }

    LaunchedEffect(viewModel.sessionExpired) { if (viewModel.sessionExpired) onLogout() }

    AuthenticatedShell(
        title = "Due Collection",
        currentRoute = Routes.TRANSACTION_DUE_COLLECTION,
        navController = navController,
        onLogout = onLogout,
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = ScreenGutter)) {
            AppTextField(value = viewModel.search, onValueChange = { viewModel.search = it }, label = "Name or mobile…", modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.field), horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                SecondaryButton(text = "Search", onClick = viewModel::find, modifier = Modifier.weight(1f))
                PrimaryButton(
                    text = "Save",
                    onClick = { confirming = true },
                    enabled = picked.isNotEmpty(),
                    isLoading = viewModel.saving,
                    modifier = Modifier.weight(1f),
                )
            }
            if (picked.isNotEmpty()) Text("${picked.size} / ${AmountFormat.format(total)}", fontWeight = FontWeight.SemiBold)
            viewModel.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            when {
                viewModel.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingState() }
                viewModel.rows.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) { Text("No dues found") }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewModel.rows, key = { it.id }) { row ->
                        val entry = viewModel.entries[row.id]
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(row.name, fontWeight = FontWeight.SemiBold)
                                Text("${row.mobile.ifBlank { "-" }}  •  ${AmountFormat.format(row.balance)}")
                                AppTextField(
                                    value = entry?.amount.orEmpty(),
                                    onValueChange = { v -> viewModel.edit(row) { it.copy(amount = v) } },
                                    label = "Receive",
                                    keyboardType = KeyboardType.Decimal,
                                    enabled = !viewModel.saving,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                AppTextField(
                                    value = entry?.remarks.orEmpty(),
                                    onValueChange = { v -> viewModel.edit(row) { it.copy(remarks = v) } },
                                    label = "Notes",
                                    enabled = !viewModel.saving,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                )
                            }
                        }
                    }
                    if (viewModel.lastPage > 1) item {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            TextButton(onClick = { viewModel.load(viewModel.page - 1) }, enabled = viewModel.page > 1) { Text("Previous") }
                            Text("${viewModel.page} / ${viewModel.lastPage}")
                            TextButton(onClick = { viewModel.load(viewModel.page + 1) }, enabled = viewModel.page < viewModel.lastPage) { Text("Next") }
                        }
                    }
                }
            }
        }
    }

    if (confirming) {
        AlertDialog(
            // Every pop-up the screen's full width, square (owner, 30 Dec 2026).
            properties = DialogProperties(usePlatformDefaultWidth = false),
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth(),
            onDismissRequest = { confirming = false },
            title = { Text("Save these receipts?") },
            text = { Text("${picked.size} / ${AmountFormat.format(total)}") },
            confirmButton = { TextButton(onClick = { confirming = false; viewModel.save() }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

/** The Customers list's Receive: one party's receipt. */
@Composable
fun ReceiveDueDialog(row: CustomerRow, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val context = LocalContext.current
    val repository = remember { ServiceLocator.provideTransactionRepository(context.applicationContext) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(

        // Every pop-up the screen's full width, square (owner, 30 Dec 2026).

        properties = DialogProperties(usePlatformDefaultWidth = false),

        shape = RectangleShape,

        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(row.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Balance: ${AmountFormat.format(row.balance)}")
                AppTextField(value = amount, onValueChange = { amount = it }, label = "Amount", keyboardType = KeyboardType.Decimal, modifier = Modifier.fillMaxWidth())
                if ((amount.toDoubleOrNull() ?: 0.0) > row.balance) {
                    Text("More than the balance; the rest is kept as advance", color = MaterialTheme.colorScheme.error)
                }
                AppTextField(value = remarks, onValueChange = { remarks = it }, label = "Notes", modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && (amount.toDoubleOrNull() ?: 0.0) > 0,
                onClick = {
                    saving = true
                    scope.launch {
                        when (val result = repository.receiveDue(row.coa4Id, row.name, amount, remarks)) {
                            is Resource.Success -> onSaved(result.data)
                            is Resource.Error -> error = result.message
                            Resource.Loading -> Unit
                        }
                        saving = false
                    }
                },
            ) { Text("Receive") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}
