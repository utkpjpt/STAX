package com.music.stax.data.sources.monochrome

import com.music.stax.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Native lossless session verifier using the exact same backend endpoints as Baobei:
 * - Challenge page: https://monochrome.st/challenge
 * - Session exchange: https://apiv2.monochrome.st/session
 */
object MonochromeSessionVerifier {
    const val SESSION_ENDPOINT = "https://apiv2.monochrome.st/session"
    const val CHALLENGE_URL = "https://monochrome.st/challenge"
    const val API_V2_DEFAULT_BASE = "https://apiv2.monochrome.st/default"
    const val API_V2_CATALOG_BASE = "https://apiv2.monochrome.st/catalog"
    const val API_V2_LISTEN_BASE = "https://apiv2.monochrome.st/listen"

    private const val USER_AGENT = "Stax/2.3 (Android)"

    data class SessionResult(
        val session: String,
        val expiresEpochSec: Long,
    )

    /** Exchanges a user-completed challenge token for a verified lossless session. */
    suspend fun exchangeToken(challengeToken: String): Result<SessionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = challengeToken.trim()
            require(trimmed.isNotEmpty()) { "Token cannot be empty" }
            val payload = JSONObject().put("token", trimmed).toString()
            val req = Request.Builder()
                .url(SESSION_ENDPOINT)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", USER_AGENT)
                .build()
            Http.client.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    error("Session check failed (HTTP ${resp.code})")
                }
                val json = JSONObject(raw)
                val session = json.optString("session", "").trim()
                val rawExpires = json.optLong("expires", 0L)
                val expiresSec = if (rawExpires > 10_000_000_000L) rawExpires / 1000L else rawExpires
                if (session.isEmpty()) error("Empty session returned from backend")
                SessionResult(session = session, expiresEpochSec = expiresSec)
            }
        }
    }

    fun isSessionValid(session: String, expiresEpochSec: Long): Boolean {
        if (session.isBlank()) return false
        if (expiresEpochSec <= 0L) return true
        val nowSec = System.currentTimeMillis() / 1000L
        return expiresEpochSec > nowSec + 60L
    }
}
