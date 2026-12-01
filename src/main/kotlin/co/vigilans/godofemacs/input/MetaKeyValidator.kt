package co.vigilans.godofemacs.input

import java.awt.event.KeyEvent

object MetaKeyValidator {
    sealed interface Verdict {
        data object Ok : Verdict
        data class Rejected(val reason: String) : Verdict
    }

    fun normalizedLocation(event: KeyEvent): Int =
        if (event.keyCode in MODIFIER_CODES) event.keyLocation else KeyEvent.KEY_LOCATION_UNKNOWN

    fun validate(key: MetaKey): Verdict {
        val code = key.keyCode
        if (code == KeyEvent.VK_UNDEFINED) return Verdict.Rejected("This key cannot be used as META")
        if (code in setOf(KeyEvent.VK_SHIFT, KeyEvent.VK_CONTROL, KeyEvent.VK_CAPS_LOCK)) {
            return Verdict.Rejected("Shift and Control must remain available for key chords")
        }
        if (code in MODIFIER_CODES) return Verdict.Ok
        if (code == KeyEvent.VK_ESCAPE || code in KeyEvent.VK_F1..KeyEvent.VK_F24 || code in PREFIX_CODES) return Verdict.Ok
        return Verdict.Rejected("This key is needed for typing or navigation")
    }

    fun displayName(key: MetaKey): String {
        val name = when (key.keyCode) {
            KeyEvent.VK_ALT -> "Alt/Option"
            KeyEvent.VK_META -> "Command"
            KeyEvent.VK_ALT_GRAPH -> "AltGr"
            else -> KeyEvent.getKeyText(key.keyCode)
        }
        return when (key.location) {
            KeyEvent.KEY_LOCATION_LEFT -> "Left $name"
            KeyEvent.KEY_LOCATION_RIGHT -> "Right $name"
            else -> name
        }
    }

    private val MODIFIER_CODES = setOf(KeyEvent.VK_ALT, KeyEvent.VK_META, KeyEvent.VK_ALT_GRAPH)
    private val PREFIX_CODES = setOf(KeyEvent.VK_INSERT, KeyEvent.VK_PAUSE, KeyEvent.VK_CONTEXT_MENU, KeyEvent.VK_SCROLL_LOCK)
}