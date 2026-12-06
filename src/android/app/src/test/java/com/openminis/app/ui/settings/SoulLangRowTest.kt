package com.openminis.app.ui.settings

import com.openminis.app.ProductionSources
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [T-soul-identity-rhythm] The Persona page's language choice sits in the
 * Identity card, on the same rhythm as the name and style rows above it.
 *
 * It used to be a mini-form inside that card: a 13sp caption 4dp from the card
 * edge, three equal-width buttons with the selected one filled with `primary`.
 * Three gutters and one saturated block inside a paper card is what made the
 * section look assembled; the wrap bug this test used to guard against
 * ("Englis"/"h" on narrow phones) is now covered by the pill being as wide as
 * its label plus 12dp, with the label itself pinned to one line.
 */
class SoulLangRowTest {

    private val picker: String = ProductionSources.read("ui/settings/SoulSettingsScreen.kt")
        .substringAfter("private fun LangPicker(")
        .substringBefore("\n}\n")

    @Test
    fun `the language choice is a row on the card rhythm, not a form inside it`() {
        assertTrue("row keeps the 52dp settings rhythm", picker.contains("heightIn(min = 52.dp)"))
        assertTrue("row uses the card's 12dp gutter", picker.contains("padding(horizontal = 12.dp)"))
        assertTrue(
            "the name column matches SectionLabelFieldRow so the three rows align",
            picker.contains("width(92.dp)"),
        )
    }

    @Test
    fun `the choice wears the paper segmented tokens, not a primary fill`() {
        assertFalse("no filled primary button in the card", picker.contains("MinisButton("))
        assertFalse("no outlined M3 button in the card", picker.contains("MinisOutlinedButton("))
        assertTrue("pill matches SettingsSegmented", picker.contains("surfaceContainerHigh"))
        assertTrue("track is the same 5.5% ink wash", picker.contains("alpha = 0.055f"))
    }

    @Test
    fun `the track is only as wide as its labels and never wraps`() {
        assertTrue(
            "the track hugs its content and is pushed right by a spacer",
            picker.contains("Spacer(Modifier.weight(1f))"),
        )
        assertFalse("segments are not equal thirds of the row", picker.contains("weight(1f, fill"))
        assertTrue("label stays on one line", picker.contains("maxLines = 1"))
        assertTrue("label never soft-wraps", picker.contains("softWrap = false"))
    }
}
