package co.vigilans.godofemacs.input

import java.awt.event.InputEvent
import java.awt.event.KeyEvent

internal object KeyTranslator {
    fun candidates(event: KeyEvent, metaActive: Boolean, meta: MetaKey): List<KeyChord> {
        val modifiers = if (metaActive) event.modifiersEx and meta.modifierMask.inv() else event.modifiersEx
        if (modifiers and (InputEvent.ALT_GRAPH_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK) != 0) return emptyList()
        val ctrl = modifiers and InputEvent.CTRL_DOWN_MASK != 0
        val shift = modifiers and InputEvent.SHIFT_DOWN_MASK != 0
        val candidates = ArrayList<KeyChord>(3)
        val char = event.keyChar
        if (char != KeyEvent.CHAR_UNDEFINED && char > ' ' && char != '\u007f' && !char.isLetterOrDigit()) {
            candidates += KeyChord(Key.Symbol(char), ctrl, metaActive)
        }
        if (event.keyCode != KeyEvent.VK_UNDEFINED) {
            candidates += KeyChord(Key.Code(event.keyCode), ctrl, metaActive, shift)
            if (shift && event.keyCode in KeyEvent.VK_A..KeyEvent.VK_Z) {
                candidates += KeyChord(Key.Code(event.keyCode), ctrl, metaActive)
            }
        }
        return candidates
    }

    fun isPlainPrintable(event: KeyEvent, meta: MetaKey): Boolean {
        val modifiers = event.modifiersEx and meta.modifierMask.inv()
        val altGr = modifiers and InputEvent.ALT_GRAPH_DOWN_MASK != 0
        if (!altGr && modifiers and (InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK) != 0) return false
        return event.keyChar != KeyEvent.CHAR_UNDEFINED && event.keyChar >= ' ' && event.keyChar != '\u007f'
    }

    fun digitOf(event: KeyEvent, metaHeld: Boolean, meta: MetaKey): Int? {
        val modifiers = if (metaHeld) event.modifiersEx and meta.modifierMask.inv() else event.modifiersEx
        if (modifiers and InputEvent.ALT_GRAPH_DOWN_MASK != 0) return null
        if (modifiers and (InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK) != 0) return null
        if (!metaHeld) return event.keyChar.takeIf { it in '0'..'9' }?.minus('0')
        if (event.isShiftDown) return null
        return when (event.keyCode) {
            in KeyEvent.VK_0..KeyEvent.VK_9 -> event.keyCode - KeyEvent.VK_0
            in KeyEvent.VK_NUMPAD0..KeyEvent.VK_NUMPAD9 -> event.keyCode - KeyEvent.VK_NUMPAD0
            else -> null
        }
    }

    fun isBareModifier(event: KeyEvent): Boolean = event.keyCode in BARE_MODIFIERS

    private val BARE_MODIFIERS = setOf(
        KeyEvent.VK_SHIFT, KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_META,
        KeyEvent.VK_ALT_GRAPH, KeyEvent.VK_WINDOWS, KeyEvent.VK_CAPS_LOCK,
    )
}