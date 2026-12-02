package co.vigilans.godofemacs.command

import com.intellij.openapi.editor.ex.EditorEx

internal class SetMarkCommand : EmacsCommand {
    override val id = "set-mark-command"
    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor as? EditorEx ?: return CommandResult.Failed("Editor does not support a mark")
        editor.isStickySelection = false
        editor.isStickySelection = true
        ctx.session.echo.show("Mark set")
        return CommandResult.Ok
    }
}

internal class KeyboardQuitCommand : EmacsCommand {
    override val id = "keyboard-quit"
    override val recordable = false

    override fun isApplicable(ctx: CommandContext): Boolean {
        val editor = ctx.editor as? EditorEx
        return !ctx.session.prefix.isIdle || editor?.isStickySelection == true || ctx.editor.selectionModel.hasSelection() || ctx.session.recorder.isRecording
    }

    override fun execute(ctx: CommandContext): CommandResult {
        (ctx.editor as? EditorEx)?.isStickySelection = false
        ctx.editor.selectionModel.removeSelection()
        ctx.session.recorder.abort()
        ctx.session.echo.show("Quit")
        return CommandResult.Ok
    }
}