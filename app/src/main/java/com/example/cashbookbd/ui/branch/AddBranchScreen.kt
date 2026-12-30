package com.example.cashbookbd.ui.branch

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.components.AppDialog
import androidx.compose.foundation.layout.heightIn

import androidx.compose.material3.HorizontalDivider

import androidx.compose.ui.text.font.FontWeight

import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.components.AppStepBar
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.DropdownAnchorField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * Creates or edits a branch, depending on whether [branchId] is given.
 *
 * Laid out as the web's four-step wizard — Basic Info, Print Setup, Invoice
 * Setup, Feature Controls — with the fields for each step taken from
 * [BranchForm]. Required fields are spread across steps, so Save stays enabled
 * only once all of them are filled, wherever they live.
 *
 * Editing loads the branch's other settings and posts them back untouched (see
 * [com.example.cashbookbd.data.repository.BranchRepository.update]).
 */
@Composable
fun AddBranchScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    branchId: String? = null,
    viewModel: AddBranchViewModel = viewModel(
        key = branchId ?: "add",
        factory = AddBranchViewModel.provideFactory(LocalContext.current, branchId),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Owner-only switches (user 1), as the web's AddBranch hides them.
    val ownerContext = LocalContext.current
    val sessionSettings = remember {
        com.example.cashbookbd.di.ServiceLocator.provideSessionManager(ownerContext).state.value.settings
    }
    val isOwner = sessionSettings?.userId == 1L
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onErrorShown()
    }

    // Saved: hand the confirmation to the list, which reloads and shows it.
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.set(Routes.CREATED_MESSAGE, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        title = state.screenTitle,
        currentRoute = Routes.ADMIN,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        state.branchQuotaFull?.let { (limit, used) ->
            PlanLimitReached(
                message = "Your subscription branch limit has been reached. Upgrade the plan or disable a branch to add a new one.",
                limit = limit,
                used = used,
                onMyPlan = { navController.navigate(Routes.SUBSCRIPTION_MY_PLAN) },
                onSubmitPayment = { navController.navigate(Routes.PAYMENT_SUBMIT) },
            )
            return@AuthenticatedShell
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                AppStepBar(
                    steps = state.steps.map { it.title },
                    currentStep = state.currentStep,
                    onStepClick = viewModel::goToStep,
                )

                // A scroll position per step, so each step opens at its top
                // instead of wherever the last one was left.
                val stepScroll = androidx.compose.runtime.key(state.currentStep) { rememberScrollState() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(stepScroll)
                        .padding(horizontal = ScreenGutter, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.field),
                ) {
                    Text(
                        text = state.step.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )

                    if (state.optionsError != null) {
                        Text(
                            text = state.optionsError!!,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LinkButton(
                            text = "Retry",
                            onClick = viewModel::load,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }

                    if (state.step.title == LANGUAGE_STEP_TITLE) {
                        BranchLanguageStep(state, viewModel)
                    } else if (state.step.title == FACE_STEP_TITLE) {
                        BranchFaceStep(state, viewModel)
                    } else {
                    state.step.fields.forEachIndexed { fieldIndex, field ->
                        if (field.ownerOnly && !isOwner) return@forEachIndexed
                        // A section the web draws only for a saved branch (Payroll).
                        if (field.editOnly && !state.isEditing) return@forEachIndexed
                        // The Bangla boxes exist only while the company runs a
                        // local language, as the web's BilingualInput does.
                        if (field is BranchField.Text && field.localOnly && !state.localLanguageEnabled) {
                            return@forEachIndexed
                        }
                        val gate = field.visibleWhen
                        if (gate != null && !state.flag(gate)) return@forEachIndexed
                        when (field) {
                            is BranchField.Section -> SectionHeading(field.label, field.description)

                            is BranchField.Note -> if (!state.flag(field.hiddenWhen)) {
                                Text(
                                    text = field.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            BranchField.SalaryEngine -> if (state.salaryEngine.canManage) {
                                ToggleField(
                                    label = field.label,
                                    checked = state.salaryEngine.on,
                                    onChange = viewModel::onSalaryEngine,
                                    description = field.description,
                                    enabled = !state.salaryEngine.saving,
                                )
                            }

                            BranchField.ClearActions -> ClearActions(state, viewModel)

                            is BranchField.Text -> Field(
                                label = field.label,
                                value = state.text(field.key),
                                onChange = { viewModel.onValue(field.key, it) },
                                keyboard = field.keyboard,
                                multiline = field.multiline,
                                description = field.description,
                            )

                            is BranchField.Choice -> {
                                val options = state.options(field.source)
                                ChoiceField(
                                    label = field.label,
                                    options = options,
                                    selected = state.option(field.key, options),
                                    isLoading = state.isLoadingOptions,
                                    onSelected = { viewModel.onValue(field.key, it.id) },
                                    description = field.description,
                                )
                                if (field.key == "hotel_income_mode" && !state.hotelGuestReceivableReady) {
                                    FieldDescription(
                                        "Income at Settlement needs a Guest Receivable head, which this company does not have yet.",
                                    )
                                }
                            }

                            is BranchField.Toggle -> ToggleField(
                                label = field.label,
                                checked = state.flag(field.key),
                                onChange = { viewModel.onToggle(field.key, it) },
                                description = field.description,
                            )
                        }
                    }
                    }

                    // "Custom Image Pad" on a software-drawn head: the image the
                    // web's Pad Header Image takes, sent with the next save.
                    if (state.step.title == PRINT_STEP_TITLE &&
                        state.text("pad_heading_print") == CUSTOM_PAD &&
                        state.text("pad_print_mode") != "preprinted"
                    ) {
                        PadHeaderImage(state, viewModel)
                    }
                }

                StepActions(
                    state = state,
                    onPrevious = viewModel::previousStep,
                    onNext = viewModel::nextStep,
                    onSave = viewModel::save,
                )
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }

    // Named plainly, because the figures cannot be recovered here -- they have
    // to be keyed in again. What is left alone is said too, so nobody expects
    // the accounts to move.
    if (state.confirmClearOpening) {
        AppDialog(
            title = "Clear Opening Balances",
            confirmText = "Clear Opening",
            onConfirm = viewModel::clearOpening,
            onDismiss = viewModel::onClearOpeningDismissed,
            destructive = true,
        ) {
            Text(
                "Set every opening balance in this branch back to zero? " +
                    "Products and customers/suppliers both. The figures are not " +
                    "kept anywhere else, so they will have to be entered again.\n\n" +
                    "The journal and stock entries already posted are left as they are."
            )
        }
    }

    // Says plainly what survives: the vouchers are not erased, they stop
    // counting. That is the difference between this and a deletion, and it is
    // the thing somebody approving it needs to know.
    if (state.confirmClearTransactions) {
        AppDialog(
            title = "Clear Transactions",
            confirmText = "Clear Transactions",
            onConfirm = viewModel::clearTransactions,
            onDismiss = viewModel::onClearTransactionsDismissed,
            destructive = true,
        ) {
            Text(
                "Withdraw every voucher in this branch from the books?\n\n" +
                    "Every voucher this branch holds is marked inactive at once, " +
                    "so it stops showing in reports, ledgers and balances.\n\n" +
                    "Nothing is deleted — the entries stay on record, but there " +
                    "is no button that puts them all back."
            )
        }
    }
}

private const val CUSTOM_PAD = "3"

// The two steps whose values live on endpoints of their own rather than on the
// branch payload, so their panels are drawn by hand instead of from fields.
private const val LANGUAGE_STEP_TITLE = "Language Settings"
private const val FACE_STEP_TITLE = "Attendance"

// Steps are asked for by name, not by the number they happen to sit at — the
// list varies per user (the SaaS step), and a numbered check silently renames
// every panel after an inserted step.
private const val PRINT_STEP_TITLE = "Print Setup"

/**
 * Back / Next, with Save replacing Next on the last step.
 *
 * Save is disabled until every required field is filled, and names the first
 * one missing — they are spread across steps, so "why is Save greyed out?"
 * would otherwise mean hunting through four pages.
 */
@Composable
private fun StepActions(
    state: AddBranchUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.isLastStep && !state.canSave && !state.isSaving) {
            state.missingLabel?.let { missing ->
                Text(
                    text = "$missing is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            SecondaryButton(
                text = "Back",
                onClick = onPrevious,
                enabled = !state.isFirstStep && !state.isSaving,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                modifier = Modifier.weight(1f),
            )
            if (state.isLastStep) {
                PrimaryButton(
                    text = state.saveLabel,
                    onClick = onSave,
                    enabled = state.canSave,
                    isLoading = state.isSaving,
                    modifier = Modifier.weight(1f),
                )
            } else {
                PrimaryButton(
                    text = "Next",
                    onClick = onNext,
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** What a setting does, said under the field itself. */
/**
 * Clear Opening / Clear Transactions, drawn where [BranchField.ClearActions]
 * sits in Feature Controls. Each shows only to those holding its permission,
 * only when editing, and only while the branch is still "Opening ongoing".
 */
@Composable
private fun ClearActions(state: AddBranchUiState, viewModel: AddBranchViewModel) {
    if (!state.showClearOpening && !state.showClearTransactions) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        if (state.clearInFlight) {
            Text(
                text = if (state.isClearingOpening) {
                    "Clearing opening balances..."
                } else {
                    "Clearing transactions..."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.dangerText,
            )
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            // Filled red, not links: they wipe or withdraw
            // figures kept nowhere else, and read as ordinary
            // text beside Back and Update they were the
            // quietest things on the step.
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
                if (state.showClearOpening) {
                    PrimaryButton(
                        text = "Clear Opening",
                        onClick = viewModel::onClearOpeningRequested,
                        compact = true,
                        containerColor = MaterialTheme.accents.red,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.showClearTransactions) {
                    PrimaryButton(
                        text = "Clear Transactions",
                        onClick = viewModel::onClearTransactionsRequested,
                        compact = true,
                        containerColor = MaterialTheme.accents.red,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        state.clearedOpeningMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        state.clearedTransactionsMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        // A refusal the server voiced as a notice — "call the
        // administrator", not a fault — stays inline in the
        // info tone rather than passing by red in the snackbar.
        state.clearNotice?.let { message ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.appColors.info,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.info,
                )
            }
        }
    }
}

/** The letterhead image: what is on file (or just picked) and a button to choose another. */
@Composable
private fun PadHeaderImage(state: AddBranchUiState, viewModel: AddBranchViewModel) {
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri -> uri?.let(viewModel::onPadHeaderPicked) }
    val stored = state.text("pad_header_image")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Pad Header Image", style = MaterialTheme.typography.bodyMedium)
        val preview: Any? = state.padHeaderUri ?: stored.takeIf { it.isNotBlank() }?.let(::padImageUrl)
        if (preview != null) {
            coil.compose.AsyncImage(
                model = preview,
                contentDescription = "Pad header image",
                modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp),
            )
        }
        state.padHeaderName?.let { FieldDescription("Chosen: $it — uploaded with Update.") }
        com.example.cashbookbd.ui.components.SecondaryButton(
            text = if (preview == null) "Choose image" else "Change image",
            onClick = { pick.launch("image/*") },
            compact = true,
        )
    }
}

/** A stored path as a URL, as the web's resolveImageUrl: `public/` is dropped only on a local server. */
private fun padImageUrl(path: String): String {
    if (Regex("^(https?:|data:)", RegexOption.IGNORE_CASE).containsMatchIn(path)) return path
    val origin = com.example.cashbookbd.core.ServerConfig.webOrigin
    val local = Regex("//(localhost|127\\.0\\.0\\.1|10\\.0\\.2\\.2|cashbook_api\\.test)(:\\d+)?$").containsMatchIn(origin)
    var clean = path.trimStart('/')
    if (local) clean = clean.removePrefix("public/")
    return "$origin/$clean"
}

/** A ruled-off heading inside a step, as the web's section headings. */
@Composable
private fun SectionHeading(title: String, description: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HorizontalDivider(color = MaterialTheme.appColors.divider)
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.appColors.textOnScreenMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
        description?.let { FieldDescription(it) }
    }
}

@Composable
private fun FieldDescription(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.appColors.textOnScreenMuted,
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    multiline: Boolean = false,
    description: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppTextField(
            value = value,
            onValueChange = onChange,
            // The name goes on the border, as the dropdowns on this form already do
            // — as an in-box hint it vanished the moment the field was filled, and
            // a form of half-labelled, half-anonymous boxes is what read as a mess.
            caption = label,
            label = "",
            keyboardType = keyboard,
            multiline = multiline,
            modifier = Modifier.fillMaxWidth(),
        )
        description?.let { FieldDescription(it) }
    }
}

/** A label with a switch, for the form's many on/off settings. */
@Composable
private fun ToggleField(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    description: String? = null,
    enabled: Boolean = true,
    accent: androidx.compose.ui.graphics.Color? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { onChange(!checked) }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                // Every switch's name in the theme's one main colour, never red
                // (owner, 2026-12-10).
                color = accent ?: MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        }
        description?.let { FieldDescription(it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(
    label: String,
    options: List<SelectorOption>,
    selected: SelectorOption?,
    isLoading: Boolean,
    onSelected: (SelectorOption) -> Unit,
    description: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DropdownAnchorField(
                label = label,
                valueText = selected?.label,
                placeholder = if (isLoading) "Loading…" else "",
                onClick = { if (options.isNotEmpty()) expanded = true },
                trailingIcon = if (isLoading && options.isEmpty()) {
                    { AppLoader(modifier = Modifier.size(18.dp)) }
                } else {
                    null
                },
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = { onSelected(option); expanded = false },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
        description?.let { FieldDescription(it) }
    }
}

@Composable
private fun BranchLanguageStep(state: AddBranchUiState, viewModel: AddBranchViewModel) {
    if (!state.isEditing) {
        Text(
            text = "Save the branch first. The language defaults are kept per branch, " +
                "so there is nothing to set until this one exists.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        return
    }

    val language = state.language
    if (language.isLoading) {
        LoadingState()
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Text(
            text = "Whether the software also runs in Bangla, and this branch's default " +
                "screen and print language.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        ToggleField(
            label = "Run the software in Bangla?",
            checked = language.localEnabled,
            onChange = viewModel::onLanguageLocalEnabled,
            description = "Off leaves every saved branch value as it is; nothing is deleted.",
        )
        if (language.localEnabled) {
            LanguageChoiceField(
                label = "Screen language",
                value = language.uiLanguage,
                localLabel = language.localLabel,
                onSelected = viewModel::onLanguageUi,
            )
            LanguageChoiceField(
                label = "Print language",
                value = language.printLanguage,
                localLabel = language.localLabel,
                onSelected = viewModel::onLanguagePrint,
            )
            val digitOptions = listOf(
                SelectorOption("auto", "Automatic"),
                SelectorOption("latin", "Latin (0-9)"),
                SelectorOption("native", "Native"),
            )
            AppSelectDropdown(
                label = "Digits",
                options = digitOptions,
                selected = digitOptions.firstOrNull { it.id == language.digitStyle },
                onSelected = { viewModel.onLanguageDigits(it.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        language.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.dangerText,
            )
        }
        PrimaryButton(
            text = "Save Language Settings",
            onClick = viewModel::saveLanguage,
            enabled = language.isLoaded,
            isLoading = language.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LanguageChoiceField(
    label: String,
    value: String,
    localLabel: String,
    onSelected: (String) -> Unit,
) {
    val options = listOf(
        SelectorOption("en", "English"),
        SelectorOption("local", localLabel),
    )
    AppSelectDropdown(
        label = label,
        options = options,
        selected = options.firstOrNull { it.id == value },
        onSelected = { onSelected(it.id) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun BranchFaceStep(state: AddBranchUiState, viewModel: AddBranchViewModel) {
    if (!state.isEditing) {
        Text(
            text = "Save the branch first. The terminal options are kept per branch, " +
                "so there is nothing to set until this one exists.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        return
    }

    val face = state.faceAttendance
    if (face.isLoading) {
        LoadingState()
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Text(
            text = "These apply to this branch's face terminals — the ones registered " +
                "under HRM → Attendance → Attendance Devices. A branch left unset follows " +
                "the company.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        ToggleField(
            label = "Approve terminal punches automatically",
            checked = face.autoApprove,
            onChange = viewModel::onFaceAutoApprove,
            description = "On: a punch is approved the moment the terminal sends it. " +
                "Off: every device row waits in Manual Attendance for an admin.",
        )
        AppTextField(
            value = face.retentionDays,
            onValueChange = viewModel::onFaceRetention,
            label = "",
            caption = "Keep raw punches for (days)",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "0 keeps every punch forever. A number deletes older raw punches in " +
                "a nightly job; the attendance rows built from them are never touched.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        // Web AddBranch.tsx:3910-3934: attendance entered ahead of today.
        val advanceOptions = listOf(
            SelectorOption("1", "Yes — up to the end of this month"),
            SelectorOption("0", "No — only up to today"),
        )
        AppSelectDropdown(
            label = "Enter attendance ahead of the day",
            options = advanceOptions,
            selected = advanceOptions.first { it.id == if (face.allowAdvance) "1" else "0" },
            onSelected = { viewModel.onFaceAllowAdvance(it.id == "1") },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "For a branch that pays salary before the month ends. On: days after today, up to " +
                "this month's last day, can be entered by hand or filled as a range. Fill every employee, " +
                "or the ones left out are counted absent for those days. Once the salary sheet is made the " +
                "month is locked and a day entered by mistake can no longer be corrected.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        // Web ac807c2a: what an absence on ONE side of a holiday run costs.
        val sandwichOptions = listOf(
            SelectorOption("none", "Nothing is cut"),
            SelectorOption("weekly", "Only the weekly holiday next to it"),
            SelectorOption("all", "All the holidays next to it"),
        )
        AppSelectDropdown(
            label = "Sandwich: absent on one side of a holiday",
            options = sandwichOptions,
            selected = sandwichOptions.firstOrNull { it.id == face.sandwichOneSide } ?: sandwichOptions[0],
            onSelected = { viewModel.onFaceSandwichOneSide(it.id) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Example: absent (or on leave) Thursday, Friday the weekly holiday, Saturday–Sunday " +
                "government holidays, present Monday. Nothing: only Thursday is cut. Weekly: Thursday and " +
                "Friday. All: Thursday to Sunday. Absent on both sides always cuts every holiday between. " +
                "A leave application follows the same rule. Applies only where the attendance policy has " +
                "the sandwich rule on.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        face.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.dangerText,
            )
        }
        face.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.success,
            )
        }
        PrimaryButton(
            text = "Save Terminal Settings",
            onClick = viewModel::saveFace,
            enabled = face.isLoaded,
            isLoading = face.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val StepMarkerSize = 24.dp

/**
 * Every seat on the plan is taken: the web sends this case to its no-access
 * page (RequireBranchQuota / RequireUserQuota, reason subscription_quota)
 * before the form opens. Add User draws it too, with its own [message].
 */
@Composable
internal fun PlanLimitReached(message: String, limit: Int, used: Int, onMyPlan: () -> Unit, onSubmitPayment: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = "Plan Limit Reached",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.appColors.textOnScreenMuted,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Usage: $used / $limit",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textOnScreenMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
            LinkButton(text = "My Subscription", onClick = onMyPlan)
            LinkButton(text = "Submit Payment", onClick = onSubmitPayment)
        }
    }
}
