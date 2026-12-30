package com.openminis.app.provider.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface LocalRuntimeState {
    data object Idle : LocalRuntimeState
    data class Loading(val modelName: String) : LocalRuntimeState
    data class Ready(val model: LocalModelInfo, val embeddingDim: Int) : LocalRuntimeState
    data class Error(val message: String) : LocalRuntimeState
}

/**
 * Thread-safe singleton managing active native llama.cpp model handles.
 * Keeps at most one chat model and one optional embedding model resident in RAM.
 */
object LocalLlamaRuntime {
    private val chatMutex = Mutex()
    private val embMutex = Mutex()

    @Volatile
    private var chatHandle: Long = 0L
    @Volatile
    private var chatModelInfo: LocalModelInfo? = null

    @Volatile
    private var embHandle: Long = 0L
    @Volatile
    private var embModelPath: String? = null

    private val _state = MutableStateFlow<LocalRuntimeState>(LocalRuntimeState.Idle)
    val state: StateFlow<LocalRuntimeState> = _state.asStateFlow()

    val loadedChatModelId: String?
        get() = if (chatHandle != 0L) chatModelInfo?.id else null

    suspend fun ensureChatLoaded(info: LocalModelInfo): Long = withContext(Dispatchers.IO) {
        if (!LlamaNativeBridge.isAvailable) {
            val msg = "原生 llama.cpp 推理引擎仅支持 Android arm64 真机环境"
            _state.value = LocalRuntimeState.Error(msg)
            throw IllegalStateException(msg)
        }
        if (!info.fileExists()) {
            val msg = "本地模型文件不存在或已移动: ${info.filePath}"
            _state.value = LocalRuntimeState.Error(msg)
            throw IllegalStateException(msg)
        }

        chatMutex.withLock {
            if (chatHandle != 0L && chatModelInfo?.filePath == info.filePath &&
                chatModelInfo?.contextWindow == info.contextWindow &&
                chatModelInfo?.threads == info.threads
            ) {
                return@withLock chatHandle
            }

            if (chatHandle != 0L) {
                LlamaNativeBridge.unloadModel(chatHandle)
                chatHandle = 0L
                chatModelInfo = null
            }

            _state.value = LocalRuntimeState.Loading(info.name)
            val ptr = LlamaNativeBridge.loadModel(
                modelPath = info.filePath,
                nCtx = info.contextWindow,
                nThreads = info.threads,
                nGpuLayers = 0,
                embeddingsOnly = false,
            )
            if (ptr == 0L) {
                val msg = "加载 GGUF 模型失败（内存不足或模型文件损坏）: ${info.name}"
                _state.value = LocalRuntimeState.Error(msg)
                throw IllegalStateException(msg)
            }
            chatHandle = ptr
            chatModelInfo = info
            _state.value = LocalRuntimeState.Ready(info, LlamaNativeBridge.getEmbeddingDim(ptr))
            ptr
        }
    }

    suspend fun formatAndGenerate(
        info: LocalModelInfo,
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        temperature: Float,
        onToken: (String) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        val ptr = ensureChatLoaded(info)
        chatMutex.withLock {
            val prompt = LlamaNativeBridge.formatChat(
                handle = ptr,
                roles = roles,
                contents = contents,
                addAssistantPrompt = true,
            )
            if (prompt.isEmpty()) {
                throw IllegalStateException("本地对话模板构建失败")
            }
            val code = LlamaNativeBridge.generateStream(
                handle = ptr,
                prompt = prompt,
                maxTokens = maxTokens,
                temperature = temperature,
                topP = 0.9f,
                repeatPenalty = 1.1f,
                onToken = onToken,
            )
            if (code < 0) {
                throw IllegalStateException("本地模型推理执行失败 (code=$code)")
            }
            code
        }
    }

    fun abortCurrent() {
        val ptr = chatHandle
        if (ptr != 0L) {
            LlamaNativeBridge.abort(ptr)
        }
    }

    suspend fun unloadChatModel() = withContext(Dispatchers.IO) {
        chatMutex.withLock {
            if (chatHandle != 0L) {
                LlamaNativeBridge.unloadModel(chatHandle)
                chatHandle = 0L
                chatModelInfo = null
            }
            _state.value = LocalRuntimeState.Idle
        }
    }

    /**
     * Generates a normalized vector using a dedicated local GGUF embedding model
     * if available on device (no network required).
     */
    suspend fun embedText(context: Context, text: String): FloatArray? = withContext(Dispatchers.IO) {
        if (!LlamaNativeBridge.isAvailable || text.isBlank()) return@withContext null
        val embModel = LocalModelRegistry.listModels(context).firstOrNull { it.isEmbeddingModel }
            ?: return@withContext null

        embMutex.withLock {
            if (embHandle == 0L || embModelPath != embModel.filePath) {
                if (embHandle != 0L) {
                    LlamaNativeBridge.unloadModel(embHandle)
                    embHandle = 0L
                }
                val ptr = LlamaNativeBridge.loadModel(
                    modelPath = embModel.filePath,
                    nCtx = embModel.contextWindow.coerceIn(512, 2048),
                    nThreads = embModel.threads,
                    nGpuLayers = 0,
                    embeddingsOnly = true,
                )
                if (ptr == 0L) return@withLock null
                embHandle = ptr
                embModelPath = embModel.filePath
            }
            LlamaNativeBridge.embedText(embHandle, text)
        }
    }
}
