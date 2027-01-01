package com.kvn92.arcds.viewmodel

import com.kvn92.arcds.data.model.RommAuthMode
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Pure-Kotlin validation and error classification for RomM and RetroAchievements logins.
 * Maps failures to plain-English guidance, highlighted field slots, and the slot to focus.
 */
object ServiceLoginErrorClassifier {

    data class RommLoginFailure(
        val message: String,
        val failedSlots: Set<RommLoginSlot>,
        val focusSlot: RommLoginSlot
    )

    data class RaLoginFailure(
        val message: String,
        val failedSlots: Set<ServiceLoginFocusSlot>,
        val focusSlot: ServiceLoginFocusSlot
    )

    fun validateRommInputs(
        baseUrl: String,
        username: String,
        password: String,
        apiToken: String,
        authMode: RommAuthMode
    ): RommLoginFailure? {
        if (baseUrl.trim().isEmpty()) {
            return RommLoginFailure(
                message = "Enter your RomM server URL or IP address.",
                failedSlots = setOf(RommLoginSlot.SERVER_URL),
                focusSlot = RommLoginSlot.SERVER_URL
            )
        }
        return when (authMode) {
            RommAuthMode.ACCOUNT -> {
                val missingUser = username.trim().isEmpty()
                val missingPass = password.isEmpty()
                when {
                    missingUser && missingPass -> RommLoginFailure(
                        message = "Enter your RomM username and password.",
                        failedSlots = setOf(RommLoginSlot.USERNAME, RommLoginSlot.SECRET_FIELD),
                        focusSlot = RommLoginSlot.USERNAME
                    )
                    missingUser -> RommLoginFailure(
                        message = "Enter your RomM username.",
                        failedSlots = setOf(RommLoginSlot.USERNAME),
                        focusSlot = RommLoginSlot.USERNAME
                    )
                    missingPass -> RommLoginFailure(
                        message = "Enter your RomM password.",
                        failedSlots = setOf(RommLoginSlot.SECRET_FIELD),
                        focusSlot = RommLoginSlot.SECRET_FIELD
                    )
                    else -> null
                }
            }
            RommAuthMode.API_TOKEN -> {
                if (apiToken.trim().isEmpty()) {
                    RommLoginFailure(
                        message = "Enter your RomM client API token.",
                        failedSlots = setOf(RommLoginSlot.SECRET_FIELD),
                        focusSlot = RommLoginSlot.SECRET_FIELD
                    )
                } else {
                    null
                }
            }
        }
    }

    fun classifyRommError(
        throwable: Throwable,
        authMode: RommAuthMode,
        baseUrl: String = ""
    ): RommLoginFailure {
        val raw = buildMessageChain(throwable)
        val lower = raw.lowercase()
        val hasHost = baseUrl.trim().isNotEmpty()
        val displayHost = if (hasHost) " (${baseUrl.trim()})" else ""

        val isAuthFailure = containsAny(
            lower,
            "401", "403", "unauthorized", "forbidden", "invalid credential",
            "invalid login", "invalid password", "invalid username", "invalid token",
            "bad credentials", "wrong password", "authentication failed",
            "incorrect username", "incorrect password", "expired token", "token rejected"
        )
        if (isAuthFailure) {
            return if (authMode == RommAuthMode.API_TOKEN) {
                RommLoginFailure(
                    message = "RomM rejected that API token. Check your read-only token in RomM → Settings → API Tokens and try again.",
                    failedSlots = setOf(RommLoginSlot.SECRET_FIELD),
                    focusSlot = RommLoginSlot.SECRET_FIELD
                )
            } else {
                RommLoginFailure(
                    message = "Invalid RomM username or password. Double-check your login details and try again.",
                    failedSlots = setOf(RommLoginSlot.USERNAME, RommLoginSlot.SECRET_FIELD),
                    focusSlot = RommLoginSlot.USERNAME
                )
            }
        }

        val isSslFailure = hasCause<SSLException>(throwable) || containsAny(
            lower,
            "ssl", "tls", "certificate", "trust anchor", "handshake"
        )
        if (isSslFailure) {
            return RommLoginFailure(
                message = "SSL/TLS certificate error for your RomM server$displayHost. Try http:// for a local server or check your HTTPS certificate.",
                failedSlots = setOf(RommLoginSlot.SERVER_URL),
                focusSlot = RommLoginSlot.SERVER_URL
            )
        }

        val isUrlOrHostFailure = hasCause<MalformedURLException>(throwable) ||
            hasCause<UnknownHostException>(throwable) ||
            containsAny(
                lower,
                "malformed", "invalid url", "unable to resolve host", "unknown host",
                "no address associated", "404", "not found", "unexpected url", "illegalargument"
            )
        if (isUrlOrHostFailure) {
            return RommLoginFailure(
                message = "Could not find a RomM server at that address$displayHost. Check the hostname, IP, port, and http/https prefix.",
                failedSlots = setOf(RommLoginSlot.SERVER_URL),
                focusSlot = RommLoginSlot.SERVER_URL
            )
        }

        val isConnectOrTimeout = hasCause<SocketTimeoutException>(throwable) ||
            hasCause<ConnectException>(throwable) ||
            containsAny(
                lower,
                "timeout", "timed out", "failed to connect", "connection refused",
                "econnrefused", "network is unreachable", "route to host", "502", "503", "504"
            )
        if (isConnectOrTimeout) {
            return RommLoginFailure(
                message = "Could not reach your RomM server$displayHost. Confirm the server is running, reachable on this network, and uses the right port.",
                failedSlots = setOf(RommLoginSlot.SERVER_URL),
                focusSlot = RommLoginSlot.SERVER_URL
            )
        }

        val cleaned = throwable.message?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Could not verify RomM login."
        return RommLoginFailure(
            message = "$cleaned Check your server address and credentials, then retry.",
            failedSlots = setOf(RommLoginSlot.SERVER_URL, RommLoginSlot.SECRET_FIELD),
            focusSlot = RommLoginSlot.SERVER_URL
        )
    }

    fun validateRaInputs(
        username: String,
        apiKey: String
    ): RaLoginFailure? {
        val missingUser = username.trim().isEmpty()
        val missingKey = apiKey.trim().isEmpty()
        return when {
            missingUser && missingKey -> RaLoginFailure(
                message = "Enter your RetroAchievements username and Web API key.",
                failedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD, ServiceLoginFocusSlot.SECRET_FIELD),
                focusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD
            )
            missingUser -> RaLoginFailure(
                message = "Enter your RetroAchievements username.",
                failedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD),
                focusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD
            )
            missingKey -> RaLoginFailure(
                message = "Enter your RetroAchievements Web API key.",
                failedSlots = setOf(ServiceLoginFocusSlot.SECRET_FIELD),
                focusSlot = ServiceLoginFocusSlot.SECRET_FIELD
            )
            else -> null
        }
    }

    fun classifyRaError(throwable: Throwable): RaLoginFailure {
        val lower = buildMessageChain(throwable).lowercase()

        if (containsAny(lower, "401", "403", "invalid api key", "unauthorized", "forbidden", "invalid key")) {
            return RaLoginFailure(
                message = "Invalid RetroAchievements Web API key. Check Settings → Keys on retroachievements.org.",
                failedSlots = setOf(ServiceLoginFocusSlot.SECRET_FIELD),
                focusSlot = ServiceLoginFocusSlot.SECRET_FIELD
            )
        }

        if (containsAny(lower, "404", "user not found", "unknown user", "empty user", "not found")) {
            return RaLoginFailure(
                message = "RetroAchievements username not found. Check spelling and try again.",
                failedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD),
                focusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD
            )
        }

        if (hasCause<UnknownHostException>(throwable) ||
            hasCause<ConnectException>(throwable) ||
            hasCause<SocketTimeoutException>(throwable) ||
            hasCause<SSLException>(throwable) ||
            containsAny(lower, "timeout", "timed out", "unable to resolve host", "failed to connect", "network", "502", "503", "504")
        ) {
            return RaLoginFailure(
                message = "Could not reach RetroAchievements.org. Check your internet connection and retry.",
                failedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD, ServiceLoginFocusSlot.SECRET_FIELD),
                focusSlot = ServiceLoginFocusSlot.PRIMARY_FIELD
            )
        }

        val cleaned = throwable.message?.trim()?.takeIf { it.isNotEmpty() }
            ?: "RetroAchievements login failed."
        return RaLoginFailure(
            message = "$cleaned Check your username and Web API key, then retry.",
            failedSlots = setOf(ServiceLoginFocusSlot.PRIMARY_FIELD, ServiceLoginFocusSlot.SECRET_FIELD),
            focusSlot = ServiceLoginFocusSlot.SECRET_FIELD
        )
    }

    private fun buildMessageChain(throwable: Throwable): String {
        val sb = StringBuilder()
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 6) {
            if (sb.isNotEmpty()) sb.append(" | ")
            sb.append(current.javaClass.simpleName)
            current.message?.let { msg ->
                if (msg.isNotBlank()) sb.append(": ").append(msg)
            }
            current = current.cause
            depth++
        }
        return sb.toString()
    }

    private inline fun <reified T : Throwable> hasCause(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 6) {
            if (current is T) return true
            current = current.cause
            depth++
        }
        return false
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean =
        needles.any { haystack.contains(it) }
}
