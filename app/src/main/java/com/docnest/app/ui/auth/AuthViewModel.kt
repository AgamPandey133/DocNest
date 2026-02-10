package com.docnest.app.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.docnest.app.data.model.UserDto
import com.docnest.app.data.repository.DocNestRepository
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocNestRepository(application)

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _authSuccess = MutableLiveData<UserDto?>()
    val authSuccess: LiveData<UserDto?> = _authSuccess

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    private val _registrationToken = MutableLiveData<String?>()
    val registrationToken: LiveData<String?> = _registrationToken

    private val _otpSent = MutableLiveData(false)
    val otpSent: LiveData<Boolean> = _otpSent

    fun isLoggedIn(): Boolean = repo.tokenManager.isLoggedIn()

    fun getBaseUrl(): String = repo.tokenManager.getBaseUrl()

    fun updateBaseUrl(url: String) {
        repo.tokenManager.setBaseUrl(url)
        com.docnest.app.data.remote.ApiClient.reset()
        _message.value = "Server URL updated"
    }

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _message.value = "Email and password are required"
            return
        }
        _loading.value = true
        viewModelScope.launch {
            repo.login(email.trim(), password)
                .onSuccess { _authSuccess.value = it }
                .onFailure { _message.value = it.message ?: "Login failed" }
            _loading.value = false
        }
    }

    fun googleLogin(idToken: String) {
        _loading.value = true
        viewModelScope.launch {
            repo.googleMobileLogin(idToken)
                .onSuccess { _authSuccess.value = it }
                .onFailure { _message.value = it.message ?: "Google Sign-In failed" }
            _loading.value = false
        }
    }

    fun sendOtp(email: String) {
        if (email.isBlank()) {
            _message.value = "Enter a valid email address"
            return
        }
        _loading.value = true
        viewModelScope.launch {
            repo.sendRegistrationOtp(email.trim())
                .onSuccess {
                    _otpSent.value = true
                    _message.value = it
                }
                .onFailure { _message.value = it.message ?: "Failed to send OTP" }
            _loading.value = false
        }
    }

    fun verifyOtp(email: String, otp: String) {
        if (otp.isBlank()) {
            _message.value = "Enter the OTP sent to your email"
            return
        }
        _loading.value = true
        viewModelScope.launch {
            repo.verifyRegistrationOtp(email.trim(), otp.trim())
                .onSuccess {
                    _registrationToken.value = it
                    _message.value = "Email verified! Set your name and password."
                }
                .onFailure { _message.value = it.message ?: "OTP verification failed" }
            _loading.value = false
        }
    }

    fun completeRegistration(fullName: String, email: String, password: String) {
        val regToken = _registrationToken.value
        if (regToken.isNullOrBlank()) {
            _message.value = "Please verify your email OTP first"
            return
        }
        if (fullName.isBlank() || password.length < 6) {
            _message.value = "Enter your full name and a password (6+ chars)"
            return
        }
        _loading.value = true
        viewModelScope.launch {
            repo.completeRegistration(fullName.trim(), email.trim(), password, regToken)
                .onSuccess { _authSuccess.value = it }
                .onFailure { _message.value = it.message ?: "Registration failed" }
            _loading.value = false
        }
    }

    fun forgotPassword(email: String) {
        if (email.isBlank()) {
            _message.value = "Enter your account email first"
            return
        }
        _loading.value = true
        viewModelScope.launch {
            repo.requestPasswordReset(email.trim())
                .onSuccess { _message.value = it }
                .onFailure { _message.value = it.message ?: "Password reset failed" }
            _loading.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
