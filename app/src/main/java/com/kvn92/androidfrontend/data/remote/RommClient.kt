package com.kvn92.androidfrontend.data.remote

import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.GameItem
import com.kvn92.androidfrontend.data.model.RommAuthMode

/**
 * Pure Kotlin authentication helpers for RomM (zero Android imports for JVM tests).
 */
object RommAuthHelper {
    private const val BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun buildBasicAuthHeader(username: String, password: String): String {
        val raw = "$username:$password".toByteArray(Charsets.UTF_8)
        return "Basic ${encodeBase64(raw)}"
    }

    @Suppress("UNCHECKED_CAST")
    fun parseOAuthTokenResponse(jsonText: String): Pair<String, String?>? {
        val obj = runCatching { SimpleJson.parse(jsonText) as? Map<String, Any?> }.getOrNull()
            ?: return null
        val accessToken = obj.str("access_token")?.trim().takeUnless { it.isNullOrEmpty() }
            ?: return null
        val refreshToken = obj.str("refresh_token")?.trim()?.takeIf { it.isNotEmpty() }
        return accessToken to refreshToken
    }

    private fun encodeBase64(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val has1 = i + 1 < input.size
            val has2 = i + 2 < input.size
            val b1 = if (has1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (has2) input[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(BASE64_CHARS[(triple shr 18) and 0x3F])
            out.append(BASE64_CHARS[(triple shr 12) and 0x3F])
            out.append(if (has1) BASE64_CHARS[(triple shr 6) and 0x3F] else '=')
            out.append(if (has2) BASE64_CHARS[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}

/**
 * Contract for read-only RomM server integration (Username/Password Account login
 * with optional Client API Token auth).
 */
interface RommClient {
    suspend fun configure(baseUrl: String, readOnlyApiToken: String)
    suspend fun configure(
        baseUrl: String,
        username: String,
        password: String,
        readOnlyApiToken: String,
        authMode: RommAuthMode
    ) {
        configure(baseUrl, readOnlyApiToken)
    }
    suspend fun ping(): Result<Boolean>
    suspend fun fetchPlatforms(): Result<List<ConsoleInfo>>
    suspend fun fetchRomsForPlatform(platformId: String): Result<List<GameItem>>
    suspend fun downloadRom(romId: String, targetFolderUri: String): Result<String>
    suspend fun syncArtwork(romId: String): Result<Unit>
}
