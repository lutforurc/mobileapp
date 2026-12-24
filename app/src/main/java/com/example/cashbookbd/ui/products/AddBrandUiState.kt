package com.example.cashbookbd.ui.products

data class AddBrandUiState(
    /** Set for the edit route: the saved brand being corrected (web AddBranding.tsx:56-70, 138-150). */
    val editId: String? = null,
    /** True while the saved brand loads into the form. */
    val isLoading: Boolean = false,
    val name: String = "",
    val address: String = "",
    val contacts: String = "",
    val email: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
    val savedMessage: String? = null,
    val sessionExpired: Boolean = false,
) {
    val isEditMode: Boolean get() = editId != null

    /** A filled email the mailer cannot read; blank is fine (web 6573a2c6). */
    val emailInvalid: Boolean
        get() = email.isNotBlank() && !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())

    /** The name is the only thing the web asks for; a filled email is still checked. */
    val canSave: Boolean
        get() = !isSaving && !isLoading && name.isNotBlank() && !emailInvalid
}
