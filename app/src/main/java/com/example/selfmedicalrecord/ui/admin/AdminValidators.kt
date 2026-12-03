package com.example.selfmedicalrecord.ui.admin

import android.util.Patterns
import androidx.annotation.StringRes
import com.example.selfmedicalrecord.R

/** Validasi form konfigurasi endpoint. Mengembalikan id string error, atau null jika valid. */
object AdminValidators {

    @StringRes
    fun serverUrl(value: String): Int? {
        val url = value.trim()
        return when {
            url.isEmpty() -> R.string.admin_error_url_required
            !(url.startsWith("https://") || url.startsWith("http://")) ||
                !Patterns.WEB_URL.matcher(url).matches() -> R.string.admin_error_url_invalid
            else -> null
        }
    }

    @StringRes
    fun username(value: String): Int? =
        if (value.isBlank()) R.string.admin_error_username_required else null

    @StringRes
    fun password(value: String): Int? =
        if (value.isEmpty()) R.string.admin_error_password_required else null
}
