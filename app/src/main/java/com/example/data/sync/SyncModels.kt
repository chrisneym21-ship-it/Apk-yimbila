package com.example.data.sync

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class SyncResponseDto(
    val version: Int = 1,
    val changes: List<SyncChangeDto> = emptyList(),
    val hasMore: Boolean = false,
    val until: String? = null,
    val nextCursor: String? = null,
)

@JsonClass(generateAdapter = true)
data class SyncChangeDto(
    val sequence: String? = null,
    val entity: String,
    val id: String,
    val changedAt: String = "",
    val operation: String,
    val data: Map<String, Any?>? = null,
)

interface SyncApiService {
    @GET("api/public/sync")
    suspend fun fetchChanges(
        @Query("cursor") cursor: String,
        @Query("limit") limit: Int = 200,
        @Query("until") until: String? = null,
    ): Response<SyncResponseDto>
}

sealed interface SyncResult {
    data class Success(
        val appliedChanges: Int,
        val contentsChanged: Boolean,
        val annoncesChanged: Boolean,
        val lastSyncedAtMs: Long,
    ) : SyncResult

    data class BadRequest(val message: String) : SyncResult
    data class RetryableError(val message: String) : SyncResult
    data class FatalError(val message: String) : SyncResult
}

data class SyncUiState(
    val isSyncing: Boolean = false,
    val lastSuccessAtMs: Long = 0L,
    val wifiOnly: Boolean = false,
    val lastErrorMessage: String? = null,
    val lastAppliedCount: Int = 0,
)

object SyncImageResolver {
    fun resolve(imagePath: String?, baseUrl: String = BuildConfig.SYNC_BASE_URL): String? {
        val raw = imagePath?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            return raw
        }
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanPath = raw.trimStart('/')
        return if (cleanBase.isEmpty()) cleanPath else "$cleanBase/$cleanPath"
    }
}
