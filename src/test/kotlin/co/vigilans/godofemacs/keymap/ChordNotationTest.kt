package co.vigilans.godofemacs.keymap

import org.junit.Assert.assertEquals
import org.junit.Test

class ChordNotationTest {
    @Test
    fun everyDefaultChordRoundTrips() {
        (DefaultBindings.TIER1.values + DefaultBindings.TIER2.values).flatten().forEach { notation ->
            val chord = ChordNotation.parse(notation)
            assertEquals(notation, ChordNotation.format(chord))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedChordIsRejected() {
        ChordNotation.parse("C-what")
    }
}