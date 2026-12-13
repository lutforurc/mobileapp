package com.example.cashbookbd.ui.subscription

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.subscription.model.CurrentSubscription
import com.example.cashbookbd.ui.subscription.model.SubscriptionPlan
import java.util.Calendar

/** The plans and their prices, for someone who has to decide how much to send. */
@Composable
fun PlanPriceList() {
    val context = LocalContext.current
    val plans by produceState(emptyList<SubscriptionPlan>()) {
        val result = ServiceLocator.provideSubscriptionRepository(context).getPlans()
        if (result is Resource.Success) value = result.data
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plans.forEach { plan ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(plan.name, style = MaterialTheme.typography.titleSmall)
                        plan.maxUsers?.let { Text(stringResource(R.string.plan_users, it), style = MaterialTheme.typography.bodySmall) }
                    }
                    Text("${plan.currency} ${AmountFormat.format(plan.price)} / ${plan.billingInterval.replace('_', ' ')}")
                }
            }
        }
    }
}

/**
 * Days until the subscription runs out, or null when there is nothing to say:
 * a trial counts down its whole length, a paid plan only its last week.
 */
fun subscriptionDaysLeft(current: CurrentSubscription, today: Calendar = Calendar.getInstance()): Int? {
    val trial = current.status == "trialing"
    val ends = (if (trial && current.trialEndAt.isNotBlank()) current.trialEndAt else current.endDate).take(10)
    val (y, m, d) = ends.split("-").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 } ?: return null
    fun day(year: Int, month: Int, date: Int) = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).run {
        clear()
        set(year, month, date)
        timeInMillis / 86_400_000L
    }
    val left = (day(y, m - 1, d) - day(today[Calendar.YEAR], today[Calendar.MONTH], today[Calendar.DAY_OF_MONTH])).toInt()
    return left.takeIf { current.accessState == "full" && it >= 0 && (trial || it <= 7) }
}

/** The line at the top of the dashboard before a subscription runs out. */
@Composable
fun SubscriptionDaysLeft() {
    val context = LocalContext.current
    val current by produceState<CurrentSubscription?>(null) {
        val result = ServiceLocator.provideSubscriptionRepository(context).getCurrent()
        if (result is Resource.Success) value = result.data
    }
    val plan = current ?: return
    // Past the end date but inside the grace window the app still works; say so.
    val graceLeft = plan.graceDaysLeft.takeIf { plan.accessState == "grace" }
    val left = subscriptionDaysLeft(plan)
    val line = when {
        graceLeft != null -> stringResource(R.string.subscription_grace_left, graceLeft)
        left != null -> stringResource(R.string.subscription_days_left, left) +
            (plan.graceDays?.takeIf { it > 0 }?.let { " + " + stringResource(R.string.subscription_grace_days, it) } ?: "")
        else -> return
    }
    Text(
        text = "${plan.planName} — $line",
        color = Color.White,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().background(Color(0xFFB91C1C)).padding(horizontal = 16.dp, vertical = 6.dp),
    )
}
