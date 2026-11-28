package com.example.data.repository

import com.example.data.local.MalTokenBundle
import com.example.data.local.MalTokenCryptoStore
import com.example.data.local.dao.AnimeDao
import com.example.data.local.dao.EpisodeDao
import com.example.data.local.dao.MalSyncQueueDao
import com.example.data.local.entity.MalSyncQueueEntity
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.remote.MalApiService
import com.example.data.remote.MalAuthApiService
import com.example.data.remote.MalCallbackResult
import com.example.data.remote.MalPkceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class MalSyncUiState(
  val clientId: String = "",
  val isLoggedIn: Boolean = false,
  val username: String = "",
  val avatarUrl: String = "",
  val isAuthorizing: Boolean = false,
  val isSyncing: Boolean = false,
  val pendingQueueCount: Int = 0,
  val lastSyncTimestamp: Long = 0L,
  val lastError: String? = null,
  val statusMessage: String? = null
)

private data class EphemeralMalState(
  val hasTokensOverride: Boolean? = null,
  val isAuthorizing: Boolean = false,
  val isSyncing: Boolean = false,
  val lastError: String? = null,
  val statusMessage: String? = null
)

@Singleton
class MalSyncRepository @Inject constructor(
  private val animeDao: AnimeDao,
  private val episodeDao: EpisodeDao,
  private val malSyncQueueDao: MalSyncQueueDao,
  private val tokenStore: MalTokenCryptoStore,
  private val settingsDataStore: AppSettingsDataStore,
  private val malAuthApiService: MalAuthApiService,
  private val malApiService: MalApiService
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val syncMutex = Mutex()
  private val ephemeralState = MutableStateFlow(
    EphemeralMalState(hasTokensOverride = tokenStore.hasTokens())
  )

  val syncState: StateFlow<MalSyncUiState> = combine(
    settingsDataStore.settingsFlow,
    malSyncQueueDao.observePendingCount(),
    ephemeralState
  ) { settings, pendingCount, eph ->
    val hasTokens = eph.hasTokensOverride ?: tokenStore.hasTokens()
    MalSyncUiState(
      clientId = settings.malClientId,
      isLoggedIn = hasTokens && settings.malUsername.isNotBlank(),
      username = settings.malUsername,
      avatarUrl = settings.malAvatarUrl,
      isAuthorizing = eph.isAuthorizing,
      isSyncing = eph.isSyncing,
      pendingQueueCount = pendingCount,
      lastSyncTimestamp = settings.malLastSyncTimestamp,
      lastError = eph.lastError,
      statusMessage = eph.statusMessage
    )
  }.stateIn(
    scope = scope,
    started = SharingStarted.Eagerly,
    initialValue = MalSyncUiState(isLoggedIn = tokenStore.hasTokens())
  )

  suspend fun saveClientId(clientId: String) {
    settingsDataStore.setMalClientId(clientId.trim())
    clearFeedback()
  }

  suspend fun startOAuthLogin(rawClientId: String): Result<String> = withContext(Dispatchers.IO) {
    val clientId = rawClientId.trim()
    if (clientId.isBlank()) {
      val msg = "Masukkan Client ID MyAnimeList terlebih dahulu."
      ephemeralState.value = ephemeralState.value.copy(lastError = msg, statusMessage = null)
      return@withContext Result.failure(IllegalArgumentException(msg))
    }

    settingsDataStore.setMalClientId(clientId)
    val verifier = MalPkceHelper.generateCodeVerifier()
    val state = MalPkceHelper.generateState()
    tokenStore.savePendingPkce(state = state, codeVerifier = verifier)
    ephemeralState.value = ephemeralState.value.copy(
      isAuthorizing = true,
      lastError = null,
      statusMessage = null
    )
    Result.success(MalPkceHelper.buildAuthorizeUrl(clientId, verifier, state))
  }

  suspend fun handleOAuthCallback(uriString: String) = withContext(Dispatchers.IO) {
    syncMutex.withLock {
      val pending = tokenStore.consumePendingPkce()
      if (pending == null) {
        ephemeralState.value = ephemeralState.value.copy(
          isAuthorizing = false,
          lastError = "Sesi login MyAnimeList tidak ditemukan atau kedaluwarsa. Coba masuk lagi.",
          statusMessage = null
        )
        return@withLock
      }

      val (expectedState, codeVerifier) = pending
      when (val parsed = MalPkceHelper.parseCallback(uriString, expectedState)) {
        MalCallbackResult.AccessDenied -> {
          ephemeralState.value = ephemeralState.value.copy(
            isAuthorizing = false,
            lastError = "Izin akses MyAnimeList ditolak.",
            statusMessage = null
          )
          return@withLock
        }
        MalCallbackResult.StateMismatch -> {
          ephemeralState.value = ephemeralState.value.copy(
            isAuthorizing = false,
            lastError = "Verifikasi keamanan OAuth (state) gagal. Silakan coba masuk lagi.",
            statusMessage = null
          )
          return@withLock
        }
        is MalCallbackResult.Error -> {
          ephemeralState.value = ephemeralState.value.copy(
            isAuthorizing = false,
            lastError = parsed.description?.takeIf { it.isNotBlank() }
              ?: "Login MyAnimeList gagal (${parsed.error}).",
            statusMessage = null
          )
          return@withLock
        }
        MalCallbackResult.Invalid -> {
          ephemeralState.value = ephemeralState.value.copy(
            isAuthorizing = false,
            lastError = "Respons callback MyAnimeList tidak valid.",
            statusMessage = null
          )
          return@withLock
        }
        is MalCallbackResult.Success -> {
          val clientId = settingsDataStore.settingsFlow.first().malClientId.trim()
          if (clientId.isBlank()) {
            ephemeralState.value = ephemeralState.value.copy(
              isAuthorizing = false,
              lastError = "Client ID MyAnimeList kosong.",
              statusMessage = null
            )
            return@withLock
          }

          ephemeralState.value = ephemeralState.value.copy(
            isAuthorizing = true,
            lastError = null,
            statusMessage = "Menghubungkan ke MyAnimeList..."
          )

          runCatching {
            val tokenDto = malAuthApiService.exchangeAuthorizationCode(
              clientId = clientId,
              code = parsed.code,
              codeVerifier = codeVerifier
            )
            tokenStore.saveTokens(
              accessToken = tokenDto.accessToken,
              refreshToken = tokenDto.refreshToken,
              expiresInSeconds = tokenDto.expiresIn
            )
            val profile = malApiService.getMyProfile("Bearer ${tokenDto.accessToken}")
            settingsDataStore.setMalUserProfile(
              username = profile.name,
              avatarUrl = profile.picture.orEmpty()
            )
            ephemeralState.value = ephemeralState.value.copy(
              hasTokensOverride = true,
              isAuthorizing = false,
              lastError = null,
              statusMessage = "Masuk sebagai ${profile.name}"
            )
          }.onFailure { throwable ->
            ephemeralState.value = ephemeralState.value.copy(
              hasTokensOverride = tokenStore.hasTokens(),
              isAuthorizing = false,
              lastError = mapErrorToIndonesian(throwable),
              statusMessage = null
            )
          }
        }
      }
    }

    if (tokenStore.hasTokens()) {
      syncNow()
    }
  }

  suspend fun logout() = withContext(Dispatchers.IO) {
    syncMutex.withLock {
      tokenStore.clearAll()
      malSyncQueueDao.clearAll()
      settingsDataStore.clearMalAccountProfile()
      ephemeralState.value = EphemeralMalState(
        hasTokensOverride = false,
        isAuthorizing = false,
        isSyncing = false,
        lastError = null,
        statusMessage = "Keluar dari MyAnimeList."
      )
    }
  }

  suspend fun pushAnimeState(animeId: Long) = withContext(Dispatchers.IO) {
    if (!tokenStore.hasTokens()) return@withContext
    val anime = animeDao.getById(animeId) ?: return@withContext
    val malId = anime.malId ?: return@withContext

    val episodes = episodeDao.observeEpisodesForAnime(animeId).first()
    val watchedCount = episodes.count { it.isWatched }.coerceAtLeast(0)
    val safeStatus = normalizeStatus(anime.malStatus)
    val safeScore = anime.malUserScore?.coerceIn(0, 10)
    val nextHash = buildSyncHash(malId, safeStatus, safeScore, watchedCount)

    if (nextHash == anime.malLastSyncedHash) {
      malSyncQueueDao.deleteByAnimeId(animeId)
      return@withContext
    }

    syncMutex.withLock {
      val result = executeWithValidToken { accessToken ->
        malApiService.updateMyListStatus(
          bearerToken = "Bearer $accessToken",
          animeId = malId,
          status = safeStatus,
          score = safeScore,
          numWatchedEpisodes = watchedCount
        )
      }

      result.onSuccess {
        animeDao.updateMalLastSyncedHash(animeId, nextHash)
        malSyncQueueDao.deleteByAnimeId(animeId)
        settingsDataStore.setMalLastSyncTimestamp(System.currentTimeMillis())
        ephemeralState.value = ephemeralState.value.copy(lastError = null)
      }.onFailure { throwable ->
        val errMsg = mapErrorToIndonesian(throwable)
        malSyncQueueDao.upsert(
          MalSyncQueueEntity(
            animeId = animeId,
            malId = malId,
            status = safeStatus,
            score = safeScore,
            numWatchedEpisodes = watchedCount,
            updatedAt = System.currentTimeMillis(),
            retryCount = 1,
            lastError = errMsg
          )
        )
        ephemeralState.value = ephemeralState.value.copy(lastError = errMsg)
      }
    }
  }

  suspend fun flushPendingQueueOnLaunch() = withContext(Dispatchers.IO) {
    if (!tokenStore.hasTokens()) return@withContext
    val pending = malSyncQueueDao.getAllPending()
    if (pending.isEmpty()) return@withContext
    syncMutex.withLock {
      flushPendingQueueLocked()
    }
  }

  suspend fun syncNow(): Result<Int> = withContext(Dispatchers.IO) {
    if (!tokenStore.hasTokens()) {
      val msg = "Masuk ke MyAnimeList terlebih dahulu untuk menyinkronkan."
      ephemeralState.value = ephemeralState.value.copy(lastError = msg, statusMessage = null)
      return@withContext Result.failure(IllegalStateException(msg))
    }

    syncMutex.withLock {
      ephemeralState.value = ephemeralState.value.copy(
        isSyncing = true,
        lastError = null,
        statusMessage = "Menyinkronkan daftar MyAnimeList..."
      )

      val flushError = flushPendingQueueLocked()
      if (flushError != null && isAuthFatalError(flushError)) {
        val msg = mapErrorToIndonesian(flushError)
        ephemeralState.value = ephemeralState.value.copy(
          isSyncing = false,
          lastError = msg,
          statusMessage = null
        )
        return@withLock Result.failure(flushError)
      }

      var updatedCount = 0
      val pullResult = executeWithValidToken { accessToken ->
        var offset = 0
        var pageCount = 0
        do {
          val page = malApiService.getMyAnimeList(
            bearerToken = "Bearer $accessToken",
            limit = 500,
            offset = offset
          )
          for (item in page.data) {
            val remoteStatusDto = item.listStatus ?: continue
            val localAnime = animeDao.getByMalId(item.node.id) ?: continue
            val remoteStatus = normalizeStatus(remoteStatusDto.status)
            val remoteScore = remoteStatusDto.score.takeIf { it in 1..10 }
            val remoteWatched = remoteStatusDto.numWatchedEpisodes.coerceAtLeast(0)

            val changed = localAnime.malStatus != remoteStatus ||
              localAnime.malUserScore != remoteScore ||
              localAnime.malEpisodesWatched != remoteWatched

            if (changed) {
              // Never overwrite EpisodeEntity.isWatched or EpisodeEntity.lastPositionMs
              val newHash = buildSyncHash(item.node.id, remoteStatus, remoteScore, remoteWatched)
              animeDao.updateMalImportedState(
                animeId = localAnime.id,
                malStatus = remoteStatus,
                malUserScore = remoteScore,
                malEpisodesWatched = remoteWatched,
                malLastSyncedHash = newHash
              )
              updatedCount++
            }
          }
          offset += page.data.size
          pageCount++
        } while (!page.paging?.next.isNullOrBlank() && page.data.isNotEmpty() && pageCount < 10)
      }

      pullResult.onSuccess {
        val now = System.currentTimeMillis()
        settingsDataStore.setMalLastSyncTimestamp(now)
        val msg = if (updatedCount > 0) {
          "Sinkronisasi selesai ($updatedCount judul diperbarui)."
        } else {
          "Sinkronisasi selesai."
        }
        ephemeralState.value = ephemeralState.value.copy(
          isSyncing = false,
          lastError = flushError?.let { mapErrorToIndonesian(it) },
          statusMessage = msg
        )
        return@withLock Result.success(updatedCount)
      }.onFailure { throwable ->
        val msg = mapErrorToIndonesian(throwable)
        ephemeralState.value = ephemeralState.value.copy(
          isSyncing = false,
          lastError = msg,
          statusMessage = null
        )
        return@withLock Result.failure(throwable)
      }
      Result.success(updatedCount)
    }
  }

  fun clearFeedback() {
    ephemeralState.value = ephemeralState.value.copy(
      lastError = null,
      statusMessage = null,
      isAuthorizing = false
    )
  }

  private suspend fun flushPendingQueueLocked(): Throwable? {
    val pending = malSyncQueueDao.getAllPending()
    if (pending.isEmpty()) return null
    var lastFailure: Throwable? = null
    for (entry in pending) {
      val result = executeWithValidToken { accessToken ->
        malApiService.updateMyListStatus(
          bearerToken = "Bearer $accessToken",
          animeId = entry.malId,
          status = normalizeStatus(entry.status),
          score = entry.score?.coerceIn(0, 10),
          numWatchedEpisodes = entry.numWatchedEpisodes.coerceAtLeast(0)
        )
      }
      result.onSuccess {
        val hash = buildSyncHash(
          malId = entry.malId,
          status = normalizeStatus(entry.status),
          score = entry.score?.coerceIn(0, 10),
          watchedCount = entry.numWatchedEpisodes.coerceAtLeast(0)
        )
        animeDao.updateMalLastSyncedHash(entry.animeId, hash)
        malSyncQueueDao.deleteByAnimeId(entry.animeId)
      }.onFailure { throwable ->
        lastFailure = throwable
        malSyncQueueDao.upsert(
          entry.copy(
            retryCount = entry.retryCount + 1,
            lastError = mapErrorToIndonesian(throwable)
          )
        )
      }
    }
    return lastFailure
  }

  private suspend fun <T> executeWithValidToken(block: suspend (String) -> T): Result<T> {
    val initialBundle = getOrRefreshTokenBundle(forceRefresh = false)
      ?: return Result.failure(IllegalStateException("Sesi MyAnimeList tidak ditemukan. Silakan masuk ulang."))

    val firstAttempt = runCatching { block(initialBundle.accessToken) }
    val exception = firstAttempt.exceptionOrNull()
    if (exception is HttpException && exception.code() == 401) {
      val refreshedBundle = getOrRefreshTokenBundle(forceRefresh = true)
        ?: return Result.failure(exception)
      return runCatching { block(refreshedBundle.accessToken) }
    }
    return firstAttempt
  }

  private suspend fun getOrRefreshTokenBundle(forceRefresh: Boolean): MalTokenBundle? {
    val current = tokenStore.getTokens() ?: return null
    if (!forceRefresh && !current.isExpiredOrNearExpiry()) {
      return current
    }
    val clientId = settingsDataStore.settingsFlow.first().malClientId.trim()
    if (clientId.isBlank() || current.refreshToken.isBlank()) {
      return if (forceRefresh) null else current
    }

    val refreshed = runCatching {
      malAuthApiService.refreshToken(
        clientId = clientId,
        refreshToken = current.refreshToken
      )
    }.getOrNull() ?: return if (forceRefresh) null else null

    tokenStore.saveTokens(
      accessToken = refreshed.accessToken,
      refreshToken = refreshed.refreshToken.ifBlank { current.refreshToken },
      expiresInSeconds = refreshed.expiresIn
    )
    ephemeralState.value = ephemeralState.value.copy(hasTokensOverride = true)
    return tokenStore.getTokens()
  }

  private fun isAuthFatalError(throwable: Throwable): Boolean {
    return throwable is HttpException && (throwable.code() == 401 || throwable.code() == 403)
  }

  private fun mapErrorToIndonesian(throwable: Throwable): String {
    return when (throwable) {
      is HttpException -> when (throwable.code()) {
        401 -> "Sesi MyAnimeList kedaluwarsa (401). Silakan masuk ulang di pengaturan Akun."
        403 -> "Akses ditolak oleh MyAnimeList (403). Periksa Client ID atau izin akun Anda."
        429 -> "Terlalu banyak permintaan ke MyAnimeList (429). Coba lagi beberapa saat."
        in 500..599 -> "Server MyAnimeList sedang bermasalah (${throwable.code()}). Coba lagi nanti."
        else -> "Gagal terhubung ke MyAnimeList (HTTP ${throwable.code()})."
      }
      is IOException -> "Tidak ada koneksi internet. Perubahan disimpan ke antrean sinkronisasi."
      else -> throwable.message?.takeIf { it.isNotBlank() }
        ?: "Terjadi kesalahan saat menyinkronkan dengan MyAnimeList."
    }
  }

  private fun normalizeStatus(status: String): String {
    return if (status in VALID_MAL_STATUSES) status else "watching"
  }

  private fun buildSyncHash(
    malId: Int,
    status: String,
    score: Int?,
    watchedCount: Int
  ): String {
    return "$malId|$status|${score ?: 0}|$watchedCount"
  }

  companion object {
    private val VALID_MAL_STATUSES = setOf(
      "watching",
      "completed",
      "on_hold",
      "dropped",
      "plan_to_watch"
    )
  }
}
