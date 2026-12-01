package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.GodOfEmacsBundle
import co.vigilans.godofemacs.input.KeyEventHelpers
import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.text.ZapToChar
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actions.KillRingUtil
import java.awt.event.KeyEvent

internal class ZapToCharSession(
    private val session: EmacsSession,
    override val editor: Editor,
    private val count: Int,
) : ModalSession {
    override fun handleKey(event: KeyEvent, meta: MetaKey): ModalResult {
        if (event.id != KeyEvent.KEY_PRESSED) return ModalResult.CONSUMED
        if (KeyEventHelpers.isControl(event, KeyEvent.VK_G) || event.keyCode == KeyEvent.VK_ESCAPE) {
            session.finishModal()
            return ModalResult.CONSUMED
        }
        if (event.keyChar == KeyEvent.CHAR_UNDEFINED || event.isControlDown || event.isAltDown || event.isMetaDown) {
            return ModalResult.CONSUMED
        }
        val start = editor.caretModel.offset
        val end = ZapToChar.endOffset(editor.document.charsSequence, start, event.keyChar, count)
        if (end == null) {
            session.echo.transient("No ${event.keyChar} found")
        } else if (end > start) {
            val project = editor.project
            if (project == null || editor.isViewer || !editor.document.isWritable) {
                session.echo.transient("Document is read-only")
            } else {
                WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.zap.to.char"), null, {
                    KillRingUtil.cut(editor, start, end)
                })
                session.recorder.record(MacroStep.ZapToChar(event.keyChar, count))
            }
        }
        session.finishModal()
        return ModalResult.CONSUMED
    }

    override fun finish() {
        session.echo.clear()
        session.refreshEcho()
    }

    companion object {
        fun replay(editor: Editor, char: Char, count: Int): Boolean {
            val start = editor.caretModel.offset
            val end = ZapToChar.endOffset(editor.document.charsSequence, start, char, count) ?: return false
            val project = editor.project ?: return false
            if (end <= start || editor.isViewer || !editor.document.isWritable) return end == start
            WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.zap.to.char"), null, {
                KillRingUtil.cut(editor, start, end)
            })
            return true
        }
    }
}