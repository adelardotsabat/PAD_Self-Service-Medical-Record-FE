package com.example.selfmedicalrecord.ui.auth

import android.content.Context
import androidx.annotation.StringRes
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.selfmedicalrecord.BuildConfig
import com.example.selfmedicalrecord.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * Meminta token ID Google lewat Credential Manager. Harus dipanggil dengan konteks Activity
 * karena Google menampilkan layar pilih akun. Token itu lalu dikirim ke backend (POST auth/google).
 */
object GoogleSignInHelper {

    suspend fun getIdToken(activityContext: Context): Result<String> {
        val option = GetGoogleIdOption.Builder()
            // false = tampilkan semua akun Google di perangkat, bukan hanya yang pernah dipakai di app ini.
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

        return try {
            val credential = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
                .credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                Result.failure(IllegalStateException("Jenis kredensial tidak dikenal"))
            }
        } catch (e: GetCredentialException) {
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            Result.failure(e)
        }
    }

    /** Pesan untuk pengguna; null bila pengguna sendiri membatalkan (tidak perlu pesan). */
    @StringRes
    fun messageFor(error: Throwable): Int? = when (error) {
        is GetCredentialCancellationException -> null
        is NoCredentialException -> R.string.error_google_no_account
        else -> R.string.error_google_failed
    }
}
