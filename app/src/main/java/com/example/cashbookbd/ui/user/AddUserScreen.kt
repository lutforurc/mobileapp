package com.example.cashbookbd.ui.user

import com.example.cashbookbd.ui.theme.Spacing
import androidx.compose.runtime.getValue
import com.example.cashbookbd.ui.components.BranchDropdown
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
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
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.FieldHint
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * Creates a user. Collects what `user/store` requires: a name, a branch, a role,
 * a password, and at least one of email/phone.
 */
@Composable
fun AddUserScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddUserViewModel = viewModel(
        factory = AddUserViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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

    // Created: hand the confirmation to the list, which reloads and shows it.
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry
            ?.savedStateHandle
            ?.set(Routes.CREATED_MESSAGE, message)
        navController.popBackStack()
    }

    AuthenticatedShell(
        title = "Add User",
        currentRoute = Routes.ADMIN,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        state.userQuotaFull?.let { (limit, used) ->
            com.example.cashbookbd.ui.branch.PlanLimitReached(
                message = "Your subscription user limit has been reached. Upgrade the plan or reduce users to add a new one.",
                limit = limit,
                used = used,
                onMyPlan = { navController.navigate(Routes.SUBSCRIPTION_MY_PLAN) },
                onSubmitPayment = { navController.navigate(Routes.PAYMENT_SUBMIT) },
            )
            return@AuthenticatedShell
        }
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.field),
            ) {
                if (state.optionsError != null) {
                    ErrorState(text = state.optionsError!!, onRetry = viewModel::loadOptions)
                }

                Field("User Name", state.name, viewModel::onName)

                Field("Email", state.email, viewModel::onEmail, keyboard = KeyboardType.Email)
                Field("Phone", state.phone, viewModel::onPhone, keyboard = KeyboardType.Phone)
                if (!state.hasContact) {
                    FieldHint("Give an email or a phone — at least one is required.")
                }

                BranchDropdown(
                    branches = state.branches,
                    selected = state.branch,
                    isLoading = state.isLoadingOptions,
                    onSelected = viewModel::onBranch,
                    label = "Branch",
                )
                RoleDropdown(
                    roles = state.roles,
                    selected = state.role,
                    isLoading = state.isLoadingOptions,
                    onSelected = viewModel::onRole,
                )

                Field(
                    "Password",
                    state.password,
                    viewModel::onPassword,
                    isPassword = true,
                )
                if (state.passwordTooShort) {
                    FieldHint("At least $MIN_PASSWORD_LENGTH characters.", isError = true)
                }
                Field(
                    "Confirm Password",
                    state.confirmPassword,
                    viewModel::onConfirmPassword,
                    isPassword = true,
                )
                if (state.passwordsMismatch) {
                    FieldHint("Passwords don't match.", isError = true)
                }

                PrimaryButton(
                    text = "Save User",
                    onClick = viewModel::save,
                    enabled = state.canSave,
                    isLoading = state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        label = "",
        caption = label,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardType = if (isPassword) KeyboardType.Password else keyboard,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RoleDropdown(
    roles: List<SelectorOption>,
    selected: SelectorOption?,
    isLoading: Boolean,
    onSelected: (SelectorOption) -> Unit,
) {
    AppSelectDropdown(
        label = "Role",
        options = roles,
        selected = selected,
        onSelected = onSelected,
        placeholder = if (isLoading) "Loading…" else "",
    )
}
