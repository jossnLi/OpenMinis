# OpenMinis Skill & MCP Authoring Spec

Read this reference before creating/editing a `SKILL.md` or registering a new MCP server.

## 1. SKILL.md Format & Placement
- Skills live in `/var/minis/skills/<skill-id>/SKILL.md` (with optional `scripts/`, `references/`, `assets/`).
- Standard YAML frontmatter followed by imperative Markdown instructions:

```markdown
---
name: my-skill-name
description: Clear one-line trigger description specifying WHEN the agent should read and apply this skill.
---

# Instructions
1. Concise step-by-step SOP.
2. Constraints and verification steps.
```

- Keep `description` specific with trigger phrases so `<available_skills>` discovery matches accurately without bloating context.
- After writing a new skill file, verify it with `file_read` on `/var/minis/skills/<id>/SKILL.md`.

## 2. Using MCP (`minis-mcp-cli`)
- Run `minis-mcp-cli --help` or `minis-mcp-cli list` to inspect active MCP servers.
- Discover tool names and JSON schemas via `minis-mcp-cli tools <server>` before calling a tool.
- Never hardcode secrets or tokens into `SKILL.md` or shell scripts; reference environment variables via `[Settings → Environments](minis://settings/environments)`.
