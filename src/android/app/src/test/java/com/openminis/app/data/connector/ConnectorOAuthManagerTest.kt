package com.openminis.app.data.connector

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ConnectorOAuthManagerTest {

    @Test
    fun parsePublicDingTalkClientId_returnsTrimmedIdOnSuccess() {
        val json = JSONObject("""{"success":true,"result":" ding_cli_public_123 "}""")
        assertEquals("ding_cli_public_123", ConnectorOAuthManager.parsePublicDingTalkClientId(json))
    }

    @Test
    fun parsePublicDingTalkClientId_throwsWhenFailureOrBlank() {
        val errJson = JSONObject("""{"success":false,"errorCode":"INVALID","errorMsg":"bad request"}""")
        assertThrows(IllegalStateException::class.java) {
            ConnectorOAuthManager.parsePublicDingTalkClientId(errJson)
        }

        val blankJson = JSONObject("""{"success":true,"result":"   "}""")
        assertThrows(IllegalArgumentException::class.java) {
            ConnectorOAuthManager.parsePublicDingTalkClientId(blankJson)
        }
    }

    @Test
    fun parseDingTalkDevicePollStatus_mapsAllProtocolStates() {
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.Approved,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":true,"data":{"status":"APPROVED","authCode":"ac_1"}}"""),
            ),
        )
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.Pending,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":false,"result":{"status":"APPROVED"}}"""),
            ),
        )
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.Denied,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":true,"result":{"status":"REJECTED"}}"""),
            ),
        )
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.Expired,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":true,"data":{"status":"EXPIRED_TOKEN"}}"""),
            ),
        )
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.SlowDown,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":true,"data":{"status":"SLOW_DOWN"}}"""),
            ),
        )
        assertEquals(
            ConnectorOAuthManager.DingTalkPollState.Pending,
            ConnectorOAuthManager.parseDingTalkDevicePollStatus(
                JSONObject("""{"success":true,"data":{"status":"PENDING"}}"""),
            ),
        )
    }
}
