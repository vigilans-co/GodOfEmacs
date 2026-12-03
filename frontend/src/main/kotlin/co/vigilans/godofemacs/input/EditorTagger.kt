package co.vigilans.godofemacs.input

import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.Mark
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import java.awt.KeyboardFocusManager
import javax.swing.JComponent

internal class EditorTagger : EditorFactoryListener {
    override fun editorCreated(event: EditorFactoryEvent) = tag(event.editor)

    override fun editorReleased(event: EditorFactoryEvent) {
        Mark.deactivate(event.editor)
        event.editor.contentComponent.putClientProperty(KEY, null)
        EmacsSession.getInstance().editorReleased(event.editor)
    }

    companion object {
        private const val KEY = "GodOfEmacs.editor"

        fun isEligible(editor: Editor): Boolean = editor.editorKind == EditorKind.MAIN_EDITOR && !editor.isOneLineMode

        private fun tag(editor: Editor) {
            if (isEligible(editor)) editor.contentComponent.putClientProperty(KEY, editor)
        }

        fun tagExistingEditors() = EditorFactory.getInstance().allEditors.forEach(::tag)

        fun focusedEditor(): Editor? {
            val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner as? JComponent
            return (owner?.getClientProperty(KEY) as? Editor)?.takeUnless { it.isDisposed }
        }
    }
}