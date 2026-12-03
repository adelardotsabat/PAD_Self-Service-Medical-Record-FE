package com.example.selfmedicalrecord.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.selfmedicalrecord.R
import com.example.selfmedicalrecord.databinding.ActivityLoginBinding
import com.example.selfmedicalrecord.utils.applySystemBarInsetsAsPadding
import com.example.selfmedicalrecord.utils.hideKeyboard
import com.example.selfmedicalrecord.utils.showMessage
import androidx.core.widget.doAfterTextChanged
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarInsetsAsPadding()

        setupListeners()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.etEmail.doAfterTextChanged { viewModel.onInputChanged() }
        binding.etPassword.doAfterTextChanged { viewModel.onInputChanged() }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }

        binding.btnLogin.setOnClickListener { submit() }
        binding.tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.tvForgotPassword.setOnClickListener {
            val intent = Intent(this, ForgotPasswordActivity::class.java)
                .putExtra(ForgotPasswordActivity.EXTRA_EMAIL, binding.etEmail.text?.toString().orEmpty())
            startActivity(intent)
        }
        binding.btnGoogle.setOnClickListener { startGoogleLogin() }
    }

    private fun startGoogleLogin() {
        hideKeyboard()
        lifecycleScope.launch {
            GoogleSignInHelper.getIdToken(this@LoginActivity)
                .onSuccess { viewModel.loginWithGoogle(it) }
                .onFailure { error ->
                    GoogleSignInHelper.messageFor(error)?.let { viewModel.onGoogleFailed(it) }
                }
        }
    }

    private fun submit() {
        hideKeyboard()
        viewModel.login(
            email = binding.etEmail.text?.toString().orEmpty(),
            password = binding.etPassword.text?.toString().orEmpty()
        )
    }

    private fun render(state: LoginUiState) {
        binding.tilEmail.error = state.emailError?.let { getString(it) }
        binding.tilPassword.error = state.passwordError?.let { getString(it) }
        binding.tvFormError.showMessage(state.formError)

        binding.btnLogin.isEnabled = !state.isLoading
        binding.btnGoogle.isEnabled = !state.isLoading
        binding.btnLogin.setText(if (state.isLoading) R.string.action_loading else R.string.action_login)

        if (state.isSuccess) {
            startActivity(SessionRouter.homeIntent(this))
            finish()
        }
    }
}
