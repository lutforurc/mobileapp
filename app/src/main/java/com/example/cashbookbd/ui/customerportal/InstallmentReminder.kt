package com.example.cashbookbd.ui.customerportal

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.cashbookbd.MainActivity
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.withAppLanguage
import com.example.cashbookbd.data.repository.PortalInstallment
import com.example.cashbookbd.data.repository.PortalResult
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.reports.model.SimpleDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar

/** An installment close to its date. [key] names this reminder, so each is given once. */
internal data class DueSoon(val item: PortalInstallment, val daysLeft: Int) {
    // Three reminders: 3 days before (or 2, if the phone was off), the day before, the day itself.
    val key: String get() = listOf(item.invoiceNo, item.number, item.dueDate, if (daysLeft >= 2) 3 else daysLeft).joinToString("|")
}

/** What is still owed and falls due from [today] to three days on, the nearest first. */
internal fun dueSoon(installments: List<PortalInstallment>, today: SimpleDate): List<DueSoon> =
    installments.mapNotNull { item ->
        val due = SimpleDate.fromDisplay(item.dueDate) ?: return@mapNotNull null
        (0..3).firstOrNull { today.plusDays(it) == due }?.takeIf { item.due > 0 }?.let { DueSoon(item, it) }
    }.sortedBy { it.daysLeft }

/**
 * Tells a signed-in customer that an installment is near. The phone itself asks
 * the server a few times a day (Android's JobScheduler), so what was paid at the
 * shop is never asked for, and neither Firebase nor a server change is needed.
 */
object InstallmentReminder {
    const val EXTRA_OPEN_INSTALLMENTS = "open_installments"
    private const val JOB_ID = 7301
    private const val NOTIFICATION_ID = 7301
    private const val CHANNEL = "installment_reminder"
    private const val PREFS = "cashbook_installment_reminders"
    private const val KEY_SENT = "sent"
    private const val EVERY_MS = 6 * 60 * 60 * 1000L

    fun start(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java) ?: return
        // Scheduling again would start its six hours afresh.
        if (jobs.getPendingJob(JOB_ID) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, InstallmentReminderJob::class.java))
                .setPeriodic(EVERY_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build(),
        )
    }

    /** The customer signed out: nothing more about their account on this phone. */
    fun stop(context: Context) {
        context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        prefs(context).edit().clear().apply()
    }

    internal suspend fun check(context: Context) {
        when (val result = ServiceLocator.provideCustomerPortalRepository(context).account()) {
            is PortalResult.Ok -> remind(context, dueSoon(result.data.installments, SimpleDate.today()))
            PortalResult.Expired -> stop(context)
            else -> Unit // No answer: the next round asks again.
        }
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() is false without it.
    private fun remind(context: Context, near: List<DueSoon>) {
        val manager = NotificationManagerCompat.from(context)
        // Paid since the last reminder: it must not go on asking.
        if (near.isEmpty()) return manager.cancel(NOTIFICATION_ID)
        val sent = prefs(context).getStringSet(KEY_SENT, null).orEmpty()
        val keys = near.map { it.key }.toSet()
        if (sent.containsAll(keys) || !manager.areNotificationsEnabled()) return

        val text = context.withAppLanguage()
        LocalDigits.setBangla(text.resources.configuration.locales.get(0).language == "bn")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, text.getString(R.string.portal_reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val lines = near.map {
            text.getString(
                R.string.portal_reminder_line,
                LocalDigits.of(it.item.number), AmountFormat.format(it.item.due), DateFormat.branch(it.item.dueDate),
            )
        }
        val title = when (val days = near.first().daysLeft) {
            0 -> text.getString(R.string.portal_reminder_today)
            1 -> text.getString(R.string.portal_reminder_tomorrow)
            else -> text.getString(R.string.portal_reminder_days, LocalDigits.of(days.toString()))
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_INSTALLMENTS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_trx_date)
                .setContentTitle(title)
                .setContentText(lines.first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
                .setContentIntent(open)
                .setAutoCancel(true)
                // At night it waits on the screen without a sound.
                .setSilent(Calendar.getInstance().get(Calendar.HOUR_OF_DAY) !in 8..20)
                .build(),
        )
        // Only the ones still near are remembered, so the list never grows.
        val nearItems = near.map { it.key.substringBeforeLast('|') }.toSet()
        prefs(context).edit().putStringSet(KEY_SENT, sent.filter { it.substringBeforeLast('|') in nearItems }.toSet() + keys).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

class InstallmentReminderJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            try {
                InstallmentReminder.check(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return true
    }
}
