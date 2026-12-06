package com.example.selfmedicalrecord.data.admin

import com.example.selfmedicalrecord.data.remote.AdminCreateUserRequest
import com.example.selfmedicalrecord.data.remote.AdminUserStatusRequest
import com.example.selfmedicalrecord.data.remote.ApiException
import com.example.selfmedicalrecord.data.remote.ApiService
import com.example.selfmedicalrecord.data.remote.OpenMrsConfigRequest
import com.example.selfmedicalrecord.data.remote.OpenMrsCredentialRequest
import com.example.selfmedicalrecord.data.remote.safeApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Repository admin yang disambungkan ke backend SECARA BERTAHAP.
 *
 * Fungsi yang sudah di-override di sini memakai API sungguhan; sisanya diteruskan ke
 * [fallback] (data contoh) sampai fiturnya disambungkan satu per satu.
 *
 * Sudah tersambung: [logs], [users] / [refreshUsers], [userStats], [setUserActive],
 * [endpointConfig] / [saveEndpointConfig] / [pingEndpoint] (OpenMRS).
 * [addUser] (POST admin/users).
 * Belum ada endpoint di backend: [deleteUser] (gagal dengan [FeatureUnavailableException]).
 */
class RemoteAdminRepository(
    private val api: ApiService,
    private val fallback: AdminRepository = FakeAdminRepository()
) : AdminRepository by fallback {

    private val _users = MutableStateFlow<List<AdminUser>>(emptyList())
    override val users: StateFlow<List<AdminUser>> = _users.asStateFlow()

    /**
     * 100 log terbaru (aktivitas + error integrasi) dari GET admin/logs.
     * Filter Login/Data/Sistem dilakukan di layar, jadi cukup satu panggilan.
     */
    override suspend fun logs(): Result<List<LogEntry>> =
        safeApiCall { api.adminLogs(category = "ALL", perPage = 100, page = 1) }
            .map { envelope -> envelope.data?.items.orEmpty().map { it.toLogEntry() } }

    /** 100 akun terbaru dari GET admin/users (pencarian di layar bekerja pada daftar ini). */
    override suspend fun refreshUsers(): Result<Unit> =
        safeApiCall { api.adminUsers(perPage = 100, page = 1) }
            .map { envelope ->
                _users.value = envelope.data?.data.orEmpty().map { it.toAdminUser() }
            }

    /** Jumlah akun dihitung server atas SEMUA akun (dari GET admin/dashboard). */
    override suspend fun userStats(): Result<UserStats> =
        safeApiCall { api.adminDashboard() }
            .mapCatching { envelope ->
                val counts = envelope.data?.users ?: error("Ringkasan pengguna kosong")
                UserStats(total = counts.total, active = counts.active, inactive = counts.inactive)
            }

    override suspend fun setUserActive(id: Long, active: Boolean): Result<Unit> =
        safeApiCall { api.adminSetUserStatus(id, AdminUserStatusRequest(active)) }
            .map { envelope ->
                val updated = envelope.data?.toAdminUser()
                _users.update { list ->
                    list.map { user ->
                        when {
                            user.id != id -> user
                            updated != null -> updated
                            else -> user.copy(
                                status = if (active) AccountStatus.ACTIVE else AccountStatus.INACTIVE
                            )
                        }
                    }
                }
            }

    /** Belum pernah diatur (404) dianggap form kosong, bukan error. */
    override suspend fun endpointConfig(): Result<EndpointConfig> {
        val result = safeApiCall { api.adminOpenMrsConfig() }
        val error = result.exceptionOrNull()
        if (error is ApiException && error.httpCode == 404) {
            return Result.success(EndpointConfig("", "", "", enabled = false))
        }
        return result.map { envelope ->
            val dto = envelope.data
            EndpointConfig(
                serverUrl = dto?.endpointUrl.orEmpty(),
                username = "",
                password = "",
                enabled = dto?.isActive ?: false
            )
        }
    }

    override suspend fun saveEndpointConfig(config: EndpointConfig): Result<Unit> =
        safeApiCall {
            api.adminSaveOpenMrsConfig(
                OpenMrsConfigRequest(
                    endpointUrl = config.serverUrl,
                    credential = OpenMrsCredentialRequest(config.username, config.password),
                    isActive = config.enabled
                )
            )
        }.map { }

    /** Backend menguji konfigurasi yang sudah tersimpan; isi [config] tidak dikirim. */
    override suspend fun pingEndpoint(config: EndpointConfig): Result<Unit> =
        safeApiCall { api.adminOpenMrsTest() }
            .mapCatching { envelope ->
                if (envelope.data?.authenticated != true) error("Autentikasi gagal")
            }

    /**
     * POST admin/users. Backend memakai `password_confirmation`, jadi kata sandi dikirim dua kali
     * (layar sudah memastikan keduanya sama). Email yang sudah dipakai dibalas 422 dengan error di
     * kolom `email` dan diubah menjadi [EmailTakenException].
     */
    override suspend fun addUser(
        name: String,
        email: String,
        password: String,
        role: UserRole
    ): Result<Unit> {
        val request = AdminCreateUserRequest(
            name = name,
            email = email,
            password = password,
            passwordConfirmation = password,
            role = role.name
        )
        val result = safeApiCall { api.adminCreateUser(request) }
        val error = result.exceptionOrNull()
        if (error is ApiException) {
            val emailMessage = error.fieldErrors["email"]?.firstOrNull()
            if (emailMessage != null && emailMessage.contains("taken", ignoreCase = true)) {
                return Result.failure(EmailTakenException())
            }
        }
        return result.map { envelope ->
            val created = envelope.data?.toAdminUser()
            if (created != null) _users.update { list -> listOf(created) + list }
        }
    }

    override suspend fun deleteUser(id: Long): Result<Unit> =
        Result.failure(FeatureUnavailableException())
}
