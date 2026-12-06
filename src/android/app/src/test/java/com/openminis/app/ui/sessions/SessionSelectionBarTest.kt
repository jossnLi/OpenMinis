package com.openminis.app.ui.sessions

import com.openminis.app.ProductionSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [T-selectbar-even-cells] The multi-select bar is four equal cells.
 *
 * It used to be `Arrangement.SpaceEvenly` over four actions plus a 0.5dp
 * divider, so the divider consumed one of the five slots and the four icons
 * landed 214 / 195 / 180dp apart on a 390dp screen. iOS is `HStack(spacing: 0)`
 * with `.frame(maxWidth: .infinity)` per cell; these assertions hold Android to
 * the same geometry.
 */
class SessionSelectionBarTest {

    private val src = ProductionSources.read("ui/sessions/SessionListScreen.kt")

    private val toolbar: String = src
        .substringAfter("private fun SelectionToolbar(")
        .substringBefore("private fun SelectionAction(")

    private val action: String = src
        .substringAfter("private fun SelectionAction(")
        .substringBefore("// ─── Section Header (matching iOS")

    @Test
    fun `the bar is four cells of equal weight`() {
        val weights = Regex("""Modifier\.weight\(1f\)""").findAll(toolbar).count()
        assertEquals("one weighted cell per action", 4, weights)
    }

    @Test
    fun `no spacer or rule competes with the cells`() {
        assertFalse("SpaceEvenly plus a divider is what made the gaps uneven",
            toolbar.contains("Arrangement.SpaceEvenly"))
        assertFalse("the divider was the bar's only asymmetry",
            toolbar.contains(".height(24.dp)"))
    }

    @Test
    fun `the gesture inset sits outside the card`() {
        assertTrue(toolbar.contains(".navigationBarsPadding()"))
        assertTrue("card inset is 16 / 16 / 12",
            toolbar.contains(".padding(start = 16.dp, end = 16.dp, bottom = 12.dp)"))
        assertFalse("the old inset padded inside the Surface",
            toolbar.contains(".padding(horizontal = 16.dp, vertical = 14.dp)"))
    }

    @Test
    fun `the whole cell is the hit target and the icon carries the label`() {
        assertTrue(action.contains(".fillMaxHeight()"))
        assertTrue(action.contains(".clickable(enabled = enabled, onClick = onClick)"))
        assertTrue("icon is 20dp, centred in the cell", action.contains("Modifier.size(20.dp)"))
        assertTrue("no visible caption under the icon", !action.contains("fontSize = 10.5.sp"))
        assertTrue("TalkBack still names the action",
            action.contains("contentDescription = label"))
    }
}
