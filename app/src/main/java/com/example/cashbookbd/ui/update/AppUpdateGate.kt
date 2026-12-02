package com.example.cashbookbd.ui.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.BuildConfig
import com.example.cashbookbd.R
import com.example.cashbookbd.data.remote.dto.AppVersionInfo
import com.example.cashbookbd.data.repository.UpdatePrompt
import com.example.cashbookbd.data.repository.decideUpdatePrompt
import com.example.cashbookbd.data.repository.isCheckDue
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.muted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Process-wide, so an activity recreate (language switch) keeps a mandatory block up. */
private object AppUpdateState {
    val prompt = MutableStateFlow<UpdatePrompt>(UpdatePrompt.None)
    @Volatile var lastCheckAt = 0L
    @Volatile var checking = false
}

/**
 * Asks the server whether this build is still current, on every resume subject
 * to [isCheckDue]. Optional → a dialog over [content]; mandatory → [content] is
 * not composed at all (no navigation) and Back does nothing. A failed check
 * leaves things as they were, so offline the app runs.
 */
@Composable
fun AppUpdateGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val repository = remember { ServiceLocator.provideAppVersionRepository(context) }
    val scope = rememberCoroutineScope()
    val prompt by AppUpdateState.prompt.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = System.currentTimeMillis()
        val mandatory = AppUpdateState.prompt.value is UpdatePrompt.Mandatory
        if (AppUpdateState.checking || !isCheckDue(now, AppUpdateState.lastCheckAt, mandatory)) {
            return@LifecycleEventEffect
        }
        AppUpdateState.checking = true
        scope.launch {
            try {
                val info = repository.check() ?: return@launch
                AppUpdateState.lastCheckAt = now
                AppUpdateState.prompt.value =
                    decideUpdatePrompt(info, BuildConfig.VERSION_CODE, repository.laterCode)
            } finally {
                AppUpdateState.checking = false
            }
        }
    }

    when (val p = prompt) {
        is UpdatePrompt.Mandatory -> {
            BackHandler(enabled = true) { /* blocked on purpose */ }
            MandatoryUpdateScreen(p.info) { openStore(context, p.info.storeUrl) }
        }
        is UpdatePrompt.Optional -> {
            content()
            val info = p.info
            AlertDialog(
                onDismissRequest = { AppUpdateState.prompt.value = UpdatePrompt.None },
                title = { Text(stringResource(R.string.app_update_title)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(stringResource(R.string.app_update_message, info.latestVersionName.orEmpty()))
                        notesFor(context, info)?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        AppUpdateState.prompt.value = UpdatePrompt.None
                        openStore(context, info.storeUrl)
                    }) { Text(stringResource(R.string.app_update_button)) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        repository.laterCode = info.latestVersionCode ?: 0
                        AppUpdateState.prompt.value = UpdatePrompt.None
                    }) { Text(stringResource(R.string.app_update_later)) }
                },
            )
        }
        UpdatePrompt.None -> content()
    }
}

@Composable
private fun MandatoryUpdateScreen(info: AppVersionInfo, onUpdate: () -> Unit) {
    val context = LocalContext.current
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_update_required_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.app_update_required_message, info.latestVersionName.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.muted(),
                textAlign = TextAlign.Center,
            )
            notesFor(context, info)?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(28.dp))
            PrimaryButton(
                text = stringResource(R.string.app_update_button),
                onClick = onUpdate,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The notes in the UI's language, falling back to the other one. */
private fun notesFor(context: Context, info: AppVersionInfo): String? {
    val bangla = context.resources.configuration.locales.get(0).language == "bn"
    val first = if (bangla) info.notesBn else info.notesEn
    val second = if (bangla) info.notesEn else info.notesBn
    return first?.takeIf { it.isNotBlank() } ?: second?.takeIf { it.isNotBlank() }
}

/** Play Store app first; then the server's store_url; then the Play web page. */
private fun openStore(context: Context, storeUrl: String?) {
    val id = context.packageName
    val targets = listOfNotNull(
        "market://details?id=$id",
        storeUrl?.takeIf { it.isNotBlank() },
        "https://play.google.com/store/apps/details?id=$id",
    )
    for (target in targets) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
}
