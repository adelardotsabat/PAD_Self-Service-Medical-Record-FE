package com.example.selfmedicalrecord.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.example.selfmedicalrecord.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Memuat foto profil dari URL tanpa library tambahan.
 *
 * - Avatar bawaan backend (inisial berformat SVG) TIDAK diunduh: tampilkan [placeholder] saja.
 * - Alamat dari backend bisa memakai host yang salah (mis. http://localhost dari APP_URL),
 *   jadi scheme/host/port diganti dengan yang dipakai app untuk memanggil API (BASE_URL).
 * - Hasil disimpan di memori supaya pindah tab tidak mengunduh ulang.
 */
object AvatarLoader {

    private const val MAX_SIDE_PX = 384

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val cache = LruCache<String, Bitmap>(8)

    /**
     * Tampilkan foto di [view]. Dipanggil dari coroutine (pakai collectLatest supaya
     * permintaan lama dibatalkan). Bila tidak ada foto: pakai [placeholder], atau
     * sembunyikan [view] bila [placeholder] null (untuk lapisan foto di atas ikon).
     */
    suspend fun show(view: ImageView, url: String?, @DrawableRes placeholder: Int?) {
        val bitmap = url?.let { load(it) }
        when {
            bitmap != null -> {
                view.setImageBitmap(bitmap)
                view.isVisible = true
            }
            placeholder != null -> {
                view.setImageResource(placeholder)
                view.isVisible = true
            }
            else -> view.isVisible = false
        }
    }

    private suspend fun load(rawUrl: String): Bitmap? {
        if (rawUrl.contains("/avatar/default")) return null
        val url = rebase(rawUrl) ?: return null
        cache.get(url)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) { fetch(url) } ?: return null
        cache.put(url, bitmap)
        return bitmap
    }

    /** Ganti scheme/host/port URL foto dengan milik BASE_URL; path-nya tetap. */
    private fun rebase(raw: String): String? {
        val parsed = raw.toHttpUrlOrNull() ?: return null
        val base = BuildConfig.BASE_URL.toHttpUrlOrNull() ?: return raw
        return parsed.newBuilder()
            .scheme(base.scheme)
            .host(base.host)
            .port(base.port)
            .build()
            .toString()
    }

    private fun fetch(url: String): Bitmap? {
        return try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                decode(bytes)
            }
        } catch (e: IOException) {
            null
        }
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE_PX) sample *= 2
        return BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
}
