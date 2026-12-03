package com.example.selfmedicalrecord.data.food

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.selfmedicalrecord.data.remote.ApiService
import com.example.selfmedicalrecord.data.remote.CalorieEstimateData
import com.example.selfmedicalrecord.data.remote.safeApiCall
import com.example.selfmedicalrecord.utils.decodeSampledBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Estimasi kalori lewat POST /calorie-estimation.
 *
 * Catatan: saat ini backend mengembalikan data SIMULASI yang sama untuk foto apa pun
 * (is_mock = true). Kontraknya sudah final, jadi saat backend memakai model AI sungguhan,
 * app tidak perlu diubah.
 */
class RemoteFoodCalorieRepository(
    private val context: Context,
    private val api: ApiService
) : FoodCalorieRepository {

    override suspend fun estimate(imageUri: Uri): Result<CalorieEstimate> {
        val jpeg = withContext(Dispatchers.IO) { prepareJpeg(imageUri) }
            ?: return Result.failure(IOException("Foto tidak bisa dibaca"))

        val part = MultipartBody.Part.createFormData(
            "image", "food.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())
        )
        return safeApiCall { api.estimateCalories(part) }.mapCatching { envelope ->
            checkNotNull(envelope.data) { "Server tidak mengirim hasil estimasi" }.toEstimate()
        }
    }

    /** Kecilkan (sisi terpanjang maks 1280 px, putar sesuai EXIF) lalu jadikan JPEG; batas server 5 MB. */
    private fun prepareJpeg(uri: Uri): ByteArray? {
        val bitmap = decodeSampledBitmap(context, uri, MAX_SIDE_PX) ?: return null
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            out.toByteArray()
        }
    }

    private fun CalorieEstimateData.toEstimate() = CalorieEstimate(
        totalMinKcal = totalMin,
        totalMaxKcal = totalMax,
        accuracyPercent = null,
        items = foods.orEmpty().map { FoodItemEstimate(it.name.orEmpty(), it.min, it.max) },
        isSimulation = isMock,
        disclaimer = disclaimer
    )

    private companion object {
        const val MAX_SIDE_PX = 1280
        const val JPEG_QUALITY = 85
    }
}
