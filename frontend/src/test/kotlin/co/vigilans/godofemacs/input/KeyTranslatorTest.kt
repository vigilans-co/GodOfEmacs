package co.vigilans.godofemacs.input

import java.awt.Canvas
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyTranslatorTest {
    @Test
    fun translatesControlAndShiftedPunctuation() {
        val controlK = event(KeyEvent.VK_K, '\u000b', InputEvent.CTRL_DOWN_MASK)
        assertTrue(KeyTranslator.candidates(controlK, false, MetaKey.DEFAULT).contains(KeyChord(Key.Code(KeyEvent.VK_K), ctrl = true)))
        val shiftedNine = event(KeyEvent.VK_9, '(', InputEvent.CTRL_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK)
        assertTrue(KeyTranslator.candidates(shiftedNine, false, MetaKey.DEFAULT).contains(KeyChord(Key.Code(KeyEvent.VK_9), ctrl = true, shift = true)))
        assertTrue(KeyTranslator.candidates(shiftedNine, false, MetaKey.DEFAULT).contains(KeyChord(Key.Symbol('('), ctrl = true)))
    }

    @Test
    fun recognizesAltGrPrintableTextAndDigits() {
        val altGr = event(KeyEvent.VK_E, '€', InputEvent.ALT_GRAPH_DOWN_MASK)
        assertTrue(KeyTranslator.isPlainPrintable(altGr, MetaKey.DEFAULT))
        assertEquals(null, KeyTranslator.digitOf(altGr, false, MetaKey.DEFAULT))
        assertTrue(KeyTranslator.candidates(altGr, false, MetaKey.DEFAULT).isEmpty())
        val altGrWithControl = event(KeyEvent.VK_E, '€', InputEvent.ALT_GRAPH_DOWN_MASK or InputEvent.CTRL_DOWN_MASK)
        assertTrue(KeyTranslator.candidates(altGrWithControl, false, MetaKey.DEFAULT).isEmpty())
        val altOption = MetaKey(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_LEFT)
        val optionF = event(KeyEvent.VK_F, 'ƒ', InputEvent.ALT_DOWN_MASK, KeyEvent.KEY_LOCATION_LEFT)
        assertTrue(KeyTranslator.candidates(optionF, true, altOption).contains(KeyChord(Key.Code(KeyEvent.VK_F), meta = true)))
    }

    @Test
    fun otherSideAltRemainsAnIdeModifier() {
        val rightAltMeta = MetaKey(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_RIGHT)
        val leftAltEnter = event(KeyEvent.VK_ENTER, '\n', InputEvent.ALT_DOWN_MASK, KeyEvent.KEY_LOCATION_LEFT)
        assertTrue(KeyTranslator.candidates(leftAltEnter, false, rightAltMeta).isEmpty())
        assertTrue(KeyTranslator.candidates(leftAltEnter, true, rightAltMeta).contains(KeyChord(Key.Code(KeyEvent.VK_ENTER), meta = true)))
        assertEquals(null, KeyTranslator.digitOf(event(KeyEvent.VK_1, '1', InputEvent.ALT_DOWN_MASK), false, rightAltMeta))
    }

    private fun event(keyCode: Int, keyChar: Char, modifiers: Int, location: Int = KeyEvent.KEY_LOCATION_STANDARD) =
        KeyEvent(Canvas(), KeyEvent.KEY_PRESSED, 0L, modifiers, keyCode, keyChar, location)
}