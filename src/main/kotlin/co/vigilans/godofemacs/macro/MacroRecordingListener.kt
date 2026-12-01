package co.vigilans.godofemacs.macro

import co.vigilans.godofemacs.input.EditorTagger
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.ex.AnActionListener
import java.awt.event.KeyEvent

internal class MacroRecordingListener : AnActionListener {
    override fun beforeEditorTyping(char: Char, dataContext: DataContext) {
        val session = EmacsSession.getInstance()
        if (!session.recorder.isListening) return
        val editor = CommonDataKeys.EDITOR.getData(dataContext) ?: return
        if (EditorTagger.isEligible(editor)) session.recorder.record(MacroStep.Insert(char.toString()))
    }

    override fun beforeActionPerformed(action: AnAction, event: AnActionEvent) {
        val session = EmacsSession.getInstance()
        if (!session.recorder.isListening || event.inputEvent !is KeyEvent) return
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        if (!EditorTagger.isEligible(editor)) return
        val id = ActionManager.getInstance().getId(action) ?: return
        if (!id.startsWith("GodOfEmacs.")) session.recorder.record(MacroStep.IdeAction(id))
    }
}