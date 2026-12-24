package com.tenge.budget.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.CloudSession
import com.tenge.budget.data.repository.CloudAuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Whether the signup fields are shown, plus what's in them and whatever the server said last. */
data class CloudAuthFormState(
    val mode: Mode = Mode.LOGIN,
    val username: String = "",
    val password: String = "",
    val fullName: String = "",
    val email: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null
) {
    enum class Mode { LOGIN, SIGNUP }
}

/**
 * Logs in/up against the real Tenge Tracker backend (Task 4). [session] is the source of
 * truth for "is someone signed in" - it comes straight from [CloudAuthRepository], which
 * persists the token, so this survives the ViewModel being recreated.
 */
class CloudAuthViewModel(private val repository: CloudAuthRepository) : ViewModel() {

    val session: StateFlow<CloudSession?> =
        repository.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _form = MutableStateFlow(CloudAuthFormState())
    val form: StateFlow<CloudAuthFormState> = _form.asStateFlow()

    fun switchMode(mode: CloudAuthFormState.Mode) = _form.update { it.copy(mode = mode, error = null) }
    fun onUsernameChange(v: String) = _form.update { it.copy(username = v, error = null) }
    fun onPasswordChange(v: String) = _form.update { it.copy(password = v, error = null) }
    fun onFullNameChange(v: String) = _form.update { it.copy(fullName = v) }
    fun onEmailChange(v: String) = _form.update { it.copy(email = v) }

    fun submit() {
        val s = _form.value
        if (s.isSubmitting) return
        val username = s.username.trim()
        val email = s.email.trim()
        val validationError = when {
            username.length < 3 -> "Username must be at least 3 characters."
            s.password.isBlank() -> "Password is required."
            s.mode == CloudAuthFormState.Mode.SIGNUP && s.password.length !in 8..72 ->
                "Password must be 8–72 characters."
            s.mode == CloudAuthFormState.Mode.SIGNUP && email.isNotEmpty() && !EMAIL_REGEX.matches(email) ->
                "Enter a valid email address."
            else -> null
        }
        if (validationError != null) {
            _form.update { it.copy(error = validationError) }
            return
        }
        _form.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val result = if (s.mode == CloudAuthFormState.Mode.LOGIN) {
                repository.login(username, s.password)
            } else {
                repository.signup(username, s.password, s.fullName.trim(), email)
            }
            when (result) {
                is ApiResult.Success -> _form.update { CloudAuthFormState() }
                is ApiResult.Error -> _form.update { it.copy(isSubmitting = false, error = result.message) }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
