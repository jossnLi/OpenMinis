package com.openminis.app.ui.theme

import android.content.Context
import com.openminis.app.ui.settings.getAppearancePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val KEY_TYPING_INDICATOR_STYLE = "appearance.typing_indicator_style"

enum class TypingIndicatorStyle(
    val code: Int,
    val labelZh: String,
    val shortLabelZh: String,
    val subtitleZh: String,
) {
    CHATGPT(
        code = 0,
        labelZh = "ChatGPT 呼吸光球",
        shortLabelZh = "呼吸光球",
        subtitleZh = "极简纯白微光球 · 点击展开摘要",
    ),
    CLAUDE(
        code = 1,
        labelZh = "Claude 放射星芒",
        shortLabelZh = "放射星芒",
        subtitleZh = "陶土橙星芒 · 无框细线思考流",
    ),
    GEMINI(
        code = 2,
        labelZh = "Gemini 星辉骨架",
        shortLabelZh = "星辉骨架",
        subtitleZh = "极光渐变四角星 · 流光骨架条",
    );

    companion object {
        fun fromCode(code: Int): TypingIndicatorStyle =
            entries.firstOrNull { it.code == code } ?: CHATGPT
    }
}

object TypingIndicatorStyleStore {
    private val _style = MutableStateFlow(TypingIndicatorStyle.CHATGPT)
    val style: StateFlow<TypingIndicatorStyle> = _style.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = getAppearancePrefs(context)
            _style.value = TypingIndicatorStyle.fromCode(
                prefs.getInt(KEY_TYPING_INDICATOR_STYLE, TypingIndicatorStyle.CHATGPT.code),
            )
            loaded = true
        }
    }

    fun setStyle(context: Context, style: TypingIndicatorStyle) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit().putInt(KEY_TYPING_INDICATOR_STYLE, style.code).apply()
        _style.value = style
    }
}
