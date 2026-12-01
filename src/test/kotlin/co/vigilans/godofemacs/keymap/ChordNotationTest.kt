package co.vigilans.godofemacs.keymap

import org.junit.Assert.assertEquals
import org.junit.Test

class ChordNotationTest {
    @Test
    fun everyDefaultChordRoundTrips() {
        (DefaultBindings.TIER1.values + DefaultBindings.TIER2.values).flatten().forEach { notation ->
            val chords = ChordNotation.parseSequence(notation)
            assertEquals(notation, ChordNotation.formatSequence(chords))
        }
    }

    @Test
    fun bindingListKeepsPrefixWithFollowingKey() {
        assertEquals(listOf("C-x (", "C-x S-9", "C-e"), ChordNotation.parseBindings("C-x ( C-x S-9  C-e"))
    }

    @Test
    fun threeKeyBindingsKeepBothPrefixes() {
        val notation = "C-x 4 f"
        assertEquals(notation, ChordNotation.formatSequence(ChordNotation.parseSequence(notation)))
        assertEquals(listOf("C-x 4 f", "C-x 4 C-f", "C-x 4 b"), ChordNotation.parseBindings(notation + " C-x 4 C-f C-x 4 b"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedChordIsRejected() {
        ChordNotation.parse("C-what")
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPrefixSequenceIsRejected() {
        ChordNotation.parseSequence("C-a e")
    }
}
