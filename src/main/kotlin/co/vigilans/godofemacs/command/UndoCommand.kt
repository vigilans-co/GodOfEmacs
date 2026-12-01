package co.vigilans.godofemacs.command

import com.intellij.openapi.command.undo.UndoManager
import com.intellij.openapi.fileEditor.impl.text.TextEditorProvider

internal class UndoCommand : EmacsCommand {
    override val id = "undo"

    override fun execute(ctx: CommandContext): CommandResult {
        val project = ctx.project ?: return CommandResult.Failed("No project is open")
        val fileEditor = TextEditorProvider.getInstance().getTextEditor(ctx.editor)
        val manager = UndoManager.getInstance(project)
        var completed = false
        repeat(ctx.count) {
            if (!manager.isUndoAvailable(fileEditor)) return@repeat
            manager.undo(fileEditor)
            completed = true
        }
        return if (completed) CommandResult.Ok else CommandResult.Failed("No further undo information")
    }
}