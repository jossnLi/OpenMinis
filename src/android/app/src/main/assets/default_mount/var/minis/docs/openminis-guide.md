# OpenMinis Built-in Guide

Quick operational facts when the user asks how OpenMinis works or where to configure a capability. Only cite features described below or verified via `minis-config` / source files.

## 1. Core Surfaces & Links
Use clickable Markdown links with `minis://settings/<path>` (never pass `minis://` action links to `browser_use`):
- Providers & API keys: `[Settings → Providers](minis://settings/providers)`
- Model groups & routing (e.g. primary / subagent / vision / voice): `[Settings → Model Groups](minis://settings/model-groups)`
- Token & quota usage: `[Settings → Usage](minis://settings/usage)`
- Skills & marketplace: `[Settings → Skills](minis://settings/skills)`
- Memory (GLOBAL.md & daily logs): `[Settings → Memory](minis://settings/memory)`
- App appearance & Liquid Glass: `[Settings → Appearance](minis://settings/appearance)`
- Android permissions (Shizuku / Accessibility / Storage): `[Settings → Permissions](minis://settings/permissions)`
- Environment secrets (`$API_KEY` etc.): `[Settings → Environments](minis://settings/environments)`

## 2. Connectors & Integrations
- Supported connectors provide one-tap / zero-jargon setup inside Connectors / App Integration settings (e.g. Amap MCP, DingTalk CLI device flow, Gmail/Outlook, Notion, GitHub, etc.).
- Check available configured MCP servers using `minis-mcp-cli list` before asking the user to enter credentials manually.

## 3. Queueing vs Step-Boundary Steering
- If the user sends a follow-up message while a turn is running, it appears as a dashed queued bubble with a mode toggle chip:
  - **Step-boundary Steer (下步插队, default)**: Delivered immediately after the current running tool finishes, before the next model request.
  - **Queue until finished (结束后发)**: Held in queue until the entire active turn converges cleanly.
