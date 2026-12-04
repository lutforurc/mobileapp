package com.example.cashbookbd.ui.legacy

import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.cashbookbd.ui.components.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.example.cashbookbd.data.repository.LegacyArchive
import com.example.cashbookbd.data.repository.LegacyArchives
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.Permissions

/**
 * "Old Software" — lists the archived-ERP screens the signed-in user can
 * open. Each archive answers to its own permission (`legacy.record.view` /
 * `legacy.old.record.view`), so a company that only ever migrated once shows
 * a single row.
 */
@Composable
fun LegacyHomeScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sessionManager = remember { ServiceLocator.provideSessionManager(context) }
    val sessionState by sessionManager.state.collectAsStateWithLifecycle()

    val archives = LegacyArchives.all.filter { Permissions.hasAny(sessionState.permissions, listOf(it.permission)) }

    AuthenticatedShell(
        title = "Old Software",
        currentRoute = Routes.LEGACY_HOME,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        if (archives.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "You don't have access to any old system's records.",
                    color = MaterialTheme.appColors.textOnScreenMuted,
                    textAlign = TextAlign.Center,
                )
            }
            return@AuthenticatedShell
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(archives) { archive ->
                ArchiveRow(
                    archive = archive,
                    onClick = { navController.navigate(Routes.legacySearch(archive)) },
                )
            }
            // The old shop's own cash and bank accounts, read-only like the
            // records above, on its own key as on the web.
            if (Permissions.has(sessionState.permissions, "legacy.accounts.view")) {
                item {
                    com.example.cashbookbd.ui.companyscheme.ParityMenuRow("Old ERP Account") {
                        navController.navigate(com.example.cashbookbd.navigation.ParityRoutes.LEGACY_ACCOUNTS)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveRow(archive: LegacyArchive, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = archive.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
