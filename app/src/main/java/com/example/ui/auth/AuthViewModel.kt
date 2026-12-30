package com.example.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.DeviceIdentityManager
import com.example.data.InkabiRepository
import com.example.data.LoginRoleChoice
import com.example.data.MAX_FAILED_ATTEMPTS
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.data.friendlyErrorMessage
import com.example.data.signOutSafely
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class AuthUiState(
    val selectedRole: LoginRoleChoice? = null,
    val emailInput: String = "",
    val usernameInput: String = "",
    val isLoading: Boolean = false,
    val isVerifying: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val lockedOut: Boolean = false,
    val deviceBlocked: Boolean = false,
    val registeredDeviceName: String = "",
    val verifiedAccount: UserAccount? = null
)

class AuthViewModel(
    private val repository: InkabiRepository,
    private val deviceManager: DeviceIdentityManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectRole(role: LoginRoleChoice) {
        _uiState.update {
            it.copy(
                selectedRole = role,
                errorMessage = null,
                infoMessage = null,
                lockedOut = false,
                deviceBlocked = false
            )
        }
    }

    fun clearRoleSelection() {
        _uiState.update {
            it.copy(selectedRole = null, errorMessage = null, infoMessage = null)
        }
    }

    fun updateEmail(value: String) {
        _uiState.update { it.copy(emailInput = value, errorMessage = null) }
    }

    fun updateUsername(value: String) {
        _uiState.update { it.copy(usernameInput = value, errorMessage = null) }
    }

    fun setLoading(loading: Boolean) {
        _uiState.update { it.copy(isLoading = loading) }
    }

    fun setError(message: String) {
        _uiState.update { it.copy(isLoading = false, isVerifying = false, errorMessage = message) }
    }

    fun verifyAuthenticatedSession(context: Context, isAutoCheck: Boolean = false) {
        val firebaseUser = Firebase.auth.currentUser ?: run {
            _uiState.update { it.copy(isLoading = false, isVerifying = false, verifiedAccount = null) }
            return
        }
        val state = _uiState.value
        val authEmail = firebaseUser.email?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (authEmail.isBlank()) {
            setError("Your Google account did not return a verified email address.")
            return
        }

        // If user already passed silent auto sign-in before choosing a role, prefill their email
        if (isAutoCheck && state.selectedRole == null) {
            viewModelScope.launch {
                val existingRes = repository.getUserAccount(firebaseUser.uid)
                val existing = existingRes.getOrNull()
                if (existing != null && existing.active && !existing.locked) {
                    val deviceOk = checkOrBindDevice(existing)
                    if (deviceOk) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isVerifying = false,
                                emailInput = authEmail,
                                usernameInput = existing.username,
                                verifiedAccount = existing
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isVerifying = false,
                            emailInput = authEmail
                        )
                    }
                }
            }
            return
        }

        val chosenRole = state.selectedRole ?: run {
            _uiState.update { it.copy(isLoading = false, emailInput = authEmail) }
            return
        }

        val enteredEmail = state.emailInput.trim().lowercase(Locale.ROOT)
        val enteredUsername = state.usernameInput.trim()

        if (enteredEmail.isNotBlank() && enteredEmail != authEmail) {
            setError("Entered email does not match your signed-in Google account ($authEmail).")
            signOutSilently(context)
            return
        }

        _uiState.update { it.copy(isLoading = false, isVerifying = true, errorMessage = null) }

        viewModelScope.launch {
            val existingAccountRes = repository.getUserAccount(firebaseUser.uid)
            val existingAccount = existingAccountRes.getOrNull()

            if (existingAccount != null) {
                if (existingAccount.locked) {
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            lockedOut = true,
                            errorMessage = "Account locked after $MAX_FAILED_ATTEMPTS failed login attempts. Contact the Admin to unlock your account."
                        )
                    }
                    return@launch
                }
                if (!existingAccount.active) {
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = "This account has been deactivated by the Admin."
                        )
                    }
                    return@launch
                }

                val roleMatches = when (chosenRole) {
                    LoginRoleChoice.ADMIN -> existingAccount.parsedRole == UserRole.ADMIN
                    LoginRoleChoice.TEACHER -> existingAccount.parsedRole == UserRole.TEACHER
                    LoginRoleChoice.STUDENT -> existingAccount.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP)
                }
                val usernameMatches = enteredUsername.isBlank() ||
                    existingAccount.username.equals(enteredUsername, ignoreCase = true)

                if (!roleMatches || !usernameMatches) {
                    val attempts = repository.recordFailedAttempt(firebaseUser.uid, existingAccount.failedAttempts)
                        .getOrDefault(existingAccount.failedAttempts + 1L)
                    val remaining = (MAX_FAILED_ATTEMPTS - attempts).coerceAtLeast(0L)
                    val reason = if (!roleMatches) {
                        "Unauthorized role selected. Your account is registered as ${existingAccount.parsedRole.label}."
                    } else {
                        "Username does not match this account."
                    }
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            lockedOut = attempts >= MAX_FAILED_ATTEMPTS,
                            errorMessage = if (attempts >= MAX_FAILED_ATTEMPTS) {
                                "Account locked after $MAX_FAILED_ATTEMPTS failed attempts. Contact Admin to unlock."
                            } else {
                                "$reason ($remaining attempts remaining before lockout)"
                            }
                        )
                    }
                    return@launch
                }

                if (existingAccount.failedAttempts > 0L) {
                    repository.clearFailedAttempts(firebaseUser.uid)
                }

                val deviceOk = checkOrBindDevice(existingAccount)
                if (!deviceOk) return@launch

                repository.logActivity(
                    existingAccount.uid,
                    existingAccount.fullName,
                    existingAccount.role,
                    "LOGIN_SUCCESS",
                    "Verified ${existingAccount.parsedRole.label} login on ${deviceManager.getDeviceDisplayName()}"
                )
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = null,
                        verifiedAccount = existingAccount
                    )
                }
                return@launch
            }

            // No existing user doc yet: check protected bootstrap Admin first
            if (authEmail == BOOTSTRAP_ADMIN_EMAIL.lowercase(Locale.ROOT)) {
                if (chosenRole != LoginRoleChoice.ADMIN) {
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = "This protected account is registered as Admin. Please select Admin to continue."
                        )
                    }
                    return@launch
                }
                val adminRes = repository.ensureBootstrapAdmin(
                    uid = firebaseUser.uid,
                    emailLower = authEmail,
                    username = enteredUsername.ifBlank { "inkabi_admin" },
                    fullName = firebaseUser.displayName?.ifBlank { "Inkabi Administrator" } ?: "Inkabi Administrator"
                )
                adminRes.fold(
                    onSuccess = { account ->
                        _uiState.update {
                            it.copy(isVerifying = false, verifiedAccount = account, errorMessage = null)
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isVerifying = false,
                                errorMessage = friendlyErrorMessage(err, "Unable to initialize protected Admin account.")
                            )
                        }
                    }
                )
                return@launch
            }

            // Otherwise check Admin-created invite keyed by lowercase email
            val inviteRes = repository.getInviteByEmail(authEmail)
            val invite = inviteRes.getOrNull()
            if (invite == null || !invite.active) {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = "No authorized account found for $authEmail. Only the Admin can create accounts — please contact INKABI MATHEMATICS 23RD Admin."
                    )
                }
                return@launch
            }

            val roleMatches = when (chosenRole) {
                LoginRoleChoice.ADMIN -> false
                LoginRoleChoice.TEACHER -> invite.parsedRole == UserRole.TEACHER
                LoginRoleChoice.STUDENT -> invite.parsedRole in listOf(UserRole.STUDENT, UserRole.CLASS_REP)
            }
            if (!roleMatches) {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = "Role mismatch: your Admin-issued invite is for ${invite.parsedRole.label}."
                    )
                }
                return@launch
            }
            if (enteredUsername.isNotBlank() && !invite.username.equals(enteredUsername, ignoreCase = true)) {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = "Username does not match the Admin-issued account record."
                    )
                }
                return@launch
            }

            val createdRes = repository.registerFromInvite(firebaseUser.uid, invite)
            createdRes.fold(
                onSuccess = { account ->
                    val deviceOk = checkOrBindDevice(account)
                    if (deviceOk) {
                        _uiState.update {
                            it.copy(isVerifying = false, verifiedAccount = account, errorMessage = null)
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            errorMessage = friendlyErrorMessage(err, "Could not activate your account invite.")
                        )
                    }
                }
            )
        }
    }

    private suspend fun checkOrBindDevice(account: UserAccount): Boolean {
        if (account.parsedRole !in listOf(UserRole.STUDENT, UserRole.CLASS_REP)) return true
        val currentDeviceId = deviceManager.getOrCreateDeviceId()
        val currentDeviceName = deviceManager.getDeviceDisplayName()

        if (account.registeredDeviceId.isBlank()) {
            val bindRes = repository.bindDeviceOnce(account.uid, currentDeviceId, currentDeviceName)
            return if (bindRes.isSuccess) {
                true
            } else {
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        errorMessage = "Could not register this device. Please try again."
                    )
                }
                false
            }
        }

        if (account.registeredDeviceId != currentDeviceId) {
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    deviceBlocked = true,
                    registeredDeviceName = account.registeredDeviceName.ifBlank { "another device" },
                    errorMessage = "Security lock: This student account is already registered on ${account.registeredDeviceName.ifBlank { "another device" }}. Only one active device is allowed per student. Ask Admin for a Device Reset."
                )
            }
            return false
        }
        return true
    }

    fun resetVerifiedAccount() {
        _uiState.update {
            it.copy(
                verifiedAccount = null,
                isLoading = false,
                isVerifying = false,
                errorMessage = null,
                lockedOut = false,
                deviceBlocked = false
            )
        }
    }

    fun signOut(context: Context, onComplete: () -> Unit = {}) {
        val cm = CredentialManager.create(context)
        signOutSafely(cm, viewModelScope) {
            resetVerifiedAccount()
            onComplete()
        }
    }

    private fun signOutSilently(context: Context) {
        val cm = CredentialManager.create(context)
        signOutSafely(cm, viewModelScope)
    }
}
