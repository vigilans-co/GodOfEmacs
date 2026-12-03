package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.BUNDLE
import co.vigilans.godofemacs.GodOfEmacsBundle
import co.vigilans.godofemacs.state.Mark
import co.vigilans.godofemacs.text.KillLine
import co.vigilans.godofemacs.text.WordScanner
import com.intellij.openapi.editor.actions.KillRingUtil
import org.jetbrains.annotations.PropertyKey

internal class KillWordCommand(
    override val id: String,
    @PropertyKey(resourceBundle = BUNDLE) private val commandNameKey: String,
    private val backward: Boolean = false,
) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor
        val offset = editor.caretModel.offset
        val text = editor.document.charsSequence
        val start = if (backward) WordScanner.backwardWordStart(text, offset, ctx.count) else offset
        val end = if (backward) offset else WordScanner.forwardWordEnd(text, offset, ctx.count)
        if (start == end) return CommandResult.Ok
        return if (ctx.edit(GodOfEmacsBundle.message(commandNameKey)) { KillRingUtil.cut(editor, start, end) }) CommandResult.Ok
        else CommandResult.Failed("Document is read-only")
    }
}

internal class KillLineCommand : EmacsCommand {
    override val id = "kill-line"

    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor
        val range = KillLine.range(editor.document.charsSequence, editor.caretModel.offset, ctx.arg)
        if (range.start == range.end) return CommandResult.Failed("End of buffer")
        return if (ctx.edit(GodOfEmacsBundle.message("command.kill.line")) { KillRingUtil.cut(editor, range.start, range.end) }) CommandResult.Ok
        else CommandResult.Failed("Document is read-only")
    }
}

internal class KillRegionCommand(
    override val id: String,
    @PropertyKey(resourceBundle = BUNDLE) private val commandNameKey: String,
    private val copy: Boolean = false,
) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor
        if (!editor.selectionModel.hasSelection()) return CommandResult.Failed("The mark is not set now, so there is no region")
        val start = editor.selectionModel.selectionStart
        val end = editor.selectionModel.selectionEnd
        Mark.deactivate(editor)
        if (copy) {
            KillRingUtil.copyToKillRing(editor, start, end, false)
            return CommandResult.Ok
        }
        return if (ctx.edit(GodOfEmacsBundle.message(commandNameKey)) { KillRingUtil.cut(editor, start, end) }) CommandResult.Ok
        else CommandResult.Failed("Document is read-only")
    }
}

internal class YankCommand : EmacsCommand {
    override val id = "yank"
    override fun execute(ctx: CommandContext): CommandResult =
        if (IdeActionInvoker.invoke(ctx.editor, "EditorPaste")) CommandResult.Ok else CommandResult.Failed("Paste action unavailable")
}