package com.example.selfmedicalrecord.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.Query

/** Daftar endpoint backend Laravel. Base URL berakhir di /api/, jadi path ditulis tanpa awalan. */
interface ApiService {

    @POST("login")
    suspend fun login(@Body body: LoginRequest): Response<ApiEnvelope<AuthData>>

    /** Masuk dengan Google. 401 = token ditolak, 403 = akun nonaktif, 409 = email ada tapi belum terverifikasi. */
    @POST("auth/google")
    suspend fun googleLogin(@Body body: GoogleLoginRequest): Response<ApiEnvelope<AuthData>>

    @POST("register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiEnvelope<Any>>

    @POST("email/verify")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): Response<ApiEnvelope<Any>>

    @POST("email/resend-code")
    suspend fun resendEmailCode(@Body body: ResendCodeRequest): Response<ApiEnvelope<Any>>

    @POST("password/forgot")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): Response<ApiEnvelope<Any>>

    @POST("password/verify-code")
    suspend fun verifyResetCode(@Body body: VerifyResetCodeRequest): Response<ApiEnvelope<ResetTokenData>>

    @POST("password/reset")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): Response<ApiEnvelope<Any>>

    /** Data akun yang sedang login. Backend mengirim objek user langsung di `data`. */
    @GET("me")
    suspend fun me(): Response<ApiEnvelope<UserDto>>

    /** Riwayat pengukuran milik pengguna, terbaru dulu, dibagi per halaman. */
    @GET("health-records")
    suspend fun healthRecords(
        @Query("per_page") perPage: Int,
        @Query("page") page: Int
    ): Response<ApiEnvelope<PageDto<HealthRecordDto>>>

    @POST("health-records")
    suspend fun addHealthRecord(@Body body: CreateHealthRecordRequest): Response<ApiEnvelope<HealthRecordDto>>

    /** Catatan mandiri milik pengguna, terbaru dulu. */
    @GET("personal-medical-records")
    suspend fun personalRecords(
        @Query("per_page") perPage: Int,
        @Query("page") page: Int
    ): Response<ApiEnvelope<PageDto<PersonalRecordDto>>>

    @POST("personal-medical-records")
    suspend fun addPersonalRecord(@Body body: PersonalRecordRequest): Response<ApiEnvelope<PersonalRecordDto>>

    @PUT("personal-medical-records/{id}")
    suspend fun updatePersonalRecord(
        @Path("id") id: Long,
        @Body body: PersonalRecordRequest
    ): Response<ApiEnvelope<PersonalRecordDto>>

    /** Hapus catatan mandiri milik pengguna. 404 = catatan sudah tidak ada. */
    @DELETE("personal-medical-records/{id}")
    suspend fun deletePersonalRecord(@Path("id") id: Long): Response<ApiEnvelope<Any>>

    /** Catatan klinik (OpenMRS). Bisa gagal 503 bila layanan klinik belum siap. */
    @GET("medical-records")
    suspend fun clinicRecords(
        @Query("page") page: Int,
        @Query("per_page") perPage: Int
    ): Response<ApiEnvelope<ClinicRecordsData>>

    /** Ganti kata sandi. 422: current_password salah / password sama dengan yang lama. 429: terlalu sering. */
    @PUT("profile/password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ApiEnvelope<Any>>

    @PUT("profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): Response<ApiEnvelope<Any>>

    /** Unggah foto profil (field multipart "photo": jpeg/png/webp, maks 5 MB). */
    @Multipart
    @POST("profile/photo")
    suspend fun uploadProfilePhoto(@Part photo: MultipartBody.Part): Response<ApiEnvelope<ProfilePhotoData>>

    /** Estimasi kalori dari foto makanan (field multipart "image": jpeg/png/webp, maks 5 MB). */
    @Multipart
    @POST("calorie-estimation")
    suspend fun estimateCalories(@Part image: MultipartBody.Part): Response<ApiEnvelope<CalorieEstimateData>>

    @POST("logout")
    suspend fun logout(): Response<ApiEnvelope<Any>>

    // ---- Admin (hanya akun ADMIN; selain itu backend membalas 403) ----

    /** Log gabungan. category: ALL, LOGIN, DATA, SYSTEM, ERROR. per_page maksimal 100. */
    @GET("admin/logs")
    suspend fun adminLogs(
        @Query("category") category: String,
        @Query("per_page") perPage: Int,
        @Query("page") page: Int
    ): Response<ApiEnvelope<AdminLogsData>>

    /** Daftar akun (terbaru dulu). per_page maksimal 100. */
    @GET("admin/users")
    suspend fun adminUsers(
        @Query("per_page") perPage: Int,
        @Query("page") page: Int
    ): Response<ApiEnvelope<PageDto<AdminUserDto>>>

    /** Buat akun baru. 201 = berhasil, 422 = validasi gagal (mis. email sudah terdaftar). */
    @POST("admin/users")
    suspend fun adminCreateUser(
        @Body body: AdminCreateUserRequest
    ): Response<ApiEnvelope<AdminUserDto>>

    /** Aktifkan / nonaktifkan akun. 403 = akun sendiri, 422 = admin aktif terakhir. */
    @PATCH("admin/users/{id}/status")
    suspend fun adminSetUserStatus(
        @Path("id") id: Long,
        @Body body: AdminUserStatusRequest
    ): Response<ApiEnvelope<AdminUserDto>>

    /** Konfigurasi OpenMRS tersimpan. 404 = belum pernah diatur. */
    @GET("admin/openmrs/config")
    suspend fun adminOpenMrsConfig(): Response<ApiEnvelope<OpenMrsConfigDto>>

    /** Simpan konfigurasi OpenMRS. 422 = URL ditolak atau isian tidak valid. */
    @PUT("admin/openmrs/config")
    suspend fun adminSaveOpenMrsConfig(
        @Body body: OpenMrsConfigRequest
    ): Response<ApiEnvelope<OpenMrsConfigDto>>

    /** Menguji konfigurasi AKTIF yang sudah tersimpan (bukan isi form). */
    @POST("admin/openmrs/test-connection")
    suspend fun adminOpenMrsTest(): Response<ApiEnvelope<OpenMrsTestData>>

    /** Ringkasan admin; dipakai untuk jumlah akun total/aktif/nonaktif. */
    @GET("admin/dashboard")
    suspend fun adminDashboard(): Response<ApiEnvelope<AdminDashboardData>>
}
