package co.vigilans.godofemacs.command

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.ide.DataManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actionSystem.TypedAction
import com.intellij.openapi.command.WriteCommandAction

internal fun CommandContext.edit(name: String, action: () -> Unit): Boolean {
    val project = project ?: return false
    if (editor.isViewer || !editor.document.isWritable) return false
    WriteCommandAction.runWriteCommandAction(project, name, null, Runnable(action))
    return true
}

internal object IdeActionInvoker {
    fun invoke(editor: Editor, actionId: String): Boolean {
        val action = ActionManager.getInstance().getAction(actionId) ?: return false
        return ActionManager.getInstance().tryToExecute(
            action,
            null,
            editor.contentComponent,
            ActionPlaces.KEYBOARD_SHORTCUT,
            true,
        ).isDone
    }
}

internal object TextTyper {
    fun type(editor: Editor, text: String) {
        val context = DataManager.getInstance().getDataContext(editor.contentComponent)
        text.forEach { TypedAction.getInstance().actionPerformed(editor, it, context) }
    }
}