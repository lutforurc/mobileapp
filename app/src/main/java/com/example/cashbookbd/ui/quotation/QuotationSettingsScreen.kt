package com.example.cashbookbd.ui.quotation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.quotation.QuotationMenu
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.LogoutOnExpiry
import com.example.cashbookbd.ui.reports.SnackOnMessage
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/**
 * Quotation Settings (web QuotationSettings): how long a new quotation stays
 * valid, and the terms it starts with. Per branch. GET/POST quotation/settings.
 */
@Composable
fun QuotationSettingsScreen(navController: NavHostController, onLogout: () -> Unit) {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var days by remember { mutableStateOf("15") }
    var terms by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var expired by remember { mutableStateOf(false) }
    LogoutOnExpiry(expired, { expired = false }, onLogout)
    SnackOnMessage(message, snackbar) { message = null }

    LaunchedEffect(Unit) {
        when (val r = api.get("quotation/settings")) {
            is Resource.Success -> {
                val s = r.data.jPayload()
                days = (s.jInt("validity_days") ?: 15).toString()
                terms = s.jStr("terms")
            }
            is Resource.Error -> { message = r.message; expired = r.isUnauthorized }
            Resource.Loading -> Unit
        }
        loading = false
    }

    val save: () -> Unit = save@{
        val value = days.trim().toIntOrNull()
        if (value == null || value !in 1..365) {
            message = "Validity must be between 1 and 365 days."
            return@save
        }
        saving = true
        scope.launch {
            val body = JsonObject().apply {
                addProperty("validity_days", value)
                addProperty("terms", terms)
            }
            when (val r = api.post("quotation/settings", body)) {
                is Resource.Success -> message = "Quotation settings saved."
                is Resource.Error -> { message = r.message; expired = r.isUnauthorized }
                Resource.Loading -> Unit
            }
            saving = false
        }
    }

    AuthenticatedShell(title = "Quotation Settings", currentRoute = QuotationMenu.ROUTE_HOME, navController = navController, onLogout = onLogout) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "For this branch: how many days a new quotation stays valid, and the terms every new quotation starts with.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                AppTextField(
                    value = days,
                    onValueChange = { days = it.filter(Char::isDigit) },
                    label = "Validity (days)",
                    keyboardType = KeyboardType.Number,
                    enabled = !loading,
                )
                AppTextField(
                    value = terms,
                    onValueChange = { terms = it },
                    label = "Default Terms & Conditions",
                    multiline = true,
                    enabled = !loading,
                )
                PrimaryButton(
                    text = "Save",
                    onClick = save,
                    isLoading = saving,
                    enabled = !saving && !loading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
}
