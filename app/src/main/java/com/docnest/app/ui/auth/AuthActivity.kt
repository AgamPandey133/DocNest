package com.docnest.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.lifecycleScope
import com.docnest.app.BuildConfig
import com.docnest.app.databinding.ActivityAuthBinding
import com.docnest.app.ui.main.MainActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val viewModel: AuthViewModel by viewModels()
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (viewModel.isLoggedIn()) {
            navigateToMain()
            return
        }

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        binding.btnSwitchMode.setOnClickListener {
            isRegisterMode = !isRegisterMode
            updateModeUi()
        }

        binding.btnPrimaryAuth.setOnClickListener {
            val email = binding.etEmail.text?.toString().orEmpty()
            val password = binding.etPassword.text?.toString().orEmpty()
            if (!isRegisterMode) {
                viewModel.login(email, password)
            } else {
                val regToken = viewModel.registrationToken.value
                val otpSent = viewModel.otpSent.value == true
                when {
                    regToken != null -> {
                        val name = binding.etFullName.text?.toString().orEmpty()
                        viewModel.completeRegistration(name, email, password)
                    }
                    otpSent -> {
                        val otp = binding.etOtp.text?.toString().orEmpty()
                        viewModel.verifyOtp(email, otp)
                    }
                    else -> viewModel.sendOtp(email)
                }
            }
        }

        binding.btnGoogleSignIn.setOnClickListener {
            launchGoogleSignIn()
        }

        binding.tvForgotPassword.setOnClickListener {
            val email = binding.etEmail.text?.toString().orEmpty()
            viewModel.forgotPassword(email)
        }

        binding.btnServerConfig.setOnClickListener {
            showServerUrlDialog()
        }
    }

    private fun updateModeUi() {
        if (isRegisterMode) {
            binding.tvAuthTitle.text = "Create your DocNest account"
            binding.btnSwitchMode.text = "Already have an account? Sign In"
            binding.tvForgotPassword.visibility = View.GONE
            refreshRegisterFields()
        } else {
            binding.tvAuthTitle.text = "Welcome back to DocNest"
            binding.btnSwitchMode.text = "New to DocNest? Create an account"
            binding.tilFullName.visibility = View.GONE
            binding.tilOtp.visibility = View.GONE
            binding.tilPassword.visibility = View.VISIBLE
            binding.tvForgotPassword.visibility = View.VISIBLE
            binding.btnPrimaryAuth.text = "Sign In"
        }
    }

    private fun refreshRegisterFields() {
        if (!isRegisterMode) return
        val hasToken = !viewModel.registrationToken.value.isNullOrBlank()
        val otpSent = viewModel.otpSent.value == true
        when {
            hasToken -> {
                binding.tilOtp.visibility = View.GONE
                binding.tilFullName.visibility = View.VISIBLE
                binding.tilPassword.visibility = View.VISIBLE
                binding.btnPrimaryAuth.text = "Complete Registration"
            }
            otpSent -> {
                binding.tilOtp.visibility = View.VISIBLE
                binding.tilFullName.visibility = View.GONE
                binding.tilPassword.visibility = View.GONE
                binding.btnPrimaryAuth.text = "Verify Email OTP"
            }
            else -> {
                binding.tilOtp.visibility = View.GONE
                binding.tilFullName.visibility = View.GONE
                binding.tilPassword.visibility = View.GONE
                binding.btnPrimaryAuth.text = "Send Verification OTP"
            }
        }
    }

    private fun observeViewModel() {
        viewModel.loading.observe(this) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
            binding.btnPrimaryAuth.isEnabled = !loading
            binding.btnGoogleSignIn.isEnabled = !loading
        }

        viewModel.otpSent.observe(this) { refreshRegisterFields() }
        viewModel.registrationToken.observe(this) { refreshRegisterFields() }

        viewModel.authSuccess.observe(this) { user ->
            if (user != null) {
                navigateToMain()
            }
        }

        viewModel.message.observe(this) { msg ->
            if (!msg.isNullOrBlank()) {
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                viewModel.clearMessage()
            }
        }
    }

    private fun launchGoogleSignIn() {
        val credentialManager = CredentialManager.create(this)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(this@AuthActivity, request)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    viewModel.googleLogin(googleCred.idToken)
                } else {
                    Snackbar.make(binding.root, "Unsupported Google credential type", Snackbar.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Snackbar.make(
                    binding.root,
                    "Google Sign-In unavailable (${e.localizedMessage ?: "check Web Client ID"})",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showServerUrlDialog() {
        val input = EditText(this).apply {
            setText(viewModel.getBaseUrl())
            hint = "http://10.0.2.2:8080/"
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Backend Server URL")
            .setMessage("Configure your DocNest API base URL")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http")) {
                    viewModel.updateBaseUrl(url)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
