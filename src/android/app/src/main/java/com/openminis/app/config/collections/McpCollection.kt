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
import com.openminis.app.config.readable.ConfigReadable
import com.openminis.app.config.readable.ConfigValueFormatter
import com.openminis.app.config.readable.NumberUnit
import com.openminis.app.config.readable.ReadableArg
import com.openminis.app.config.readable.ReadableLine
import com.openminis.app.config.readable.RedactedConfigValue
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

    override val readableSubjectFormat: String get() = "MCP server “%1\$@” – %2\$@"

    override fun entityLabel(id: String): String? =
        repo.servers.value.firstOrNull { it.id == id }?.id

    override fun readableForAdd(payload: RedactedConfigValue): List<ReadableLine> {
        val d = (payload.value as? ConfigValue.Obj)?.value ?: return emptyList()
        val id = (d["id"] as? ConfigValue.Str)?.value?.takeIf(String::isNotBlank) ?: "?"
        return listOf(ReadableLine("Add MCP server “%@”", listOf(ReadableArg.Text(id))))
    }

    override fun readableForRemove(id: String): List<ReadableLine> {
        if (repo.servers.value.none { it.id == id }) return emptyList()
        return listOf(ReadableLine("Delete MCP server “%@”", listOf(ReadableArg.Text(id))))
    }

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
                valueSchema = ConfigSchema.Str(),
                reader = {
                    val mode = if (!server.command.isNullOrBlank()) "stdio" else "http"
                    ConfigValue.Str(mode)
                },
            ),
            ClosureField(
                path = "mcp.$forId.enabled",
                displayName = "Enabled",
                description = "Whether this MCP server is enabled globally.",
                valueSchema = ConfigSchema.Bool,
                risk = ConfigRisk.NORMAL,
                revertable = true,
                readable = ConfigReadable(
                    ConfigValueFormatter.Bool(on = "Enabled", off = "Disabled"),
                    label = "Status",
                ),
                reader = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Bool(current.enabled)
                },
                writer = { v ->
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
                valueSchema = ConfigSchema.Str(maxLength = 500),
                risk = ConfigRisk.NORMAL,
                revertable = true,
                readable = ConfigReadable(ConfigValueFormatter.Text(preview = 60)),
                reader = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Str(current.note.orEmpty())
                },
                writer = { v ->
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
                valueSchema = ConfigSchema.Str(),
                reader = {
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
                valueSchema = ConfigSchema.Str(),
                reader = {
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
                valueSchema = ConfigSchema.Int(),
                risk = ConfigRisk.NORMAL,
                revertable = true,
                readable = ConfigReadable(ConfigValueFormatter.Number(NumberUnit.SECONDS)),
                reader = {
                    repo.reloadFromDisk()
                    val current = repo.servers.value.firstOrNull { it.id == forId }
                        ?: throw ConfigError.UnknownPath("mcp.$forId")
                    ConfigValue.Int(current.startupTimeoutSeconds ?: 0)
                },
                writer = { v ->
                    val n = (v as? ConfigValue.Int)?.value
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
        val obj = (payload as? ConfigValue.Obj)?.value
            ?: throw ConfigError.InvalidValue("expected JSON object with id and url/command")
        fun str(key: String): String? = (obj[key] as? ConfigValue.Str)?.value?.trim()?.ifEmpty { null }
        val id = str("id") ?: throw ConfigError.InvalidValue("id is required")
        val url = str("url")
        val command = str("command")
        if (url == null && command == null) {
            throw ConfigError.InvalidValue("either url or command must be provided")
        }
        val args = (obj["args"] as? ConfigValue.Arr)?.value
            ?.mapNotNull { (it as? ConfigValue.Str)?.value?.takeIf(String::isNotEmpty) }
            .orEmpty()
        val enabled = (obj["enabled"] as? ConfigValue.Bool)?.value ?: true
        val startupTimeoutSeconds = (obj["startup_timeout_seconds"] as? ConfigValue.Int)
            ?.value?.takeIf { it > 0 }
        val server = MCPRepository.MCPServerConfig(
            id = id,
            note = str("note"),
            enabled = enabled,
            url = url,
            command = command,
            args = args,
            startupTimeoutSeconds = startupTimeoutSeconds,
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