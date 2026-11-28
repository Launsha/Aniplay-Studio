package com.example.data.remote

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom

sealed interface MalCallbackResult {
  data class Success(val code: String) : MalCallbackResult
  data object AccessDenied : MalCallbackResult
  data object StateMismatch : MalCallbackResult
  data class Error(val error: String, val description: String?) : MalCallbackResult
  data object Invalid : MalCallbackResult
}

object MalPkceHelper {
  const val REDIRECT_URI = "aniplay://mal-callback"
  private const val AUTHORIZE_BASE_URL = "https://myanimelist.net/v1/oauth2/authorize"
  private const val VERIFIER_CHARSET =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
  private const val STATE_CHARSET =
    "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"

  private val random = SecureRandom()

  fun generateCodeVerifier(length: Int = 64): String {
    val safeLength = length.coerceIn(43, 128)
    val sb = StringBuilder(safeLength)
    repeat(safeLength) {
      sb.append(VERIFIER_CHARSET[random.nextInt(VERIFIER_CHARSET.length)])
    }
    return sb.toString()
  }

  fun generateState(length: Int = 32): String {
    val safeLength = length.coerceIn(16, 64)
    val sb = StringBuilder(safeLength)
    repeat(safeLength) {
      sb.append(STATE_CHARSET[random.nextInt(STATE_CHARSET.length)])
    }
    return sb.toString()
  }

  fun buildAuthorizeUrl(
    clientId: String,
    codeVerifier: String,
    state: String,
    redirectUri: String = REDIRECT_URI
  ): String {
    val cleanClientId = clientId.trim()
    require(cleanClientId.isNotEmpty()) { "MAL Client ID must not be blank" }
    require(codeVerifier.length in 43..128) { "Invalid PKCE verifier length" }
    require(state.isNotBlank()) { "OAuth state must not be blank" }

    val params = listOf(
      "response_type" to "code",
      "client_id" to cleanClientId,
      "state" to state,
      "redirect_uri" to redirectUri,
      "code_challenge" to codeVerifier,
      "code_challenge_method" to "plain"
    )
    val query = params.joinToString("&") { (k, v) ->
      "${encode(k)}=${encode(v)}"
    }
    return "$AUTHORIZE_BASE_URL?$query"
  }

  fun parseCallback(uriString: String, expectedState: String?): MalCallbackResult {
    val uri = runCatching { URI(uriString) }.getOrNull() ?: return MalCallbackResult.Invalid
    if (!uri.scheme.equals("aniplay", ignoreCase = true) ||
      !uri.host.equals("mal-callback", ignoreCase = true)
    ) {
      return MalCallbackResult.Invalid
    }

    val params = parseQueryParams(uri.rawQuery.orEmpty())
    val error = params["error"]
    if (!error.isNullOrBlank()) {
      return if (error == "access_denied") {
        MalCallbackResult.AccessDenied
      } else {
        MalCallbackResult.Error(error, params["error_description"] ?: params["message"])
      }
    }

    val returnedState = params["state"]
    if (expectedState.isNullOrBlank() || returnedState.isNullOrBlank() ||
      !constantTimeEquals(expectedState, returnedState)
    ) {
      return MalCallbackResult.StateMismatch
    }

    val code = params["code"]
    if (code.isNullOrBlank()) {
      return MalCallbackResult.Invalid
    }

    return MalCallbackResult.Success(code)
  }

  private fun parseQueryParams(rawQuery: String): Map<String, String> {
    if (rawQuery.isBlank()) return emptyMap()
    val result = linkedMapOf<String, String>()
    for (pair in rawQuery.split("&")) {
      if (pair.isBlank()) continue
      val idx = pair.indexOf('=')
      val key = if (idx >= 0) decode(pair.substring(0, idx)) else decode(pair)
      val value = if (idx >= 0 && idx + 1 <= pair.length) decode(pair.substring(idx + 1)) else ""
      result[key] = value
    }
    return result
  }

  private fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diff = 0
    for (i in a.indices) {
      diff = diff or (a[i].code xor b[i].code)
    }
    return diff == 0
  }

  private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun decode(value: String): String = URLDecoder.decode(value, "UTF-8")
}
