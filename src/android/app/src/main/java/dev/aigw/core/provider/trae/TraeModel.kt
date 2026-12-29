package dev.aigw.core.provider.trae

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.aigw.core.util.long
import dev.aigw.core.util.objOrNull
import dev.aigw.core.util.str

/** 上游模型目录的一项。 */
data class TraeModel(
    val id: String,
    val name: String,
    /** 上游 `max_input_tokens`；上游未给时为 0（界面据此不展示上下文），不编造默认值。 */
    val contextWindow: Long = 0,
    /** 该模型归属的首选 function（例如 solo_agent / chat_v3 / solo_work_lite），用于 v5 路由。 */
    val function: String = "",
)

/**
 * `get_detail_param` / `batch_get_detail_param` 的请求体构造与响应解析。
 * 响应结构：`{"config_info_list":[{"config_name","max_input_tokens","display_config":{"display_name"}}]}`
 * 或 `{"function_configs":[{"function":"solo_agent","config_info_list":[...]}]}`
 */
internal object TraePayloadModels {

    fun requestBody(function: String = TraeConstants.FUNCTION): String = JsonObject().apply {
        addProperty("function", function)
        add("config_names", null)
        addProperty("need_prompt", false)
        add("current_config_info", null)
        addProperty("poly_prompt", true)
        add("mode_type", null)
        add("agent_type", null)
    }.toString()

    fun batchRequestBody(): String = JsonObject().apply {
        add("functions", JsonArray().apply {
            for (fn in TraeConstants.FUNCTIONS) add(fn)
        })
        addProperty("agent_type", "")
        add("current_config_info", JsonObject().apply {
            addProperty("config_name", "")
            addProperty("is_custom_model", false)
        })
        addProperty("mode_type", 0)
        addProperty("access_type", 0)
        addProperty("ab_force_vids", "")
        addProperty("ab_autotest_advanced_mode", 0)
        addProperty("show_custom_model", true)
    }.toString()

    fun parse(raw: String, fallbackFunction: String = ""): List<TraeModel> {
        val root = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull() ?: return emptyList()
        val list = (root.get("config_info_list") as? JsonArray)
            ?: (root.objOrNull("data")?.get("config_info_list") as? JsonArray)
            ?: return emptyList()
        return parseConfigList(list, fallbackFunction)
    }

    fun parseBatch(raw: String): List<TraeModel> {
        val root = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull() ?: return emptyList()
        val groups = (root.get("function_configs") as? JsonArray)
            ?: (root.objOrNull("data")?.get("function_configs") as? JsonArray)
            ?: return emptyList()
        val byId = LinkedHashMap<String, TraeModel>()
        for (gEl in groups) {
            val group = gEl as? JsonObject ?: continue
            val fn = group.str("function").trim()
            if (fn.isEmpty()) continue
            val list = group.get("config_info_list") as? JsonArray ?: continue
            for (m in parseConfigList(list, fn)) {
                if (!byId.containsKey(m.id)) {
                    byId[m.id] = m
                }
            }
        }
        return byId.values.toList()
    }

    private fun parseConfigList(list: JsonArray, function: String): List<TraeModel> {
        val out = ArrayList<TraeModel>(list.size())
        for (element in list) {
            val cfg = element as? JsonObject ?: continue
            val id = cfg.str("config_name").trim()
            if (id.isEmpty()) continue
            val displayCfg = cfg.objOrNull("display_config")
            val display = displayCfg?.str("display_name").orEmpty()
                .ifEmpty { cfg.str("display_name") }
                .ifEmpty { cfg.str("display_model_name") }
            val context = cfg.long("max_input_tokens").takeIf { it > 0 }
                ?: cfg.long("maxInputTokens").takeIf { it > 0 }
                ?: 0L
            out.add(
                TraeModel(
                    id = id,
                    name = display.ifEmpty { id },
                    contextWindow = context,
                    function = function,
                ),
            )
        }
        return out
    }
}
