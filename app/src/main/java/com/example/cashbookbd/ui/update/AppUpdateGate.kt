package com.example.cashbookbd.ui.update

import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.CardShape
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.brand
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
        // UNDISPATCHED: the try is entered before launch returns, so a scope
        // cancelled right away still runs the finally that resets `checking`.
        scope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            try {
                // One more try a few seconds on: the first can fail while the app starts.
                val info = repository.check()
                    ?: run { kotlinx.coroutines.delay(5_000); repository.check() }
                    ?: return@launch
                AppUpdateState.lastCheckAt = now
                AppUpdateState.prompt.value =
                    decideUpdatePrompt(info, BuildConfig.VERSION_CODE, repository.laterCode)
            } finally {
                AppUpdateState.checking = false
            }
        }
    }

    val p = prompt
    if (p is UpdatePrompt.Mandatory) {
        BackHandler(enabled = true) { /* blocked on purpose */ }
        MandatoryUpdateScreen(p.info) { openStore(context, p.info.storeUrl) }
        return
    }
    // One call site for content(): the optional dialog opening or closing must
    // not dispose and rebuild the navigation (back stack, half-filled forms).
    content()
    if (p is UpdatePrompt.Optional) {
        val info = p.info
        val close = { AppUpdateState.prompt.value = UpdatePrompt.None }
        // Back / tap outside counts as "Later", same as the button.
        val later = {
            repository.laterCode = info.latestVersionCode ?: 0
            close()
        }
        Dialog(onDismissRequest = later, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            UpdateCard(
                info = info,
                title = stringResource(R.string.app_update_title),
                message = stringResource(R.string.app_update_message, info.latestVersionName.orEmpty()),
                modifier = Modifier.padding(horizontal = 28.dp),
                onUpdate = {
                    close()
                    openStore(context, info.storeUrl)
                },
                onLater = later,
            )
        }
    }
}

@Composable
private fun MandatoryUpdateScreen(info: AppVersionInfo, onUpdate: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(MaterialTheme.brand.gradient))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        UpdateCard(
            info = info,
            title = stringResource(R.string.app_update_required_title),
            message = stringResource(R.string.app_update_required_message, info.latestVersionName.orEmpty()),
            onUpdate = onUpdate,
            onLater = null,
        )
    }
}

/** Gradient header (icon, title, old -> new version) over the message, notes and buttons. */
@Composable
private fun UpdateCard(
    info: AppVersionInfo,
    title: String,
    message: String,
    onUpdate: () -> Unit,
    onLater: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val brand = MaterialTheme.brand
    val primary = MaterialTheme.colorScheme.primary
    Card(
        modifier = modifier.fillMaxWidth().widthIn(max = 420.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(brand.gradient))
                .padding(vertical = 24.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(brand.onGradient.copy(alpha = 0.18f))
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(brand.onGradient),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = primary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = brand.onGradient,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(brand.onGradient.copy(alpha = 0.18f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge, color = brand.onGradient.copy(alpha = 0.8f))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = brand.onGradient,
                    modifier = Modifier.padding(horizontal = 6.dp).size(16.dp),
                )
                Text(
                    info.latestVersionName.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = brand.onGradient,
                )
            }
        }
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.muted(),
                textAlign = TextAlign.Center,
            )
            notesFor(context, info)?.let { notes ->
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(SmallShape)
                        .background(primary.asTint())
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.app_update_whats_new),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = stringResource(R.string.app_update_button),
                onClick = onUpdate,
                icon = Icons.Rounded.Download,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onLater != null) {
                Spacer(Modifier.height(4.dp))
                LinkButton(text = stringResource(R.string.app_update_later), onClick = onLater)
            }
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
