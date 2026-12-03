package co.vigilans.godofemacs.state

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.RangeMarker
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseListener
import com.intellij.openapi.editor.event.SelectionEvent
import com.intellij.openapi.editor.event.SelectionListener
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key

internal object Mark {
    private val stateKey = Key.create<MarkState>("GodOfEmacs.mark")

    fun activate(editor: Editor) {
        deactivate(editor)
        val marker = editor.document.createRangeMarker(editor.caretModel.offset, editor.caretModel.offset)
        val lifetime = Disposer.newDisposable("God of Emacs mark")
        val state = MarkState(marker, lifetime)
        editor.putUserData(stateKey, state)

        editor.caretModel.addCaretListener(object : CaretListener {
            override fun caretPositionChanged(event: CaretEvent) = reapplySelection(editor, state)
        }, lifetime)
        editor.selectionModel.addSelectionListener(object : SelectionListener {
            override fun selectionChanged(event: SelectionEvent) = reapplySelection(editor, state)
        }, lifetime)
        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) = deactivate(editor)
        }, lifetime)
        editor.addEditorMouseListener(object : EditorMouseListener {
            override fun mousePressed(event: EditorMouseEvent) = deactivate(editor)
        }, lifetime)
        reapplySelection(editor, state)
    }

    fun deactivate(editor: Editor) {
        val state = editor.getUserData(stateKey)
        editor.putUserData(stateKey, null)
        if (state != null) {
            Disposer.dispose(state.lifetime)
            state.marker.dispose()
        }
        (editor as? EditorEx)?.isStickySelection = false
        editor.selectionModel.removeSelection()
    }

    fun isActive(editor: Editor): Boolean = editor.getUserData(stateKey)?.marker?.isValid == true

    fun selectionVariant(actionId: String): String? {
        val manager = ActionManager.getInstance()
        val selectionActionId = if (actionId.endsWith("WithSelection")) actionId else "${actionId}WithSelection"
        return selectionActionId.takeIf { manager.getAction(it) != null }
    }

    private fun reapplySelection(editor: Editor, state: MarkState) {
        if (editor.isDisposed || editor.getUserData(stateKey) !== state || state.reapplying) return
        if (!state.marker.isValid) {
            deactivate(editor)
            return
        }
        val caret = editor.caretModel.primaryCaret
        val mark = state.marker.startOffset
        val start = minOf(mark, caret.offset)
        val end = maxOf(mark, caret.offset)
        if (caret.hasSelection() && caret.selectionStart == start && caret.selectionEnd == end) return

        state.reapplying = true
        try {
            caret.setSelection(start, end)
        } finally {
            state.reapplying = false
        }
    }

    private class MarkState(val marker: RangeMarker, val lifetime: com.intellij.openapi.Disposable) {
        var reapplying = false
    }
}