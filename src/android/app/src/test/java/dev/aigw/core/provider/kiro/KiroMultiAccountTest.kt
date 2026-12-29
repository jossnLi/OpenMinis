package dev.aigw.core.provider.kiro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KiroMultiAccountTest {

    @Test
    fun `beginOAuthSession embeds actual dynamic port in portal url`() {
        val kiro = KiroProvider()
        val (sid, authUrl) = kiro.beginOAuthSession(
            port = 49153,
            kind = KiroProvider.LoginKind.PORTAL,
        )
        assertTrue(sid.isNotBlank())
        assertTrue(authUrl.startsWith("https://app.kiro.dev/signin?"))
        assertTrue(authUrl.contains("redirect_uri=http%3A%2F%2Flocalhost%3A49153"))
        assertTrue(authUrl.contains("redirect_from=KiroIDE"))
    }

    @Test
    fun `importAccounts imports multiple accounts and separates uid by loginProvider`() {
        val now = 1_735_400_000_000L
        val futureMs = now + 3_600_000L
        val multiJson = """
            {
              "accounts": [
                {
                  "accessToken": "acc-google-1",
                  "refreshToken": "ref-google-1",
                  "expiresAt": $futureMs,
                  "provider": "Google",
                  "email": "user@example.com",
                  "profileArn": "arn:aws:codewhisperer:us-east-1:638616132270:profile/AAAACCCCXXXX"
                },
                {
                  "accessToken": "acc-github-2",
                  "refreshToken": "ref-github-2",
                  "expiresAt": $futureMs,
                  "provider": "Github",
                  "email": "user@example.com",
                  "profileArn": "arn:aws:codewhisperer:us-east-1:638616132270:profile/AAAACCCCXXXX"
                },
                {
                  "clientId": "oidc-client-1",
                  "clientSecret": "oidc-secret-1"
                },
                {
                  "accessToken": "acc-idc-3",
                  "refreshToken": "ref-idc-3",
                  "expiresAt": $futureMs,
                  "authMethod": "IdC",
                  "provider": "BuilderId",
                  "email": "other@example.com"
                }
              ]
            }
        """.trimIndent()

        val accounts = KiroProvider(nowMillis = { now }).importAllCredentials(multiJson)
        assertEquals(3, accounts.size)
        assertEquals("user@example.com:google", accounts[0].uid)
        assertEquals("user@example.com (Google)", accounts[0].nickname)
        assertEquals("user@example.com:github", accounts[1].uid)
        assertEquals("user@example.com (GitHub)", accounts[1].nickname)
        assertEquals("other@example.com:builderid", accounts[2].uid)
        assertEquals("other@example.com (Builder ID)", accounts[2].nickname)

        val cred3 = KiroAuth.parseCredential(accounts[2])!!
        assertEquals("oidc-client-1", cred3.clientId)
        assertEquals("oidc-secret-1", cred3.clientSecret)
    }

    @Test
    fun `portal callback ignores mismatched state`() {
        val kiro = KiroProvider()
        val (sid, _) = kiro.beginOAuthSession(port = 4649, kind = KiroProvider.LoginKind.PORTAL)
        val step = kiro.handleOAuthCallback(sid, "http://127.0.0.1:4649/signin/callback?state=wrong-state&code=abc")
        assertEquals(KiroProvider.OAuthStep.Ignore, step)
        assertFalse(kiro.callbackPorts.size < 2)
        assertEquals(3128, kiro.callbackPorts.first())
    }
}
