package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.GodOfEmacsBundle
import co.vigilans.godofemacs.modal.ZapToCharSession
import co.vigilans.godofemacs.text.Transpose
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.ex.FileEditorManagerEx

internal class TransposeCharsCommand : EmacsCommand {
    override val id = "transpose-chars"

    override fun execute(ctx: CommandContext): CommandResult = transpose(ctx, word = false)
}

internal class TransposeWordsCommand : EmacsCommand {
    override val id = "transpose-words"

    override fun execute(ctx: CommandContext): CommandResult = transpose(ctx, word = true)
}

private fun transpose(ctx: CommandContext, word: Boolean): CommandResult {
    val editor = ctx.editor
    val count = ctx.arg ?: 1
    if (count <= 0) return CommandResult.Ok
    val edit = if (word) {
        Transpose.words(editor.document.text, editor.caretModel.offset, count)
    } else {
        Transpose.characters(editor.document.text, editor.caretModel.offset, count)
    } ?: return CommandResult.Ok
    val commandName = GodOfEmacsBundle.message(if (word) "command.transpose.words" else "command.transpose.chars")
    val oldText = editor.document.text
    var commonPrefix = 0
    while (commonPrefix < oldText.length && commonPrefix < edit.text.length &&
        oldText[commonPrefix] == edit.text[commonPrefix]
    ) commonPrefix++
    var commonSuffix = 0
    while (commonSuffix < oldText.length - commonPrefix && commonSuffix < edit.text.length - commonPrefix &&
        oldText[oldText.lastIndex - commonSuffix] == edit.text[edit.text.lastIndex - commonSuffix]
    ) commonSuffix++
    return if (ctx.edit(commandName) {
            editor.document.replaceString(
                commonPrefix,
                oldText.length - commonSuffix,
                edit.text.substring(commonPrefix, edit.text.length - commonSuffix),
            )
            editor.caretModel.moveToOffset(edit.caretOffset)
        }) CommandResult.Ok else CommandResult.Failed("Document is read-only")
}

internal class ZapToCharCommand(private val session: co.vigilans.godofemacs.state.EmacsSession) : EmacsCommand {
    override val id = "zap-to-char"
    override val recordable = false

    override fun execute(ctx: CommandContext): CommandResult {
        session.modal = ZapToCharSession(session, ctx.editor, ctx.arg ?: 1)
        return CommandResult.Ok
    }
}

internal class OtherWindowCommand(
    override val id: String,
    private val targetActionId: String,
) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val project = ctx.project ?: return CommandResult.Failed("No project is open")
        val windows = FileEditorManagerEx.getInstanceEx(project).windows
        if (windows.size < 2 && !IdeActionInvoker.invoke(ctx.editor, "SplitVertically")) {
            return CommandResult.Failed("Could not split the editor")
        }
        if (!IdeActionInvoker.invoke(ctx.editor, "NextSplitter")) return CommandResult.Failed("Could not switch editor windows")
        val targetEditor = FileEditorManager.getInstance(project).selectedTextEditor ?: ctx.editor
        return if (IdeActionInvoker.invoke(targetEditor, targetActionId)) CommandResult.Ok
        else CommandResult.Failed("IDE action unavailable: $targetActionId")
    }
}