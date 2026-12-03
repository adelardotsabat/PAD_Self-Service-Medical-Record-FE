package com.example.selfmedicalrecord.data.auth

/**
 * Kontrak untuk autentikasi dan pendaftaran.
 *
 * Saat ini hanya diimplementasikan oleh [FakeAuthRepository]. Ketika API Laravel siap,
 * buat implementasi baru (Retrofit) dan ganti yang dipakai ViewModel; UI tidak perlu diubah.
 */
interface AuthRepository {
    suspend fun login(email: String, password: String): Result<Unit>

    /** Masuk dengan token ID Google; akun dibuat otomatis bila email belum terdaftar. */
    suspend fun loginWithGoogle(idToken: String): Result<Unit>

    /** Langkah 1 register: membuat akun dengan email dan kata sandi. */
    suspend fun register(email: String, password: String): Result<Unit>

    /** Memverifikasi email dengan kode 6 digit yang dikirim server setelah [register]. */
    suspend fun verifyEmail(email: String, code: String): Result<Unit>

    /** Meminta kode verifikasi baru (server membatasi satu kali per 60 detik). */
    suspend fun resendVerificationCode(email: String): Result<Unit>

    /** Langkah terakhir register: melengkapi data diri pasien (pengguna sudah login). */
    suspend fun saveProfile(profile: PatientProfile): Result<Unit>

    /** Lupa sandi langkah 1: kode 6 digit dikirim ke [email] (server membatasi satu kali per 60 detik). */
    suspend fun requestPasswordReset(email: String): Result<Unit>

    /** Lupa sandi langkah 2: menukar kode 6 digit dengan token reset sekali pakai. */
    suspend fun verifyPasswordResetCode(email: String, code: String): Result<String>

    /** Lupa sandi langkah 3: menetapkan kata sandi baru memakai token dari langkah 2. */
    suspend fun resetPassword(email: String, resetToken: String, newPassword: String): Result<Unit>

    /** Mengganti kata sandi saat sudah masuk. Gagal jika [currentPassword] salah. */
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>

    /** Keluar dari akun. Kelak: hapus token tersimpan dan beri tahu server. */
    suspend fun logout(): Result<Unit>
}

data class PatientProfile(
    val fullName: String,
    val nik: String,
    /** "MALE" atau "FEMALE"; null jika pengguna tidak memilih. */
    val gender: String?,
    /** Tanggal lahir sebagai epoch millis (UTC, tengah malam), apa adanya dari date picker. */
    val birthDateMillis: Long
)
