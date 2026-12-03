package com.example.cashbookbd.ui.products

import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.muted
import com.example.cashbookbd.ui.theme.appColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.cashbookbd.ui.components.PrimaryButton

/**
 * Adds a product — a port of the web's "New Product" form. Loads the category,
 * product-type, unit and brand dropdowns first, then collects the fields.
 * Category, Product Type, Name, Unit and both prices are required; Brand and
 * Description are optional.
 */
@Composable
fun AddProductScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddProductViewModel = viewModel(
        factory = AddProductViewModel.provideFactory(LocalContext.current)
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
    // Saved: stay for the next product (web d8ea4dfe). The list behind is
    // told too, so it reloads when the user goes back.
    LaunchedEffect(state.savedMessage) {
        val message = state.savedMessage ?: return@LaunchedEffect
        navController.previousBackStackEntry?.savedStateHandle?.set(Routes.CREATED_MESSAGE, message)
        viewModel.onSavedShown()
        snackbarHostState.showSnackbar(message)
    }

    AuthenticatedShell(
        title = "Add Product",
        currentRoute = Routes.PRODUCTS,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoadingOptions -> Center {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                }

                state.optionsError != null -> Center {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.optionsError!!,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(text = "Retry", onClick = viewModel::loadOptions)
                    }
                }

                else -> ProductForm(state = state, viewModel = viewModel)
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ProductForm(state: AddProductUiState, viewModel: AddProductViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenGutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.field),
    ) {
        AppSelectDropdown(
            label = "Brand (optional)",
            options = state.brands,
            selected = state.brand,
            onSelected = viewModel::onBrand,
            placeholder = "Select brand",
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showProductGroup) {
            AppSelectDropdown(
                label = "Product Group (optional)",
                options = state.productGroups,
                selected = state.productGroup,
                onSelected = viewModel::onProductGroup,
                placeholder = "Select product group",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppSelectDropdown(
            label = "Category",
            options = state.categories,
            selected = state.category,
            onSelected = viewModel::onCategory,
            placeholder = "Select category",
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showCode) {
            AppTextField(
                value = state.code,
                onValueChange = viewModel::onCode,
                label = "Enter product code",
                caption = "Product Code (optional)",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppTextField(
            value = state.name,
            onValueChange = viewModel::onName,
            label = "Enter product name",
            caption = "Product Name",
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = state.description,
            onValueChange = viewModel::onDescription,
            label = "Enter description",
            caption = "Product Description",
            modifier = Modifier.fillMaxWidth(),
        )
        AppSelectDropdown(
            label = "Product Type",
            options = state.productTypes,
            selected = state.productType,
            onSelected = viewModel::onProductType,
            placeholder = "Select product type",
            modifier = Modifier.fillMaxWidth(),
        )
        AppSelectDropdown(
            label = "Unit",
            options = state.units,
            selected = state.unit,
            onSelected = viewModel::onUnit,
            placeholder = "Select unit",
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showPackSize) {
            AppSelectDropdown(
                label = "Pack Size (optional)",
                options = state.packSizes,
                selected = state.packSize,
                onSelected = viewModel::onPackSize,
                placeholder = "Select pack size",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppTextField(
            value = state.purchasePrice,
            onValueChange = viewModel::onPurchasePrice,
            label = "Enter purchase price",
            caption = "Purchase Price",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = state.salesPrice,
            onValueChange = viewModel::onSalesPrice,
            label = "Enter sales price",
            caption = "Sales Price",
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showWarranty) {
            AppSelectDropdown(
                label = "Select Waranty/Guaranty Type",
                options = WARRANTY_TYPES,
                selected = state.warrantyType,
                onSelected = viewModel::onWarrantyType,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = state.warrantyDays,
                onValueChange = viewModel::onWarrantyDays,
                label = "Enter warranty days",
                caption = "Warranty Days",
                // Types 1/2 take a day count; Custom takes free text, like the web.
                keyboardType = if (state.warrantyType.id in listOf("1", "2")) KeyboardType.Number else KeyboardType.Text,
                enabled = state.warrantyType.id != "0",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MeasurementFieldsBlock(state.measurement, state.units, viewModel::onMeasurement)
        state.measurement.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.dangerText)
        }
        AppTextField(
            value = state.orderLevel,
            onValueChange = viewModel::onOrderLevel,
            label = "Enter Order Level",
            caption = "Order Level",
            keyboardType = KeyboardType.Number,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.showOpening) {
            Text(
                text = "OPENING STOCK",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
            Text(
                text = "Optional. Left empty the product is created with no stock. " +
                    "Given, it is received exactly as the product list receives one — " +
                    "stock, and the purchase entry behind it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
            // Serials first, and a box rather than a line: they are entered one
            // to a row and there is no telling how many. A single-line field
            // made more than one impossible to type, while the server has always
            // split them on newlines.
            AppTextField(
                value = state.openingSerialNo,
                onValueChange = viewModel::onOpeningSerialNo,
                label = "One IMEI / serial per line",
                caption = "IMEI / Serial",
                multiline = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = if (state.hasOpeningSerials) {
                    "${state.openingSerialCount} counted — the quantity follows them."
                } else {
                    "One per line. The quantity below counts them as you type."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
            AppTextField(
                value = state.openingQty,
                onValueChange = viewModel::onOpeningQty,
                label = "Enter quantity",
                caption = "Quantity",
                keyboardType = KeyboardType.Number,
                // Counted from the serials while there are any. Left editable it
                // could be made to disagree with them.
                enabled = !state.hasOpeningSerials,
                modifier = Modifier.fillMaxWidth(),
            )
            AppTextField(
                value = state.openingRate,
                onValueChange = viewModel::onOpeningRate,
                label = "Defaults to the purchase price",
                caption = "Rate",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!state.canSave && !state.isSaving) {
            Text(
                text = "Category, Product Type, Name, Description, Unit and both prices are required.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
        PrimaryButton(
            text = "Save Product",
            onClick = viewModel::save,
            enabled = state.canSave,
            isLoading = state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Center(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
