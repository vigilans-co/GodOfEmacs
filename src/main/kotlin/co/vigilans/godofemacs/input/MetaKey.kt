package co.vigilans.godofemacs.input

import java.awt.event.InputEvent
import java.awt.event.KeyEvent

data class MetaKey(val keyCode: Int, val location: Int) {
    val isModifier: Boolean get() = keyCode in MODIFIER_CODES
    val modifierMask: Int get() = when (keyCode) {
        KeyEvent.VK_ALT -> InputEvent.ALT_DOWN_MASK
        KeyEvent.VK_META -> InputEvent.META_DOWN_MASK
        KeyEvent.VK_ALT_GRAPH -> InputEvent.ALT_GRAPH_DOWN_MASK
        else -> 0
    }

    fun matches(event: KeyEvent): Boolean =
        event.keyCode == keyCode && (location == KeyEvent.KEY_LOCATION_UNKNOWN || event.keyLocation == location)

    companion object {
        val DEFAULT = MetaKey(KeyEvent.VK_ESCAPE, KeyEvent.KEY_LOCATION_UNKNOWN)
        private val MODIFIER_CODES = setOf(KeyEvent.VK_ALT, KeyEvent.VK_META, KeyEvent.VK_ALT_GRAPH)

        fun from(state: co.vigilans.godofemacs.settings.EmacsSettings.State) = MetaKey(state.metaKeyCode, state.metaKeyLocation)
    }
}