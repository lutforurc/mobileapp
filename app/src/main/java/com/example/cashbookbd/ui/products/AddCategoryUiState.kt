package com.example.cashbookbd.ui.products

data class AddCategoryUiState(
    /** Set for the edit route: the saved category being corrected (web Category.tsx:89-136). */
    val editId: String? = null,
    /** True while the saved category loads into the form. */
    val isLoading: Boolean = false,
    val name: String = "",
    val description: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    val isEditMode: Boolean get() = editId != null

    /** The web requires both the name and the description. */
    val canSave: Boolean
        get() = !isSaving && !isLoading &&
            name.isNotBlank() &&
            description.isNotBlank()
}
