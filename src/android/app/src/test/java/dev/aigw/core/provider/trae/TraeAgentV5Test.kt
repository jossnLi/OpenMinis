package dev.aigw.core.provider.trae

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class TraeAgentV5Test {

    private fun testAccount(): TraeAccount = TraeAccount(
        uid = "123456",
        accessToken = "jwt-token-abc",
        refreshToken = "refresh-token-xyz",
        expiresAt = 1_900_000_000L,
        nickname = "tester",
        enterpriseId = "",
        machineId = "a".repeat(64),
        deviceId = "123456789012345",
        domain = "cn",
    )

    @Test
    fun `seal encrypts with BASE_KEY XOR salt and AAD`() {
        val plain = """{"hello":"trae-v5"}"""
        val sealed = TraeAgentV5.seal(plain, nowSeconds = 1_735_400_000L)
        assertEquals("1735400000", sealed.atSeconds)
        assertEquals(16, sealed.pinHex.length)

        val baseKey = byteArrayOf(
            0x61, 0x95.toByte(), 0xf2.toByte(), 0x4c, 0xa4.toByte(), 0xd4.toByte(), 0x30, 0xf8.toByte(),
            0xa4.toByte(), 0x83.toByte(), 0x3d, 0xe7.toByte(), 0xdb.toByte(), 0x8d.toByte(), 0xac.toByte(), 0x37,
            0xd1.toByte(), 0x48, 0xa0.toByte(), 0x84.toByte(), 0xe7.toByte(), 0x46, 0x4a, 0x35,
            0x1f, 0xfa.toByte(), 0x68, 0x58, 0x5c, 0x16, 0xb9.toByte(), 0x55,
        )
        val salt = sealed.pinHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        for (i in 0 until 8) baseKey[i] = (baseKey[i].toInt() xor salt[i].toInt()).toByte()

        val raw = Base64.getDecoder().decode(sealed.bodyBase64)
        val nonce = raw.copyOfRange(0, 12)
        val ct = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(baseKey, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(sealed.atSeconds.toByteArray(StandardCharsets.US_ASCII))
        val decrypted = String(cipher.doFinal(ct), StandardCharsets.UTF_8)
        assertEquals(plain, decrypted)
    }

    @Test
    fun `buildRequest targets api5-normal billingHost and normalizes model aliases and tools`() {
        val openAiBody = """
            {
              "model": "trae-cn/Doubao_1_6__dev",
              "reasoning_effort": "max",
              "messages": [{"role": "user", "content": "hi"}],
              "tools": [
                {
                  "type": "function",
                  "function": {
                    "name": "read_file",
                    "description": "Read a file",
                    "parameters": {"type": "object", "properties": {"path": {"type": "string"}}}
                  }
                }
              ]
            }
        """.trimIndent()

        val prepared = TraeAgentV5.buildRequest(
            openAiBody = openAiBody,
            account = testAccount(),
            region = TraeRegion.CN,
            functionName = "solo_agent",
        )
        assertNotNull(prepared)
        prepared!!
        assertEquals("https://api5-normal.mchost.guru/api/agent/v5/generate", prepared.url)
        assertEquals("Doubao-Seed-Code", prepared.modelConfig)

        val agent = prepared.plainObj.getAsJsonObject("run_context").getAsJsonObject("agent")
        assertEquals("Doubao-Seed-Code", agent.get("model_name").asString)
        assertEquals("solo_agent", agent.get("function").asString)
        assertEquals(
            "extra_high",
            prepared.plainObj.getAsJsonObject("options").get("reasoning_effort_level").asString,
        )

        val cap = prepared.plainObj.getAsJsonObject("run_context").getAsJsonObject("capabilities")
        val avail = cap.getAsJsonArray("available_tool_list").map { it.asString }
        assertEquals(listOf("ToolSearch", "DeferExecuteTool"), avail)
    }

    @Test
    fun `mergeV5Args merges nested string chunks and sparse arrays`() {
        val merged = TraeAgentV5.mergeV5Args(
            listOf(
                """{"toolName":"run_cmd","params":{"commands":[{"cmd":"ech","cwd":"/t"}]}}""",
                """{"params":{"commands":[{"cmd":"echo ok","cwd":"mp"}]}}""",
            ),
        )
        assertEquals("run_cmd", merged.get("toolName").asString)
        val firstCmd = merged.getAsJsonObject("params").getAsJsonArray("commands")[0].asJsonObject
        assertEquals("echo ok", firstCmd.get("cmd").asString)
        assertEquals("/tmp", firstCmd.get("cwd").asString)
    }

    @Test
    fun `SessionReader handles completed without finish_reason and unwraps DeferExecuteTool`() {
        val openAiBody = """
            {
              "model": "DeepSeek-V4-Flash",
              "messages": [{"role": "user", "content": "check"}],
              "tools": [
                {
                  "type": "function",
                  "function": {
                    "name": "get_weather",
                    "description": "weather",
                    "parameters": {"type": "object", "properties": {"city": {"type": "string"}}}
                  }
                }
              ]
            }
        """.trimIndent()
        val prepared = TraeAgentV5.buildRequest(openAiBody, testAccount(), TraeRegion.CN, "solo_agent")!!
        val sse = buildString {
            append("event: context_config\n")
            append("""data: {"context_id":"ctx_1"}""" + "\n\n")
            append("event: reasoning_delta\n")
            append("""data: {"delta":"thinking..."}""" + "\n\n")
            append("event: output_text_delta\n")
            append("""data: {"delta":"Checking now. "}""" + "\n\n")
            append("event: tool_call_delta\n")
            append("""data: {"tool_call_id":"tc_1","tool_name":"DeferExecuteTool","arguments_delta":"{\"toolName\":\"get_weather\",\"params\":{\"city\":\"Beijing\"}}"}""" + "\n\n")
            append("event: token_usage\n")
            append("""data: {"prompt_tokens":10,"completion_tokens":20}""" + "\n\n")
            append("event: request_completion\n")
            append("""data: {"status":"completed"}""" + "\n\n")
        }

        val dummyConn = object : HttpURLConnection(URL("https://example.com")) {
            override fun disconnect() {}
            override fun usingProxy() = false
            override fun connect() {}
        }
        val session = TraeAgentV5.SessionReader(
            firstConn = dummyConn,
            firstStream = ByteArrayInputStream(sse.toByteArray(StandardCharsets.UTF_8)),
            account = testAccount(),
            region = TraeRegion.CN,
            version = TraeVersion(),
            prepared = prepared,
            idleTimeoutMs = 5000,
        )
        val agg = OpenAiAggregator("cmp-1", "DeepSeek-V4-Flash")
        while (true) {
            val ev = session.nextEvent() ?: break
            agg.accept(ev)
        }
        val result = agg.build()
        val choice = result.getAsJsonArray("choices")[0].asJsonObject
        assertEquals("tool_calls", choice.get("finish_reason").asString)
        val msg = choice.getAsJsonObject("message")
        assertEquals("Checking now. ", msg.get("content").asString)
        assertEquals("thinking...", msg.get("reasoning_content").asString)
        val tc = msg.getAsJsonArray("tool_calls")[0].asJsonObject
        assertEquals("get_weather", tc.getAsJsonObject("function").get("name").asString)
        val argsJson = JsonParser.parseString(tc.getAsJsonObject("function").get("arguments").asString).asJsonObject
        assertEquals("Beijing", argsJson.get("city").asString)
        assertNotNull(OpenAiSseTranslator("cmp-2", "DeepSeek-V4-Flash"))
    }

    @Test
    fun `4011 access_rejected classifies as SOFT_RATE even on HTTP 401 and batch catalog keeps function`() {
        val u002Body = """{"code":4011,"message":"access_rejected [U002]"}"""
        assertEquals(TraeErrorKind.SOFT_RATE, TraeErrors.fromStatus(401, u002Body))
        assertEquals(TraeErrorKind.SOFT_RATE, TraeErrors.fromStatus(403, u002Body))

        val batchRaw = """
            {
              "function_configs": [
                {
                  "function": "solo_agent",
                  "config_info_list": [
                    {"config_name": "DeepSeek-V4-Flash", "max_input_tokens": 128000, "display_config": {"display_name": "DeepSeek-V4-Flash"}}
                  ]
                }
              ]
            }
        """.trimIndent()
        val models = TraePayloadModels.parseBatch(batchRaw)
        assertEquals(1, models.size)
        assertEquals("DeepSeek-V4-Flash", models[0].id)
        assertEquals("solo_agent", models[0].function)
        assertEquals(128000L, models[0].contextWindow)
        assertTrue(models[0].name == "DeepSeek-V4-Flash")
    }
}
