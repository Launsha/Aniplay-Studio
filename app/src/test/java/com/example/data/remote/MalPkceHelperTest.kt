package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MalPkceHelperTest {

  @Test
  fun generateCodeVerifier_respectsBoundsAndCharset() {
    val verifier = MalPkceHelper.generateCodeVerifier(64)
    assertEquals(64, verifier.length)
    assertTrue(verifier.all { it in "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~" })

    assertEquals(43, MalPkceHelper.generateCodeVerifier(10).length)
    assertEquals(128, MalPkceHelper.generateCodeVerifier(300).length)
  }

  @Test
  fun buildAuthorizeUrl_containsRequiredPkcePlainParameters() {
    val verifier = MalPkceHelper.generateCodeVerifier(50)
    val state = "stateToken1234567890"
    val url = MalPkceHelper.buildAuthorizeUrl(
      clientId = "abc123client",
      codeVerifier = verifier,
      state = state
    )
    assertTrue(url.startsWith("https://myanimelist.net/v1/oauth2/authorize?"))
    assertTrue(url.contains("response_type=code"))
    assertTrue(url.contains("client_id=abc123client"))
    assertTrue(url.contains("state=$state"))
    assertTrue(url.contains("redirect_uri=aniplay%3A%2F%2Fmal-callback"))
    assertTrue(url.contains("code_challenge_method=plain"))
  }

  @Test
  fun parseCallback_validatesStateAndExtractsCode() {
    val result = MalPkceHelper.parseCallback(
      uriString = "aniplay://mal-callback?code=auth_code_99&state=expected_state_1",
      expectedState = "expected_state_1"
    )
    assertEquals(MalCallbackResult.Success("auth_code_99"), result)
  }

  @Test
  fun parseCallback_detectsStateMismatchAccessDeniedAndInvalidScheme() {
    assertEquals(
      MalCallbackResult.StateMismatch,
      MalPkceHelper.parseCallback(
        uriString = "aniplay://mal-callback?code=abc&state=wrong",
        expectedState = "expected"
      )
    )
    assertEquals(
      MalCallbackResult.AccessDenied,
      MalPkceHelper.parseCallback(
        uriString = "aniplay://mal-callback?error=access_denied&state=expected",
        expectedState = "expected"
      )
    )
    assertEquals(
      MalCallbackResult.Invalid,
      MalPkceHelper.parseCallback(
        uriString = "https://example.com/callback?code=abc&state=expected",
        expectedState = "expected"
      )
    )
  }
}
