package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.PasteDao
import com.example.data.local.PasteEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.UserPreferencesState
import com.example.data.model.AppThemeMode
import com.example.data.model.PasteExpiration
import com.example.data.model.PasteFormats
import com.example.data.model.PastePrivacy
import com.example.data.model.PastebinException
import com.example.data.model.PastebinUserDetails
import com.example.data.remote.PastebinApiService
import com.example.data.remote.PastebinXmlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URI

class PastebinRepository(
    private val apiService: PastebinApiService,
    private val pasteDao: PasteDao,
    private val sessionPreferences: SessionPreferences
) {
    val allPastes: Flow<List<PasteEntity>> = pasteDao.observeAllPastes()
    val userPreferences: Flow<UserPreferencesState> = sessionPreferences.preferencesFlow

    fun observePaste(pasteKey: String): Flow<PasteEntity?> = pasteDao.observePaste(pasteKey)

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.PASTEBIN_API_KEY
        return key.isNotBlank() && key != "YOUR_PASTEBIN_API_KEY"
    }

    private fun requireApiKey(): String {
        val key = BuildConfig.PASTEBIN_API_KEY
        if (key.isBlank() || key == "YOUR_PASTEBIN_API_KEY") {
            throw PastebinException.MissingApiKey()
        }
        return key
    }

    /**
     * Parses a user-supplied paste key or pastebin.com URL safely, rejecting arbitrary non-Pastebin URLs.
     */
    fun extractPasteKey(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) throw PastebinException.InvalidPasteKey()

        val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            val uri = try {
                URI(trimmed)
            } catch (_: Exception) {
                throw PastebinException.InvalidPasteKey()
            }
            val host = uri.host?.lowercase() ?: throw PastebinException.InvalidPasteKey()
            if (host != "pastebin.com" && host != "www.pastebin.com") {
                throw PastebinException.InvalidPasteKey()
            }
            val segments = (uri.path ?: "")
                .split("/")
                .filter { it.isNotBlank() }
            when {
                segments.size == 1 -> segments[0]
                segments.size >= 2 && segments[0].equals("raw", ignoreCase = true) -> segments[1]
                else -> throw PastebinException.InvalidPasteKey()
            }
        } else {
            trimmed.removePrefix("pastebin.com/").removePrefix("raw/").trim('/')
        }

        if (!PASTE_KEY_REGEX.matches(candidate)) {
            throw PastebinException.InvalidPasteKey()
        }
        return candidate
    }

    suspend fun createPaste(
        title: String,
        content: String,
        format: String,
        privacy: PastePrivacy,
        expiration: PasteExpiration
    ): Result<PasteEntity> = withContext(Dispatchers.IO) {
        try {
            val devKey = requireApiKey()
            val prefs = sessionPreferences.preferencesFlow.first()
            val userKey = prefs.apiUserKey

            if (privacy == PastePrivacy.PRIVATE && userKey.isNullOrBlank()) {
                return@withContext Result.failure(
                    PastebinException.ApiError("Private pastes require signing in to your Pastebin account.")
                )
            }

            val cleanTitle = title.trim().ifEmpty { "Untitled Paste" }
            val response = apiService.createPaste(
                apiDevKey = devKey,
                pasteCode = content,
                pasteName = cleanTitle,
                pasteFormat = format,
                pastePrivate = privacy.apiValue,
                pasteExpireDate = expiration.apiValue,
                apiUserKey = userKey
            )

            val body = response.body()?.string()?.trim()
                ?: response.errorBody()?.string()?.trim().orEmpty()

            if (!response.isSuccessful || body.startsWith("Bad API request", ignoreCase = true)) {
                return@withContext Result.failure(
                    PastebinException.ApiError(body.ifEmpty { "Pastebin returned HTTP ${response.code()}" })
                )
            }

            if (!body.startsWith("http", ignoreCase = true)) {
                return@withContext Result.failure(PastebinException.ApiError(body))
            }

            val key = extractPasteKey(body)
            val nowSec = System.currentTimeMillis() / 1000L
            val entity = PasteEntity(
                pasteKey = key,
                title = cleanTitle,
                content = content,
                formatShort = format,
                formatLong = PasteFormats.displayNameFor(format),
                privacy = privacy.intValue,
                expireLabel = expiration.label,
                pasteUrl = body,
                hits = 0,
                sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
                createdAtSeconds = nowSec,
                expireAtSeconds = 0L,
                isOwnedByUser = !userKey.isNullOrBlank(),
                isFavorite = false,
                lastAccessedAtMillis = System.currentTimeMillis()
            )
            pasteDao.upsertPaste(entity)
            sessionPreferences.updateEditorDefaults(format, expiration.apiValue, privacy.intValue)
            Result.success(entity)
        } catch (e: PastebinException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(PastebinException.NetworkError("Network unavailable: ${e.localizedMessage ?: "check connection"}"))
        } catch (e: Exception) {
            Result.failure(PastebinException.ApiError(e.localizedMessage ?: "Failed to publish paste"))
        }
    }

    suspend fun fetchRawPaste(keyOrUrl: String, forceRefresh: Boolean = false): Result<PasteEntity> =
        withContext(Dispatchers.IO) {
            try {
                val pasteKey = extractPasteKey(keyOrUrl)
                val existing = pasteDao.getPasteByKey(pasteKey)
                if (!forceRefresh && existing != null && existing.content.isNotEmpty()) {
                    pasteDao.updatePasteContent(
                        pasteKey = pasteKey,
                        content = existing.content,
                        sizeBytes = existing.sizeBytes,
                        accessedAt = System.currentTimeMillis()
                    )
                    return@withContext Result.success(existing)
                }

                val prefs = sessionPreferences.preferencesFlow.first()
                val userKey = prefs.apiUserKey
                val devKey = BuildConfig.PASTEBIN_API_KEY
                val hasDevKey = devKey.isNotBlank() && devKey != "YOUR_PASTEBIN_API_KEY"

                var rawText: String? = null
                if (!userKey.isNullOrBlank() && hasDevKey) {
                    val privResp = apiService.getPrivateOrOwnedRawPaste(
                        apiDevKey = devKey,
                        apiUserKey = userKey,
                        pasteKey = pasteKey
                    )
                    val privBody = privResp.body()?.string()
                    if (privResp.isSuccessful && privBody != null &&
                        !privBody.startsWith("Bad API request", ignoreCase = true)
                    ) {
                        rawText = privBody
                    }
                }

                if (rawText == null) {
                    val pubResp = apiService.getPublicRawPaste(pasteKey)
                    if (!pubResp.isSuccessful) {
                        val errMsg = when (pubResp.code()) {
                            404 -> "Paste '$pasteKey' was not found or has expired."
                            403 -> "Paste '$pasteKey' is private. Sign in as its owner to view it."
                            else -> "Could not load paste (HTTP ${pubResp.code()})."
                        }
                        return@withContext Result.failure(PastebinException.ApiError(errMsg))
                    }
                    val pubBody = pubResp.body()?.string()
                    if (pubBody == null || pubBody.startsWith("Error, this is a private paste", ignoreCase = true)) {
                        return@withContext Result.failure(
                            PastebinException.ApiError("This paste is private. Sign in as the owner to view it.")
                        )
                    }
                    rawText = pubBody
                }

                val nowMillis = System.currentTimeMillis()
                val sizeBytes = rawText.toByteArray(Charsets.UTF_8).size.toLong()
                val updated = if (existing != null) {
                    existing.copy(
                        content = rawText,
                        sizeBytes = sizeBytes,
                        lastAccessedAtMillis = nowMillis
                    )
                } else {
                    PasteEntity(
                        pasteKey = pasteKey,
                        title = "Paste $pasteKey",
                        content = rawText,
                        formatShort = "text",
                        formatLong = "Plain Text",
                        privacy = 0,
                        expireLabel = "Unknown",
                        pasteUrl = "https://pastebin.com/$pasteKey",
                        hits = 0,
                        sizeBytes = sizeBytes,
                        createdAtSeconds = nowMillis / 1000L,
                        expireAtSeconds = 0L,
                        isOwnedByUser = false,
                        isFavorite = false,
                        lastAccessedAtMillis = nowMillis
                    )
                }
                pasteDao.upsertPaste(updated)
                Result.success(updated)
            } catch (e: PastebinException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(PastebinException.NetworkError("Network unavailable: ${e.localizedMessage ?: "check connection"}"))
            } catch (e: Exception) {
                Result.failure(PastebinException.ApiError(e.localizedMessage ?: "Failed to fetch paste"))
            }
        }

    suspend fun login(username: String, password: String): Result<PastebinUserDetails?> =
        withContext(Dispatchers.IO) {
            try {
                val devKey = requireApiKey()
                val cleanUser = username.trim()
                if (cleanUser.isEmpty() || password.isEmpty()) {
                    return@withContext Result.failure(
                        PastebinException.ApiError("Enter both username and password.")
                    )
                }

                val loginResp = apiService.login(devKey, cleanUser, password)
                val userKeyBody = loginResp.body()?.string()?.trim()
                    ?: loginResp.errorBody()?.string()?.trim().orEmpty()

                if (!loginResp.isSuccessful || userKeyBody.startsWith("Bad API request", ignoreCase = true) || userKeyBody.isEmpty()) {
                    return@withContext Result.failure(
                        PastebinException.ApiError(userKeyBody.ifEmpty { "Login failed (HTTP ${loginResp.code()})" })
                    )
                }

                var details: PastebinUserDetails? = null
                try {
                    val detailsResp = apiService.getUserDetails(devKey, userKeyBody)
                    val detailsXml = detailsResp.body()?.string().orEmpty()
                    if (detailsResp.isSuccessful && !detailsXml.startsWith("Bad API request", ignoreCase = true)) {
                        details = PastebinXmlParser.parseUserDetails(detailsXml)
                    }
                } catch (_: Exception) {
                    // User details are optional enrichment; session key is already valid.
                }

                sessionPreferences.saveSession(
                    apiUserKey = userKeyBody,
                    username = details?.username ?: cleanUser,
                    accountType = details?.accountType ?: "Standard"
                )
                syncUserPastesInternal(devKey, userKeyBody)
                Result.success(details)
            } catch (e: PastebinException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(PastebinException.NetworkError("Network unavailable: ${e.localizedMessage ?: "check connection"}"))
            } catch (e: Exception) {
                Result.failure(PastebinException.ApiError(e.localizedMessage ?: "Login failed"))
            }
        }

    suspend fun syncUserPastes(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val devKey = requireApiKey()
            val userKey = sessionPreferences.preferencesFlow.first().apiUserKey
                ?: return@withContext Result.failure(PastebinException.AuthenticationRequired())
            val count = syncUserPastesInternal(devKey, userKey)
            Result.success(count)
        } catch (e: PastebinException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(PastebinException.NetworkError("Network unavailable: ${e.localizedMessage ?: "check connection"}"))
        } catch (e: Exception) {
            Result.failure(PastebinException.ApiError(e.localizedMessage ?: "Sync failed"))
        }
    }

    private suspend fun syncUserPastesInternal(devKey: String, userKey: String): Int {
        val resp = apiService.listUserPastes(devKey, userKey)
        val xmlBody = resp.body()?.string()?.trim()
            ?: resp.errorBody()?.string()?.trim().orEmpty()

        if (!resp.isSuccessful || xmlBody.startsWith("Bad API request", ignoreCase = true)) {
            throw PastebinException.ApiError(xmlBody.ifEmpty { "Failed to list pastes (HTTP ${resp.code()})" })
        }

        val remotePastes = PastebinXmlParser.parsePasteList(xmlBody)
        val entities = remotePastes.map { remote ->
            val existing = pasteDao.getPasteByKey(remote.pasteKey)
            PasteEntity(
                pasteKey = remote.pasteKey,
                title = remote.title,
                content = existing?.content.orEmpty(),
                formatShort = remote.formatShort,
                formatLong = remote.formatLong,
                privacy = remote.privacy,
                expireLabel = if (remote.expireSeconds == 0L) "Never" else "Scheduled",
                pasteUrl = remote.url,
                hits = remote.hits,
                sizeBytes = remote.sizeBytes,
                createdAtSeconds = remote.dateSeconds,
                expireAtSeconds = remote.expireSeconds,
                isOwnedByUser = true,
                isFavorite = existing?.isFavorite ?: false,
                lastAccessedAtMillis = existing?.lastAccessedAtMillis ?: (remote.dateSeconds * 1000L)
            )
        }
        if (entities.isNotEmpty()) {
            pasteDao.upsertPastes(entities)
        }
        return entities.size
    }

    suspend fun deletePaste(pasteKey: String, deleteFromCloud: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                if (deleteFromCloud) {
                    val devKey = requireApiKey()
                    val userKey = sessionPreferences.preferencesFlow.first().apiUserKey
                        ?: return@withContext Result.failure(PastebinException.AuthenticationRequired())
                    val resp = apiService.deleteUserPaste(devKey, userKey, pasteKey)
                    val body = resp.body()?.string()?.trim()
                        ?: resp.errorBody()?.string()?.trim().orEmpty()
                    if (!resp.isSuccessful || body.startsWith("Bad API request", ignoreCase = true)) {
                        return@withContext Result.failure(
                            PastebinException.ApiError(body.ifEmpty { "Delete failed (HTTP ${resp.code()})" })
                        )
                    }
                }
                pasteDao.deleteByKey(pasteKey)
                Result.success(Unit)
            } catch (e: PastebinException) {
                Result.failure(e)
            } catch (e: IOException) {
                Result.failure(PastebinException.NetworkError("Network unavailable: ${e.localizedMessage ?: "check connection"}"))
            } catch (e: Exception) {
                Result.failure(PastebinException.ApiError(e.localizedMessage ?: "Failed to delete paste"))
            }
        }

    suspend fun toggleFavorite(pasteKey: String, isFavorite: Boolean) {
        withContext(Dispatchers.IO) {
            pasteDao.setFavorite(pasteKey, isFavorite)
        }
    }

    suspend fun logout() {
        sessionPreferences.clearSession()
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        sessionPreferences.setThemeMode(mode)
    }

    companion object {
        private val PASTE_KEY_REGEX = Regex("^[A-Za-z0-9]{4,16}$")
    }
}
