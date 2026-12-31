# Batch & Parallel Subagent Playbook (Planner / Executor)

Follow this playbook whenever a task has **3+ independent items** (e.g., 4+ images/screenshots via `read_image`, multiple URLs, multi-directory code audits, or bulk document conversion).

## 1. Planner / Executor Split
1. **Planner (Main agent)**:
   - Inspect only the index/count first (do NOT read all raw items in the main context).
   - Call `update_steps` FIRST (Plan-First) showing 3-5 clear milestones:
     - Step 1: Collect / inspect item list
     - Step 2: Dispatch parallel subagents across shards
     - Step 3: Verify outputs & synthesize final answer
2. **Executors (Parallel `subagent_task`)**:
   - Evenly split items into **2-3 parallel shards** (e.g., `#1: items 1-4`, `#2: items 5-8`, `#3: items 9-12`) in the SAME turn using `wait=false`.
   - Give each subagent exact file paths/indices and require a **concise structured summary** (not verbose logs).
3. **Synthesis (Main agent)**:
   - Wait for `<agent_callback>` completions, cross-check timeline/consistency, update `update_steps`, and output the clean final response.

## 2. When NOT to Spawn Subagents
- 1-2 simple file reads or single quick shell lookup.
- Tasks needing immediate interactive `user_ask` clarification mid-way.
