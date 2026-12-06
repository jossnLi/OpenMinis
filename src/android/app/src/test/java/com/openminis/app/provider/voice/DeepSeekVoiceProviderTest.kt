package com.openminis.app.provider.voice

import com.openminis.app.ProductionSources
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [T-deepseek-voice] DeepSeek's speech APIs are not the OpenAI audio surface:
 * TTS is `/v1/tools/tts` (JSON in, WAV out, two fixed voices, no model), ASR is
 * `/v1/tools/asr` (one `file` part, no model/language params). These tests pin
 * the wire shape this adapter builds, plus the routing and the template entry —
 * a missing template means the vendor never shows up under 语音对话提供商, and a
 * missing route means read-aloud falls through to the generic OpenAI provider
 * and 404s.
 */
class DeepSeekVoiceProviderTest {

    private fun bodyOf(req: okhttp3.Request): JSONObject {
        val buf = Buffer()
        req.body!!.writeTo(buf)
        return JSONObject(buf.readUtf8())
    }

    private fun provider(base: String = "https://api.deepseek.com") =
        DeepSeekVoiceProvider("ds", base, "sk-test")

    // ---- endpoints -----------------------------------------------------------

    @Test
    fun `chat base variants all resolve to the same speech endpoint`() {
        for (base in listOf(
            "https://api.deepseek.com",
            "https://api.deepseek.com/",
            "https://api.deepseek.com/v1",
            "https://api.deepseek.com/anthropic",
            "https://api.deepseek.com/beta/",
        )) {
            assertEquals(
                base,
                "https://api.deepseek.com/v1/tools/tts",
                provider(base).buildVoiceOutputRequest(VoiceOutputRequest(input = "你好")).url.toString(),
            )
            assertEquals(
                base,
                "https://api.deepseek.com/v1/tools/asr",
                provider(base).composedUrlString(provider(base).voiceInputEndpointPath()),
            )
        }
    }

    @Test
    fun `a relay path is kept, only the version suffix is trimmed`() {
        // The Anthropic shim a user configured for chat.
        assertEquals(
            "https://relay.example.com/deepseek/v1/tools/tts",
            provider("https://relay.example.com/deepseek/v1")
                .buildVoiceOutputRequest(VoiceOutputRequest(input = "x")).url.toString(),
        )
    }

    // ---- TTS body ------------------------------------------------------------

    @Test
    fun `stella is the default voice and the request asks for wav`() {
        val b = bodyOf(provider().buildVoiceOutputRequest(VoiceOutputRequest(input = "你好，世界")))
        assertEquals("你好，世界", b.getString("text"))
        assertEquals("stella", b.getString("voice_id"))
        assertEquals("wav", b.getString("format"))
        // Reads Markdown answers: the server must strip the syntax, not speak it.
        assertTrue(b.getBoolean("filter_markdown"))
        // There is no model parameter on this endpoint.
        assertFalse(b.has("model"))
        assertFalse(b.has("response_format"))
    }

    @Test
    fun `the seeded voice entry is used as the voice id`() {
        // Read-aloud sends the entry id as both model and voice.
        val tide = bodyOf(provider().buildVoiceOutputRequest(
            VoiceOutputRequest(input = "hi", model = "tide", voice = "tide"),
        ))
        assertEquals("tide", tide.getString("voice_id"))

        val fromModel = bodyOf(provider().buildVoiceOutputRequest(
            VoiceOutputRequest(input = "hi", model = "stella"),
        ))
        assertEquals("stella", fromModel.getString("voice_id"))
    }

    @Test
    fun `an unknown entry id falls back to the default voice`() {
        val b = bodyOf(provider().buildVoiceOutputRequest(
            VoiceOutputRequest(input = "hi", model = "deepseek-tts", voice = "deepseek-tts"),
        ))
        assertEquals("stella", b.getString("voice_id"))
    }

    @Test
    fun `bearer auth on both directions`() {
        val p = provider()
        assertEquals("Bearer sk-test", p.buildVoiceOutputRequest(VoiceOutputRequest(input = "x")).header("Authorization"))
        assertEquals(
            "Bearer sk-test",
            p.buildVoiceInputRequest(VoiceInputRequest(audioData = ByteArray(8))).header("Authorization"),
        )
    }

    // ---- ASR wire ------------------------------------------------------------

    @Test
    fun `asr sends exactly one file part`() {
        val req = provider().buildVoiceInputRequest(
            VoiceInputRequest(audioData = byteArrayOf(1, 2, 3, 4), model = "deepseek-asr", language = "zh-CN"),
        )
        val buf = Buffer()
        req.body!!.writeTo(buf)
        val text = buf.readUtf8()
        assertTrue(req.body!!.contentType().toString(), req.body!!.contentType().toString().startsWith("multipart/form-data"))
        assertTrue(text.contains("name=\"file\""))
        assertTrue(text.contains("filename=\"voice.wav\""))
        // No invented parameters: the endpoint takes a file and auto-detects.
        assertFalse(text.contains("name=\"model\""))
        assertFalse(text.contains("name=\"language\""))
        assertFalse(text.contains("name=\"response_format\""))
    }

    @Test
    fun `asr parses text and duration, and refuses a body without text`() {
        val ok = provider().parseVoiceInputResponse(
            """{"request_id":"r","text":"今天天气不错","duration_ms":3200}""".toByteArray(),
            VoiceInputRequest(audioData = ByteArray(0)),
        )
        assertEquals("今天天气不错", ok.text)
        assertEquals(3.2, ok.durationSeconds!!, 0.0001)

        val failure = runCatching {
            provider().parseVoiceInputResponse("""{"error":"nope"}""".toByteArray(), VoiceInputRequest(audioData = ByteArray(0)))
        }
        assertTrue(failure.exceptionOrNull() is VoiceProviderException.Parse)
    }

    // ---- routing / template --------------------------------------------------

    @Test
    fun `routing matches DeepSeek and not the neighbours`() {
        for (b in listOf(
            "https://api.deepseek.com",
            "https://api.deepseek.com/anthropic",
            "https://api.deepseek.com/v1",
        )) {
            assertTrue(b, DeepSeekVoiceProvider.matches(b))
        }
        for (b in listOf(
            "https://api.openai.com",
            "https://dashscope.aliyuncs.com/compatible-mode",
            "https://api.deepgram.com",
        )) {
            assertFalse(b, DeepSeekVoiceProvider.matches(b))
        }
    }

    @Test
    fun `the factory routes DeepSeek on both the OpenAI and the Anthropic branch`() {
        val factory = ProductionSources.read("provider/voice/VoiceProviderFactory.kt")
        // One route inside the OpenAI-compatible `when`, one in the Anthropic
        // branch — DeepSeek's chat shim lives under …/anthropic, which used to
        // return null for every vendor except MiniMax.
        assertEquals(2, Regex("""DeepSeekVoiceProvider\.matches\(normalizedBase\) ->""").findAll(factory).count())
    }
}
