package com.example.cashbookbd.ui.products

data class AddUnitUiState(
    /** Set for the edit route: the saved unit being corrected (web AddProductUnit.tsx:60-70). */
    val editId: String? = null,
    /** True while the saved unit loads into the form. */
    val isLoading: Boolean = false,
    val name: String = "",
    val shortName: String = "",
    val description: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    val isEditMode: Boolean get() = editId != null

    /** The web requires the unit name, short name and description. */
    val canSave: Boolean
        get() = !isSaving && !isLoading &&
            name.isNotBlank() &&
            shortName.isNotBlank() &&
            description.isNotBlank()
}
