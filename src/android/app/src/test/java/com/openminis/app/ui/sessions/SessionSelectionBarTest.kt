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

    /**
     * [T-glass-selectbar] The same range with line comments dropped.
     *
     * The function's own header explains the old divider by naming
     * `Arrangement.SpaceEvenly`, and a forbidden-token check over raw text reads
     * that prose as code — which is why this test was failing on `main` before
     * anything here changed. Only code can compete with the cells.
     */
    private val toolbarCode: String = toolbar
        .lines()
        .filterNot { it.trimStart().startsWith("//") }
        .joinToString("\n")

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
            toolbarCode.contains("Arrangement.SpaceEvenly"))
        assertFalse("the divider was the bar's only asymmetry",
            toolbarCode.contains(".height(24.dp)"))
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

    // [T-glass-selectbar] The bar is drawn through the backdrop library, but the
    // geometry above is what the glass is poured into — both paths share the same
    // `cells` row, so the four equal cells can't drift between them.

    @Test
    fun `the glass surface is gated on API 33`() {
        assertTrue("glass fill comes from the captured list",
            toolbar.contains(".drawBackdrop("))
        assertTrue("lens() is a RuntimeShader and no-ops below 33, so the glass " +
            "must be conditional rather than progressive",
            toolbar.contains("Build.VERSION_CODES.TIRAMISU"))
        assertTrue("below 33 the bar stays the paper card",
            toolbar.contains("Surface("))
        assertTrue("both branches lay out the same cells", toolbar.contains("content = cells"))
    }

    @Test
    fun `the list is recorded only while the bar is up`() {
        assertTrue("the capturing layer exists",
            src.contains("rememberLayerBackdrop"))
        assertTrue("recording starts with selection",
            src.contains("if (isSelecting) {"))
        assertTrue("the paper is drawn into the layer, otherwise the glass " +
            "samples transparent pixels at the edges",
            src.contains("drawRect(pageColor)"))
        assertTrue(src.contains("Modifier.layerBackdrop(barBackdrop)"))
        assertTrue("the bar receives that layer",
            src.contains("backdrop = barBackdrop"))
    }
}
