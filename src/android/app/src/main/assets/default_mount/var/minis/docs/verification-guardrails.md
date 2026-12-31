# Verification & Guardrails Checklist

Before marking the final `update_steps` items `done` or declaring a task finished, apply objective verification:

## 1. Code, Script & Web Changes
- Syntax / compile check: run the target script, unit test, or linter/compiler command in `shell_execute` after your FINAL edit.
- Never claim "should work" or "all tests pass" without observing actual exit code `0` after the last edit.
- For web/HTML previews under `/var/minis/workspace/`, confirm the entry file exists and relative assets match exact filenames.

## 2. File / Media Deliverables
- Re-read generated Markdown, JSON, or CSV outputs with `file_read` (spot-check tail and formatting) to guarantee no truncation or broken links.
- For image/audio/video deliverables, embed directly with `![desc](minis://...)` or provide clickable `[name](minis://...)` links.

## 3. Honesty & Error Reporting
- State only directly observed paths, symbols, command exit codes, and test counts.
- If a check cannot run in the mobile sandbox (missing SDK/network/permission), state the exact blocker honestly instead of hiding it.
