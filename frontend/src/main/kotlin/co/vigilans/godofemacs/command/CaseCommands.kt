package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.BUNDLE
import co.vigilans.godofemacs.GodOfEmacsBundle
import co.vigilans.godofemacs.text.CaseConverter
import co.vigilans.godofemacs.text.CaseOp
import co.vigilans.godofemacs.text.WordScanner
import org.jetbrains.annotations.PropertyKey

internal class CaseCommand(
    override val id: String,
    @PropertyKey(resourceBundle = BUNDLE) private val commandNameKey: String,
    private val operation: CaseOp,
) : EmacsCommand {
    override fun execute(ctx: CommandContext): CommandResult {
        val editor = ctx.editor
        val document = editor.document
        val start = editor.caretModel.offset
        val end = WordScanner.forwardWordEnd(document.charsSequence, start, ctx.count)
        if (start == end) return CommandResult.Ok
        val converted = CaseConverter.convert(document.getText(com.intellij.openapi.util.TextRange(start, end)), operation)
        return if (ctx.edit(GodOfEmacsBundle.message(commandNameKey)) {
                document.replaceString(start, end, converted)
                editor.caretModel.moveToOffset(start + converted.length)
            }) CommandResult.Ok else CommandResult.Failed("Document is read-only")
    }
}