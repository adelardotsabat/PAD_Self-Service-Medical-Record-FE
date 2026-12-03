package com.example.selfmedicalrecord.data.remote

import com.google.gson.annotations.SerializedName

/** Isi `data` dari POST calorie-estimation. Kolom lain (foto, label) tidak dipakai app. */
data class CalorieEstimateData(
    @SerializedName("total_calories_min") val totalMin: Int = 0,
    @SerializedName("total_calories_max") val totalMax: Int = 0,
    /** True selama backend masih memakai data simulasi. */
    @SerializedName("is_mock") val isMock: Boolean = false,
    val disclaimer: String? = null,
    val foods: List<CalorieFoodDto>? = null
)

data class CalorieFoodDto(
    val name: String? = null,
    @SerializedName("calories_min") val min: Int = 0,
    @SerializedName("calories_max") val max: Int = 0
)
