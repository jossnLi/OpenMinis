package com.openminis.app.ui.chat

import com.openminis.app.tools.AgentProgressTools
import com.openminis.app.tools.BatchToolOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrentTurnProgressIsolationTest {

    private fun toolBlock(
        id: String,
        toolName: String = "shell_execute",
        title: String = "",
        args: String = "",
        status: ToolBlockStatus = ToolBlockStatus.SUCCESS,
    ) = AssistantBlock(
        id = id,
        kind = "tool_use",
        toolName = toolName,
        toolTitle = title.ifEmpty { null },
        toolArgs = args,
        toolStatus = status,
    )

    @Test
    fun `new user turn isolates prior failed update_steps from floating bar progress`() {
        val oldPlanArgs = """{"steps":[{"title":"生成缩略图与作品数据","status":"failed"},{"title":"在对话中内嵌可浏览作品库页","status":"done"},{"title":"抽查预览效果","status":"done"}]}"""
        val messages = listOf(
            ChatMessage(id = "u1", role = "user", content = "帮我做一个作品库页"),
            ChatMessage(
                id = "a1",
                role = "assistant",
                content = "",
                toolBlocks = listOf(
                    toolBlock("t1", AgentProgressTools.UPDATE_STEPS, args = oldPlanArgs),
                    toolBlock("t2", "shell_execute", title = "生成缩略图", status = ToolBlockStatus.FAILED),
                ),
            ),
            ChatMessage(id = "u2", role = "user", content = "帮我提取抖音图文作品图片"),
            ChatMessage(
                id = "a2",
                role = "assistant",
                content = "",
                toolBlocks = listOf(
                    toolBlock("t3", "shell_execute", title = "解析抖音分享短链", status = ToolBlockStatus.SUCCESS),
                    toolBlock("t4", "shell_execute", title = "下载11张聊天记录图片", status = ToolBlockStatus.SUCCESS),
                    toolBlock("t5", "read_image", title = "读取第1张聊天记录", status = ToolBlockStatus.RUNNING),
                ),
            ),
        )

        val current = floatingToolBarCurrentTurnBlocks(messages)
        assertEquals("u2", current.turnKey)
        assertEquals(listOf("t3", "t4", "t5"), current.blocks.map { it.id })

        val parsed = AgentProgressTools.parseProgress(current.blocks, messageIsStreaming = true)!!
        assertTrue("new turn without update_steps must not inherit old turn steps", parsed.steps.isEmpty())
        assertEquals(0, parsed.failedCount)

        val fallbackSteps = AgentProgressTools.deriveLiveFallbackSteps(current.blocks) {
            it.toolTitle ?: it.toolName.orEmpty()
        }
        assertEquals(3, fallbackSteps.size)
        assertEquals("解析抖音分享短链", fallbackSteps[0].title)
        assertEquals(AgentProgressTools.StepStatus.DONE, fallbackSteps[0].status)
        assertEquals("下载11张聊天记录图片", fallbackSteps[1].title)
        assertEquals(AgentProgressTools.StepStatus.DONE, fallbackSteps[1].status)
        assertEquals("读取第1张聊天记录", fallbackSteps[2].title)
        assertEquals(AgentProgressTools.StepStatus.IN_PROGRESS, fallbackSteps[2].status)
    }

    @Test
    fun `agent_callback user-role message does not split active task turn`() {
        val planArgs = """{"steps":[{"title":"下载聊天记录图片","status":"done"},{"title":"并行识图转录","status":"in_progress"},{"title":"汇总输出 Markdown","status":"pending"}]}"""
        val messages = listOf(
            ChatMessage(id = "u1", role = "user", content = "提取 11 张图"),
            ChatMessage(
                id = "a1",
                role = "assistant",
                content = "",
                toolBlocks = listOf(
                    toolBlock("t1", AgentProgressTools.UPDATE_STEPS, args = planArgs),
                    toolBlock("t2", "subagent_task", title = "识图第1-4张", status = ToolBlockStatus.SUCCESS),
                ),
            ),
            ChatMessage(
                id = "cb1",
                role = "user",
                content = "<agent_callback kind=\"finished\" job=\"j1\" status=\"completed\">done</agent_callback>",
            ),
            ChatMessage(
                id = "a2",
                role = "assistant",
                content = "",
                toolBlocks = listOf(
                    toolBlock("t3", "file_write", title = "汇总保存 Markdown", status = ToolBlockStatus.RUNNING),
                ),
            ),
        )

        val current = floatingToolBarCurrentTurnBlocks(messages)
        assertEquals("u1", current.turnKey)
        assertEquals(listOf("t1", "t2", "t3"), current.blocks.map { it.id })
        val parsed = AgentProgressTools.parseProgress(current.blocks, messageIsStreaming = true)!!
        assertEquals(3, parsed.steps.size)
        assertEquals("并行识图转录", parsed.steps[1].title)
    }

    @Test
    fun `different real user turns yield distinct turnKeys and cap fallback steps`() {
        val blocks = (1..8).map { i ->
            toolBlock("b$i", "read_image", title = "读取第${i}张图片", status = ToolBlockStatus.SUCCESS)
        }
        val fallback = AgentProgressTools.deriveLiveFallbackSteps(blocks) { it.toolTitle.orEmpty() }
        assertEquals(6, fallback.size)
        assertEquals("读取第3张图片", fallback.first().title)
        assertEquals("读取第8张图片", fallback.last().title)

        val m1 = listOf(ChatMessage(id = "u1", role = "user", content = "A"))
        val m2 = m1 + ChatMessage(id = "u2", role = "user", content = "B")
        assertNotEquals(floatingToolBarCurrentTurnBlocks(m1).turnKey, floatingToolBarCurrentTurnBlocks(m2).turnKey)
    }

    @Test
    fun `plan-first batch ordering runs progress tools before execution tools`() {
        val names = listOf("shell_execute", AgentProgressTools.UPDATE_STEPS, AgentProgressTools.UPDATE_FOCUS, "subagent_task")
        assertEquals(listOf(1, 2), BatchToolOrder.progressToolsForExecution(0, names))
        assertEquals(emptyList<Int>(), BatchToolOrder.progressToolsForExecution(1, names))
        assertEquals(emptyList<Int>(), BatchToolOrder.progressToolsForExecution(2, names))
        assertEquals(listOf(1, 2), BatchToolOrder.progressToolsForExecution(3, names))

        assertTrue(AgentProgressTools.isExecutionToolNeedingPlan("shell_execute"))
        assertTrue(AgentProgressTools.isExecutionToolNeedingPlan("subagent_task"))
        assertFalse(AgentProgressTools.isExecutionToolNeedingPlan(AgentProgressTools.UPDATE_STEPS))
        assertTrue(
            AgentProgressTools.planFirstReminderText("shell_execute")
                .contains(AgentProgressTools.PLAN_FIRST_REMINDER_MARKER),
        )
    }

    @Test
    fun `queued prompt respects interruptAtBoundary flag for wait vs steer`() {
        val waitPrompt = QueuedPrompt(
            id = "q1",
            text = "等做完再帮我写测试",
            origin = QueuedPromptOrigin.USER,
            interruptAtBoundary = false,
        )
        assertTrue(QueuedPromptBatching.nextInsertBatch(listOf(waitPrompt)).isEmpty())
        assertEquals(listOf("q1"), QueuedPromptBatching.nextDrainBatch(listOf(waitPrompt)).map { it.id })

        val steerPrompt = waitPrompt.copy(id = "q2", interruptAtBoundary = true)
        assertEquals(listOf("q2"), QueuedPromptBatching.nextInsertBatch(listOf(waitPrompt, steerPrompt)).map { it.id })
    }

    @Test
    fun `intermediate exploratory failed shell with final reply does not mark turn as interrupted`() {
        val stepsJson = """{"steps":[{"title":"定位媒体文件","status":"done"},{"title":"复制到目录","status":"in_progress"},{"title":"确认结果","status":"done"}]}"""
        val blocks = listOf(
            toolBlock("s1", AgentProgressTools.UPDATE_STEPS, args = stepsJson),
            toolBlock("c1", "shell_execute", title = "查看目录", status = ToolBlockStatus.FAILED),
            toolBlock("c2", "memory_get", title = "回忆下载记录", status = ToolBlockStatus.SUCCESS),
            AssistantBlock(id = "txt", kind = "text", content = "我全盘找了一遍，没找到下载的图片。"),
        )
        val parsed = AgentProgressTools.parseProgress(blocks, messageIsStreaming = false, hasMessageError = false)!!
        assertFalse("recovered turn with reply must not report failure", parsed.hasFailure)
        assertEquals(AgentProgressTools.StepStatus.DONE, parsed.steps[1].status)
    }

    @Test
    fun `terminal failed action without recovery reply still marks turn as interrupted`() {
        val stepsJson = """{"steps":[{"title":"检查环境","status":"done"},{"title":"执行发布","status":"in_progress"}]}"""
        val blocks = listOf(
            toolBlock("s1", AgentProgressTools.UPDATE_STEPS, args = stepsJson),
            toolBlock("c1", "shell_execute", title = "执行发布命令", status = ToolBlockStatus.FAILED),
        )
        val parsed = AgentProgressTools.parseProgress(blocks, messageIsStreaming = false, hasMessageError = false)!!
        assertTrue(parsed.hasFailure)
        assertEquals(AgentProgressTools.StepStatus.FAILED, parsed.steps[1].status)
    }
}
