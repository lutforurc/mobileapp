package com.example.cashbookbd.ui.subscription

import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.LoadingOverlay
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.subscription.model.SubscriptionPlan
import java.text.DecimalFormat


/** Pricing: the purchasable plans as cards (price, trial, quotas, features). */
@Composable
fun PricingScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubscriptionViewModel = viewModel(
        factory = SubscriptionViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadPlans() }
    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val currentPlanId by androidx.compose.runtime.produceState("") {
        val result = com.example.cashbookbd.di.ServiceLocator.provideSubscriptionRepository(context).getCurrent()
        if (result is com.example.cashbookbd.core.Resource.Success) value = result.data?.planId.orEmpty()
    }

    AuthenticatedShell(
        title = "Pricing",
        currentRoute = Routes.SUBSCRIPTION,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                // First load only: coming back to the screen keeps the plans up under the overlay.
                state.isLoading && state.plans.isEmpty() -> Center { LoadingState() }
                state.error != null -> Center {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(text = "Retry", onClick = viewModel::loadPlans)
                    }
                }
                state.plans.isEmpty() -> Center {
                    Text("No plans available.", color = MaterialTheme.appColors.textOnScreenMuted)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Every feature any plan has, so a card also says what it lacks.
                    val allFeatures = state.plans.flatMap { it.features }.map { it.name }.distinct()
                    items(state.plans) { PlanCard(it, allFeatures, isCurrent = it.id == currentPlanId) }
                }
            }
            LoadingOverlay(state.isLoading && state.plans.isNotEmpty())
        }
    }
}

@Composable
private fun PlanCard(plan: SubscriptionPlan, allFeatures: List<String>, isCurrent: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = if (isCurrent) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isCurrent) Pill("Current Plan")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = AppFontWeight.Bold, modifier = Modifier.weight(1f))
                if (plan.billingInterval.isNotBlank()) Pill(plan.billingInterval.replace('_', ' '))
            }
            Text(
                text = "${plan.currency} ${com.example.cashbookbd.core.AmountFormat.format(plan.price, if (plan.price % 1.0 == 0.0) 0 else 2)}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (plan.trialDays > 0) {
                Text("Trial: ${plan.trialDays} days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (plan.description.isNotBlank()) {
                Text(plan.description, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.appColors.divider)
            Spacer(Modifier.height(4.dp))

            QuotaRow("Employees", plan.maxEmployees)
            QuotaRow("Customers", plan.maxCustomers)
            QuotaRow("Products", plan.maxProducts)
            QuotaRow("Users", plan.maxUsers)
            QuotaRow("Branches", plan.maxBranches)
            QuotaRow("Transactions / month", plan.maxTransactionsPerMonth)
            if (plan.supportTime.isNotBlank()) {
                QuotaText("Support Time", plan.supportTime)
            }

            if (allFeatures.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                val included = plan.features.filter { it.enabled }.map { it.name }.toSet()
                allFeatures.forEach { name ->
                    val yes = name in included
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (yes) "✓" else "✗", color = if (yes) MaterialTheme.appColors.success else MaterialTheme.colorScheme.error)
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (yes) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** A quota line; a null limit reads as "Unlimited" (matching the web). */
@Composable
private fun QuotaRow(label: String, value: Int?) = QuotaText(label, value?.toString() ?: "Unlimited")

@Composable
private fun QuotaText(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = AppFontWeight.SemiBold)
    }
}

@Composable
private fun Pill(text: String) {
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, PillShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { content() }
}
