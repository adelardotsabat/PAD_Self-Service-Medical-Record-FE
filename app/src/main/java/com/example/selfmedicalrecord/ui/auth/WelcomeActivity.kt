package com.example.selfmedicalrecord.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.selfmedicalrecord.data.ServiceLocator
import com.example.selfmedicalrecord.databinding.ActivityWelcomeBinding
import com.example.selfmedicalrecord.utils.applySystemBarInsetsAsPadding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Layar pertama aplikasi: memilih cara masuk.
 * Masuk -> LoginActivity, Daftar -> RegisterActivity, Google -> masuk langsung dengan akun Google.
 */
class WelcomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWelcomeBinding
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Sesi masih ada (token tersimpan): langsung ke aplikasi.
        if (ServiceLocator.tokenStore.hasToken()) {
            startActivity(SessionRouter.homeIntent(this))
            finish()
            return
        }

        binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarInsetsAsPadding()

        binding.btnLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }
        binding.tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        binding.btnGoogle.setOnClickListener { startGoogleLogin() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.btnGoogle.isEnabled = !state.isLoading
                    state.formError?.let { message ->
                        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                        viewModel.onInputChanged()
                    }
                    if (state.isSuccess) {
                        startActivity(SessionRouter.homeIntent(this@WelcomeActivity))
                        finish()
                    }
                }
            }
        }
    }

    private fun startGoogleLogin() {
        lifecycleScope.launch {
            GoogleSignInHelper.getIdToken(this@WelcomeActivity)
                .onSuccess { viewModel.loginWithGoogle(it) }
                .onFailure { error ->
                    GoogleSignInHelper.messageFor(error)?.let { viewModel.onGoogleFailed(it) }
                }
        }
    }
}
