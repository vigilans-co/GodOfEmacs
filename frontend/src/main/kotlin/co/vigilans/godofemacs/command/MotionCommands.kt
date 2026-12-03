package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.state.Mark
import co.vigilans.godofemacs.text.WordScanner
import com.intellij.openapi.editor.ScrollType

internal class WordMotionCommand(override val id: String, private val forward: Boolean) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor
        val text = editor.document.charsSequence
        editor.caretModel.runForEachCaret { caret ->
            val target = if (forward) WordScanner.forwardWordEnd(text, caret.offset, ctx.count)
            else WordScanner.backwardWordStart(text, caret.offset, ctx.count)
            caret.moveToOffset(target)
        }
        editor.scrollingModel.scrollToCaret(ScrollType.RELATIVE)
        return CommandResult.Ok
    }
}

internal class DelegatingCommand(
    override val id: String,
    private val actionId: String,
) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val action = if (Mark.isActive(ctx.editor)) Mark.selectionVariant(actionId) ?: actionId else actionId
        repeat(ctx.count) {
            if (!IdeActionInvoker.invoke(ctx.editor, action)) return CommandResult.Failed("IDE action unavailable: $action")
        }
        return CommandResult.Ok
    }
}