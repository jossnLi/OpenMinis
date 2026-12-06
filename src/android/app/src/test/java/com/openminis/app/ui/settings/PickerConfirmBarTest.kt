package com.openminis.app.ui.settings

import com.openminis.app.ProductionSources
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [T-picker-confirm-bar] The multi-select pickers confirm from a footer, not
 * from the top bar.
 *
 * The three pickers (add models to a group, add models to the agent loop, add
 * groups to the agent loop) each grew their own copy of the same bottom bar, and
 * the two agent-loop ones had drifted back to a top-right "取消" + count pill.
 * These assertions pin the shared bar and the absence of the corner version, so
 * a future screen copy-pastes the right shape.
 */
class PickerConfirmBarTest {

    private val bar = ProductionSources.read("ui/settings/SettingsConfirmBar.kt")

    @Test
    fun `the shared bar is a hairline plus a full width ink button`() {
        assertTrue(bar.contains("HorizontalDivider("))
        assertTrue(bar.contains("thickness = 0.5.dp,"))
        assertTrue("the button spans the bar", bar.contains(".fillMaxWidth()"))
        assertTrue("it clears the gesture inset", bar.contains(".navigationBarsPadding()"))
        assertTrue("enabled is ink, not the accent", bar.contains("containerColor = MaterialTheme.colorScheme.onSurface,"))
        assertTrue("disabled is an ink wash", bar.contains("alpha = 0.08f"))
        assertTrue(bar.contains("RoundedCornerShape(12.dp)"))
    }

    @Test
    fun `every picker confirms from the bottom bar`() {
        for (caller in listOf(
            "ui/settings/AddModelsToGroupScreen.kt",
            "ui/settings/AgentLoopAddSheets.kt",
        )) {
            val src = ProductionSources.read(caller)
            assertTrue(caller, src.contains("bottomBar = {"))
            assertTrue(caller, src.contains("SettingsConfirmBar("))
            assertFalse("$caller owns no bar of its own", src.contains("private fun AddModelsConfirmBar("))
        }
    }

    @Test
    fun `the agent loop pickers keep the header for the title only`() {
        val src = ProductionSources.read("ui/settings/AgentLoopAddSheets.kt")
        assertFalse("no 取消 beside the count pill", src.contains("R.string.common_cancel"))
        assertFalse("no count pill in the corner", src.contains("padding(end = 8.dp)"))
        // Two pickers, two bars — one each.
        assertTrue(src.split("SettingsConfirmBar(").size - 1 == 2)
    }
}
