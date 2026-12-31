package com.openminis.app.tools

/**
 * [T-batch-read-after-write] Which calls of one tool batch must wait for which
 * (iOS BatchToolOrder, 1eb3e2bef; Windows `writers_before`). A reader
 * (`read_image`, `file_read`) waits for every writer (`shell_execute`,
 * `file_write`, `file_edit`) that precedes it in the batch, because models
 * routinely write a file and read it in the same turn. Nothing else is
 * ordered: writers, browser calls, sub agents and readers with no writer
 * before them still start together.
 */
object BatchToolOrder {
    val WRITERS: Set<String> = setOf("shell_execute", FileWriteTool.NAME, FileEditTool.NAME)
    val READERS: Set<String> = setOf(ReadImageTool.NAME, FileReadTool.NAME)

    /** Indices of the writers the call at [index] must wait for (empty unless it is a reader). */
    fun writersBefore(index: Int, names: List<String>): List<Int> {
        if (index !in names.indices || names[index] !in READERS) return emptyList()
        return (0 until index).filter { names[it] in WRITERS }
    }

    /**
     * 先规划后执行：当同一批工具中既包含 `update_steps` / `update_focus`，又包含其他业务
     * 执行工具时，让所有非进度工具先等待同批的进度工具完成落盘，确保步骤条先于执行展示。
     */
    fun progressToolsForExecution(index: Int, names: List<String>): List<Int> {
        if (index !in names.indices || AgentProgressTools.isProgressTool(names[index])) return emptyList()
        return names.indices.filter { it != index && AgentProgressTools.isProgressTool(names[it]) }
    }
}
