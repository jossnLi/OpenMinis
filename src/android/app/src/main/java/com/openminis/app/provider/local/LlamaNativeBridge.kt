package com.openminis.app.provider.local

import androidx.annotation.Keep

/**
 * JNI bridge for on-device GGUF inference powered by llama.cpp.
 * Safe in JVM unit-test environments: missing native libraries degrade gracefully.
 */
@Keep
object LlamaNativeBridge {

    @Keep
    fun interface TokenCallback {
        @Keep
        fun onTokenBytes(bytes: ByteArray)
    }

    @Keep
    private class Utf8TokenCallback(
        private val onToken: (String) -> Unit,
    ) : TokenCallback {
        @Keep
        override fun onTokenBytes(bytes: ByteArray) {
            if (bytes.isNotEmpty()) {
                onToken(String(bytes, Charsets.UTF_8))
            }
        }
    }

    private val libraryLoaded: Boolean by lazy {
        runCatching {
            System.loadLibrary("minis_llama")
            true
        }.getOrDefault(false)
    }

    val isAvailable: Boolean
        get() = libraryLoaded && runCatching { nativeIsSupported() }.getOrDefault(false)

    fun loadModel(
        modelPath: String,
        nCtx: Int = 4096,
        nThreads: Int = 4,
        nGpuLayers: Int = 0,
        embeddingsOnly: Boolean = false,
    ): Long {
        if (!isAvailable) return 0L
        return nativeLoadModel(modelPath, nCtx, nThreads, nGpuLayers, embeddingsOnly)
    }

    fun unloadModel(handle: Long) {
        if (handle == 0L || !libraryLoaded) return
        runCatching { nativeUnloadModel(handle) }
    }

    fun abort(handle: Long) {
        if (handle == 0L || !libraryLoaded) return
        runCatching { nativeAbort(handle) }
    }

    fun getEmbeddingDim(handle: Long): Int {
        if (handle == 0L || !libraryLoaded) return 0
        return runCatching { nativeGetEmbeddingDim(handle) }.getOrDefault(0)
    }

    fun formatChat(
        handle: Long,
        roles: Array<String>,
        contents: Array<String>,
        addAssistantPrompt: Boolean = true,
    ): String {
        if (handle == 0L || !libraryLoaded) return ""
        return nativeFormatChat(handle, roles, contents, addAssistantPrompt)
    }

    fun generateStream(
        handle: Long,
        prompt: String,
        maxTokens: Int = 1024,
        temperature: Float = 0.7f,
        topP: Float = 0.9f,
        repeatPenalty: Float = 1.1f,
        stopWords: Array<String> = emptyArray(),
        onToken: (String) -> Unit,
    ): Int {
        if (handle == 0L || !libraryLoaded) return -1
        return nativeGenerateStream(
            handle = handle,
            prompt = prompt,
            maxTokens = maxTokens,
            temperature = temperature,
            topP = topP,
            repeatPenalty = repeatPenalty,
            stopWords = stopWords,
            callback = Utf8TokenCallback(onToken),
        )
    }

    fun embedText(handle: Long, text: String): FloatArray? {
        if (handle == 0L || !libraryLoaded || text.isBlank()) return null
        return runCatching { nativeEmbed(handle, text) }.getOrNull()
    }

    private external fun nativeIsSupported(): Boolean
    private external fun nativeLoadModel(
        path: String,
        nCtx: Int,
        nThreads: Int,
        nGpuLayers: Int,
        embeddingsOnly: Boolean,
    ): Long

    private external fun nativeUnloadModel(handle: Long)
    private external fun nativeAbort(handle: Long)
    private external fun nativeGetEmbeddingDim(handle: Long): Int
    private external fun nativeFormatChat(
        handle: Long,
        roles: Array<String>,
        contents: Array<String>,
        addAssistant: Boolean,
    ): String

    private external fun nativeGenerateStream(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        repeatPenalty: Float,
        stopWords: Array<String>,
        callback: TokenCallback,
    ): Int

    private external fun nativeEmbed(handle: Long, text: String): FloatArray?
}
