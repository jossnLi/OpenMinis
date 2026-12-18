package com.openminis.app.config.collections

import android.content.Context
import com.openminis.app.config.ConfigCollection
import com.openminis.app.config.ConfigError
import com.openminis.app.config.ConfigField
import com.openminis.app.config.ConfigRisk
import com.openminis.app.config.ConfigSchema
import com.openminis.app.config.ConfigValue
import com.openminis.app.config.fields.ClosureField
import com.openminis.app.config.fields.ReadOnlyField
import com.openminis.app.data.repository.MCPRepository

/**
 * Exposes configured MCP servers under the `mcp` config topic (`mcp.<id>.<field>`).
 * Uses `MCPRepository` directly so agent config operations stay aligned with UI state.
 */
class McpCollection(
    context: Context,
) : ConfigCollection {
    private val repo = MCPRepository(context.applicationContext)

    override val basePath: String get() = "mcp"
    override val displayName: String get() = "MCP Servers"
    override val description: String get() =
        "Configured Model Context Protocol servers (HTTP/SSE or STDIO transport)."
    override val addable: Boolean get() = true
    override val removable: Boolean get() = true
    override val risk: ConfigRisk get() = ConfigRisk.SENSITIVE
    override val addPayloadSchema: ConfigSchema get() = ConfigSchema.Json

    override fun childIds(): List<String> {
        repo.reloadFromDisk()
        return repo.servers.value.map { it.id }
    }

    override fun fields(forId: String): List<ConfigField> {
        repo.reloadFromDisk()
        val server = repo.servers.value.firstOrNull { it.id == forId } ?: return emptyList()
        return listOf(
            ReadOnlyField(
                path = "mcp.$forId.transport",
                displayName = "Transport",
                description = "Transport mode (http or stdio).",
                schema = ConfigSchema.StringType,
                read = {
                    val mode = if (!server.command.isNullOrBlank()) "stdio" else "http"
                    ConfigValue.Str(mode)
                },
            ),
            ClosureField(
                path = "mcp.$forId.enabled",
                displayName = "Enabled",
                description = "Whether this MCP server is enabled globally.",
                schema = ConfigSchema.Bool,
                risk = ConfigRisk.NORMAL,
                read = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Bool(current.enabled)
                },
                write = { v ->
                    val b = (v as? ConfigValue.Bool)?.value
                        ?: throw ConfigError.InvalidValue("expected boolean")
                    repo.reloadFromDisk()
                    if (repo.servers.value.none { it.id == forId }) {
                        throw ConfigError.UnknownPath("mcp.$forId")
                    }
                    repo.setEnabled(forId, b)
                },
            ),
            ClosureField(
                path = "mcp.$forId.note",
                displayName = "Note",
                description = "Optional display note for this MCP server.",
                schema = ConfigSchema.StringType,
                risk = ConfigRisk.NORMAL,
                read = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Str(current.note.orEmpty())
                },
                write = { v ->
                    val text = (v as? ConfigValue.Str)?.value
                        ?: throw ConfigError.InvalidValue("expected string")
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    repo.update(current.copy(note = text.trim().ifEmpty { null }))
                },
            ),
            ReadOnlyField(
                path = "mcp.$forId.url",
                displayName = "URL",
                description = "Remote HTTP/SSE endpoint URL, if configured.",
                schema = ConfigSchema.StringType,
                read = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Str(current.url.orEmpty())
                },
            ),
            ReadOnlyField(
                path = "mcp.$forId.command",
                displayName = "Command",
                description = "STDIO executable command, if configured.",
                schema = ConfigSchema.StringType,
                read = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Str(current.command.orEmpty())
                },
            ),
            ClosureField(
                path = "mcp.$forId.startup_timeout_seconds",
                displayName = "Startup Timeout (s)",
                description = "STDIO startup timeout in seconds (blank/0 resets to default 60s).",
                schema = ConfigSchema.IntType,
                risk = ConfigRisk.NORMAL,
                read = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.IntVal((current.startupTimeoutSeconds ?: 0).toLong())
                },
                write = { v ->
                    val n = (v as? ConfigValue.IntVal)?.value?.toInt()
                        ?: throw ConfigError.InvalidValue("expected integer")
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    repo.update(current.copy(startupTimeoutSeconds = n.takeIf { it > 0 }))
                },
            ),
        )
    }

    override fun add(payload: ConfigValue): String {
        val obj = (payload as? ConfigValue.Json)?.value as? org.json.JSONObject
            ?: throw ConfigError.InvalidValue("expected JSON object with id and url/command")
        val id = obj.optString("id").trim()
        if (id.isEmpty()) throw ConfigError.InvalidValue("id is required")
        val url = obj.optString("url").trim().ifEmpty { null }
        val command = obj.optString("command").trim().ifEmpty { null }
        if (url == null && command == null) {
            throw ConfigError.InvalidValue("either url or command must be provided")
        }
        val argsArr = obj.optJSONArray("args")
        val args = buildList {
            if (argsArr != null) {
                for (i in 0 until argsArr.length()) {
                    argsArr.optString(i).takeIf { it.isNotEmpty() }?.let(::add)
                }
            }
        }
        val server = MCPRepository.MCPServerConfig(
            id = id,
            note = obj.optString("note").trim().ifEmpty { null },
            enabled = obj.optBoolean("enabled", true),
            url = url,
            command = command,
            args = args,
            startupTimeoutSeconds = obj.optInt("startup_timeout_seconds", 0).takeIf { it > 0 },
        )
        repo.reloadFromDisk()
        if (!repo.add(server)) {
            throw ConfigError.InvalidValue("MCP server '$id' already exists or is invalid")
        }
        return id
    }

    override fun remove(id: String) {
        repo.reloadFromDisk()
        if (repo.servers.value.none { it.id == id }) {
            throw ConfigError.UnknownPath("mcp.$id")
        }
        repo.delete(id)
    }
}
