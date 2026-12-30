package com.example.cashbookbd.ui.account

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.theme.Spacing
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.example.cashbookbd.ui.components.AppLoader
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.data.repository.SessionRepository
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.session.SessionManager
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val MAX_PHOTO_BYTES = 2 * 1024 * 1024 // the server's 2 MB rule

/** The web Profile page's edit form (pages/Profile.tsx:60-71). */
data class ProfileForm(
    val name: String = "",
    val phone: String = "",
    val otp: String = "",
    val email: String = "",
    val currentPassword: String = "",
    /** Digits of the number a code was last sent to; the code box shows while it is still the one typed. */
    val otpSentTo: String = "",
)

data class ProfileUiState(
    /** The signed-in user's own columns from `GET me` (Settings carries no phone). */
    val meName: String = "",
    val meEmail: String = "",
    val mePhone: String = "",
    val form: ProfileForm? = null,
    val isSaving: Boolean = false,
    val isUploading: Boolean = false,
    val message: String? = null,
    val sessionExpired: Boolean = false,
)

class ProfileViewModel(
    private val api: ReportApiService,
    private val sessionRepository: SessionRepository,
    val sessionManager: SessionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadMe()
    }

    /** Reads name, email and phone from `GET me` (the web's auth.me). */
    private fun loadMe() {
        viewModelScope.launch {
            val me = withContext(Dispatchers.IO) {
                runCatching { api.get("me", emptyMap()).body() }.getOrNull()
                    ?.takeIf { it.isJsonObject }?.asJsonObject
            } ?: return@launch
            fun text(key: String) = me.get(key)?.takeUnless { it.isJsonNull }
                ?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            _uiState.update { it.copy(meName = text("name"), meEmail = text("email"), mePhone = text("phone")) }
        }
    }

    fun startEdit() = _uiState.update { s ->
        s.copy(
            form = ProfileForm(
                name = s.meName.ifBlank { sessionManager.state.value.settings?.userName.orEmpty() },
                phone = s.mePhone,
                email = s.meEmail.ifBlank { sessionManager.state.value.settings?.userEmail.orEmpty() },
            ),
        )
    }

    fun cancelEdit() {
        if (!_uiState.value.isSaving) _uiState.update { it.copy(form = null) }
    }

    fun editForm(transform: (ProfileForm) -> ProfileForm) =
        _uiState.update { s -> s.copy(form = s.form?.let(transform)) }

    /** A new phone must be proven first: the server texts a code to it (web sendOtp, Profile.tsx:80-94). */
    fun sendOtp() {
        val form = _uiState.value.form ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = post("user/profile-phone-otp", mapOf("phone" to form.phone.trim()))) {
                is Resource.Success -> _uiState.update { s ->
                    s.copy(
                        isSaving = false,
                        form = s.form?.copy(otpSentTo = digits(form.phone), otp = ""),
                        message = "OTP sent to ${form.phone.trim()}",
                    )
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, message = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    /** Web saveProfile (Profile.tsx:96-145): name, then a new phone with its code, a new email with the password. */
    fun save() {
        val s = _uiState.value
        val form = s.form ?: return
        if (s.isSaving) return
        val name = form.name.trim()
        val phoneChanged = phoneChanged(s)
        val emailChanged = emailChanged(s)
        when {
            name.isEmpty() -> return _uiState.update { it.copy(message = "Name is required") }
            emailChanged && form.currentPassword.isEmpty() ->
                return _uiState.update { it.copy(message = "Enter your current password") }
            phoneChanged && !awaitingOtp(s) -> return sendOtp()
            phoneChanged && form.otp.isBlank() -> return _uiState.update { it.copy(message = "Enter OTP") }
        }
        val body = buildMap<String, Any> {
            put("name", name)
            put("phone", form.phone.trim())
            if (phoneChanged) put("otp", form.otp.trim())
            if (emailChanged) {
                put("email", form.email.trim())
                put("current_password", form.currentPassword)
            }
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (val result = post("user/profile-update", body)) {
                is Resource.Success -> {
                    val data = result.data
                    fun text(key: String) = data?.get(key)?.takeUnless { it.isJsonNull }?.asString
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            form = null,
                            meName = text("name") ?: name,
                            mePhone = text("phone") ?: it.mePhone,
                            meEmail = text("email") ?: it.meEmail,
                            message = "Profile updated",
                        )
                    }
                    // The header and the account menu read the session's name and email.
                    sessionRepository.refresh()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSaving = false, message = result.message, sessionExpired = it.sessionExpired || result.isUnauthorized)
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun phoneChanged(s: ProfileUiState = _uiState.value): Boolean =
        s.form != null && digits(s.form.phone) != digits(s.mePhone)

    fun awaitingOtp(s: ProfileUiState = _uiState.value): Boolean =
        phoneChanged(s) && s.form!!.otpSentTo.isNotEmpty() && s.form.otpSentTo == digits(s.form.phone)

    fun emailChanged(s: ProfileUiState = _uiState.value): Boolean =
        s.form != null && s.form.email.trim().isNotEmpty() && s.form.email.trim() != s.meEmail

    private fun digits(v: String) = v.filter(Char::isDigit)

    /**
     * POSTs and unwraps foundData's `data.data`. A refusal's first validation
     * message wins, else its own message (web extractApiErrorMessage).
     */
    private suspend fun post(path: String, body: Map<String, Any>): Resource<com.google.gson.JsonObject?> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.postAny(path, body)
                if (response.code() == 401) {
                    return@withContext Resource.Error("Your session has expired. Please log in again.", isUnauthorized = true)
                }
                val json = (response.body() ?: response.errorBody()?.let {
                    runCatching { com.google.gson.JsonParser.parseString(it.string()) }.getOrNull()
                })?.takeIf { it.isJsonObject }?.asJsonObject
                if (json?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean == true) {
                    val data = json.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
                    Resource.Success(data?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: data)
                } else {
                    val fieldError = json?.get("errors")?.takeIf { it.isJsonObject }?.asJsonObject
                        ?.entrySet()?.firstNotNullOfOrNull { (_, v) ->
                            v.takeIf { it.isJsonArray }?.asJsonArray?.firstOrNull()?.asString
                        }
                    val message = json?.get("message")?.takeUnless { it.isJsonNull }?.asString?.ifBlank { null }
                    Resource.Error(fieldError ?: message ?: "Something went wrong.")
                }
            } catch (e: java.io.IOException) {
                Resource.Error("No internet connection. Please check your network and try again.")
            } catch (e: Exception) {
                Resource.Error("Something went wrong. Please try again.")
            }
        }

    /** Uploads the picked image, then refreshes the session so it shows app-wide. */
    fun uploadPhoto(context: Context, uri: Uri) {
        if (_uiState.value.isUploading) return
        _uiState.update { it.copy(isUploading = true) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val resolver = context.contentResolver
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Resource.Error("Could not read the picked image.")
                    if (bytes.size > MAX_PHOTO_BYTES) {
                        return@withContext Resource.Error("Max 2MB allowed.")
                    }
                    val mime = resolver.getType(uri) ?: "image/jpeg"
                    if (!mime.startsWith("image/")) {
                        return@withContext Resource.Error("Please select an image file.")
                    }
                    val part = MultipartBody.Part.createFormData(
                        "image",
                        "profile." + (mime.substringAfter('/').ifBlank { "jpg" }),
                        bytes.toRequestBody(mime.toMediaType()),
                    )
                    val response = api.uploadImage("user/profile-photo", part)
                    if (response.code() == 401) {
                        return@withContext Resource.Error(
                            "Your session has expired. Please log in again.", isUnauthorized = true,
                        )
                    }
                    val body = response.body()?.takeIf { it.isJsonObject }?.asJsonObject
                    val success = body?.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
                    if (success != true) {
                        return@withContext Resource.Error(
                            body?.get("message")?.takeUnless { it.isJsonNull }?.asString
                                ?.ifBlank { null } ?: "The photo could not be saved.",
                        )
                    }
                    Resource.Success("Photo updated.")
                } catch (e: java.io.IOException) {
                    Resource.Error("No internet connection. Please check your network and try again.")
                } catch (e: Exception) {
                    Resource.Error("Something went wrong. Please try again.")
                }
            }
            when (result) {
                is Resource.Success -> {
                    // The photo URL lives in get-settings; a refresh shows it
                    // everywhere at once (the account menu included).
                    sessionRepository.refresh()
                    _uiState.update { it.copy(isUploading = false, message = result.data) }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isUploading = false,
                        message = result.message,
                        sessionExpired = it.sessionExpired || result.isUnauthorized,
                    )
                }
                Resource.Loading -> Unit
            }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }
    fun onSessionExpiredHandled() = _uiState.update { it.copy(sessionExpired = false) }

    companion object {
        fun provideFactory(context: Context) = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                ProfileViewModel(
                    api = ServiceLocator.provideReportApiService(appContext),
                    sessionRepository = ServiceLocator.provideSessionRepository(appContext),
                    sessionManager = ServiceLocator.provideSessionManager(appContext),
                )
            }
        }
    }
}

/** The signed-in user's own page: name, contact, and the profile photo. */
@Composable
fun ProfileScreen(
    navController: NavHostController,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.provideFactory(LocalContext.current)
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sessionState by viewModel.sessionManager.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.uploadPhoto(context, it) }
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) {
            viewModel.onSessionExpiredHandled()
            onLogout()
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
    }

    AuthenticatedShell(
        title = "Profile",
        currentRoute = Routes.HOME,
        navController = navController,
        onLogout = onLogout,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = sessionState.settings?.userPhotoUrl,
                        contentDescription = "Profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape),
                    )
                    if (state.isUploading) AppLoader()
                }
                LinkButton(
                    text = if (state.isUploading) "Uploading…" else "Change Photo",
                    onClick = { pickImage.launch("image/*") },
                    enabled = !state.isUploading,
                )
                Text(
                    text = "JPG/PNG/WebP, max 2 MB.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.appColors.textOnScreenMuted,
                )
                Text(
                    text = state.meName.ifBlank { sessionState.settings?.userName ?: "User Name" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = AppFontWeight.SemiBold,
                )
                (state.meEmail.ifBlank { null } ?: sessionState.settings?.userEmail)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                }
                state.mePhone.takeIf { it.isNotBlank() && state.form == null }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textOnScreenMuted,
                    )
                }
                val form = state.form
                if (form == null) {
                    SecondaryButton(text = "Edit", onClick = viewModel::startEdit, modifier = Modifier.fillMaxWidth())
                } else {
                    ProfileEditForm(state = state, form = form, viewModel = viewModel)
                }
                LinkButton(
                    text = "Request Account Deletion",
                    onClick = { navController.navigate(Routes.ACCOUNT_DELETION) },
                )
            }
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Name, email (+ current password when changed), phone (+ OTP once sent); web Profile.tsx:261-339. */
@Composable
private fun ProfileEditForm(state: ProfileUiState, form: ProfileForm, viewModel: ProfileViewModel) {
    val phoneChanged = viewModel.phoneChanged(state)
    val awaitingOtp = viewModel.awaitingOtp(state)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.field)) {
        AppTextField(
            value = form.name,
            onValueChange = { v -> viewModel.editForm { it.copy(name = v) } },
            label = "Name",
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = form.email,
            onValueChange = { v -> viewModel.editForm { it.copy(email = v) } },
            label = "Email",
            keyboardType = KeyboardType.Email,
            modifier = Modifier.fillMaxWidth(),
        )
        if (viewModel.emailChanged(state)) {
            AppTextField(
                value = form.currentPassword,
                onValueChange = { v -> viewModel.editForm { it.copy(currentPassword = v) } },
                label = "Current Password",
                keyboardType = KeyboardType.Password,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AppTextField(
            value = form.phone,
            onValueChange = { v -> viewModel.editForm { it.copy(phone = v) } },
            label = "Phone",
            keyboardType = KeyboardType.Phone,
            modifier = Modifier.fillMaxWidth(),
        )
        if (awaitingOtp) {
            AppTextField(
                value = form.otp,
                onValueChange = { v -> viewModel.editForm { it.copy(otp = v.filter(Char::isDigit).take(8)) } },
                label = "OTP Code",
                keyboardType = KeyboardType.NumberPassword,
                modifier = Modifier.fillMaxWidth(),
            )
            LinkButton(text = "Resend OTP", onClick = viewModel::sendOtp, enabled = !state.isSaving)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.field), modifier = Modifier.fillMaxWidth()) {
            SecondaryButton(
                text = "Cancel",
                onClick = viewModel::cancelEdit,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f),
            )
            PrimaryButton(
                text = when {
                    state.isSaving -> "Saving…"
                    phoneChanged && !awaitingOtp -> "Send OTP"
                    else -> "Save"
                },
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
