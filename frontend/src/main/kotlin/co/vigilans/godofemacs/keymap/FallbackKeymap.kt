package co.vigilans.godofemacs.keymap

import co.vigilans.godofemacs.input.Key
import co.vigilans.godofemacs.input.KeyChord
import com.intellij.openapi.keymap.KeymapManager
import com.intellij.openapi.actionSystem.KeyboardShortcut
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.KeyStroke

internal object FallbackKeymap {
    fun actionIds(
        selection: String?,
        prefix: List<KeyChord>,
        metaPending: Boolean,
        metaHeld: Boolean,
        event: KeyEvent,
        candidates: List<KeyChord>,
    ): List<String> {
        val manager = KeymapManager.getInstance()
        val keymap = when (selection) {
            "emacs" -> manager.getKeymap("Emacs")
            "active" -> manager.activeKeymap
            else -> null
        } ?: return emptyList()
        val shortcuts = ArrayList<KeyboardShortcut>()
        candidates.forEach { chord ->
            if (metaPending && prefix.isEmpty()) {
                shortcuts += KeyboardShortcut(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), eventStroke(event))
                shortcuts += KeyboardShortcut(eventStroke(event, alt = true), null)
            } else if (prefix.isEmpty() && metaHeld) {
                shortcuts += KeyboardShortcut(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), eventStroke(event))
                shortcuts += KeyboardShortcut(eventStroke(event, alt = true), null)
            } else if (prefix.size == 1) {
                shortcuts += KeyboardShortcut(stroke(prefix.single()), eventStroke(event, alt = chord.meta))
            } else if (prefix.isEmpty()) {
                shortcuts += KeyboardShortcut(eventStroke(event, alt = chord.meta), null)
            }
        }
        return shortcuts.asSequence()
            .flatMap { keymap.getActionIdList(it).asSequence() }
            .filterNot { it == "SetShortcutAction" || it.startsWith("GodOfEmacs.") }
            .distinct()
            .toList()
    }

    fun activeKeymapBinds(event: KeyEvent): Boolean {
        return activeKeymapActionIds(event).isNotEmpty()
    }

    fun activeKeymapActionIds(event: KeyEvent): List<String> =
        KeymapManager.getInstance().activeKeymap.getActionIdList(KeyboardShortcut(realEventStroke(event), null))
            .filterNot { it == "SetShortcutAction" || it.startsWith("GodOfEmacs.") }
            .distinct()

    private fun stroke(chord: KeyChord): KeyStroke {
        val keyCode = when (val key = chord.key) {
            is Key.Code -> key.vk
            is Key.Symbol -> KeyEvent.getExtendedKeyCodeForChar(key.ch.code)
        }
        var modifiers = 0
        if (chord.ctrl) modifiers = modifiers or InputEvent.CTRL_DOWN_MASK
        if (chord.meta) modifiers = modifiers or InputEvent.ALT_DOWN_MASK
        if (chord.shift) modifiers = modifiers or InputEvent.SHIFT_DOWN_MASK
        return KeyStroke.getKeyStroke(keyCode, modifiers)
    }

    private fun eventStroke(event: KeyEvent, alt: Boolean = false): KeyStroke {
        var modifiers = event.modifiersEx and (InputEvent.CTRL_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK)
        if (alt) modifiers = modifiers or InputEvent.ALT_DOWN_MASK
        return KeyStroke.getKeyStroke(event.keyCode, modifiers)
    }

    private fun realEventStroke(event: KeyEvent): KeyStroke {
        val modifiers = event.modifiersEx and (
            InputEvent.CTRL_DOWN_MASK or InputEvent.ALT_DOWN_MASK or InputEvent.META_DOWN_MASK or
                InputEvent.SHIFT_DOWN_MASK or InputEvent.ALT_GRAPH_DOWN_MASK
            )
        return KeyStroke.getKeyStroke(event.keyCode, modifiers)
    }
}