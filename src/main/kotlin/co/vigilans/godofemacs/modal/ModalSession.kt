package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.input.MetaKey
import com.intellij.openapi.editor.Editor
import java.awt.event.KeyEvent

enum class ModalResult { CONSUMED, EXIT_AND_REPROCESS }

interface ModalSession {
    val editor: Editor
    fun handleKey(event: KeyEvent, meta: MetaKey): ModalResult
    fun finish()
}