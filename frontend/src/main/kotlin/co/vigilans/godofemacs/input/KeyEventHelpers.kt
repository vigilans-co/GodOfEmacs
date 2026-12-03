package co.vigilans.godofemacs.input

import java.awt.event.InputEvent
import java.awt.event.KeyEvent

internal object KeyEventHelpers {
    fun isControl(event: KeyEvent, keyCode: Int): Boolean =
        event.keyCode == keyCode && event.modifiersEx and InputEvent.CTRL_DOWN_MASK != 0

    fun isPlainPrintable(event: KeyEvent, meta: MetaKey): Boolean = KeyTranslator.isPlainPrintable(event, meta)
}