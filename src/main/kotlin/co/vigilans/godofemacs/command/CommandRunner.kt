package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.ui.EchoArea
import com.intellij.openapi.editor.Editor

internal class CommandRunner(private val session: EmacsSession, private val echo: EchoArea) {
    fun run(command: EmacsCommand, context: CommandContext): CommandResult {
        val result = session.recorder.withListenerSuppressed { command.execute(context) }
        when (result) {
            is CommandResult.Failed -> echo.transient(result.message)
            CommandResult.Ok -> if (command.recordable) session.recorder.record(MacroStep.Command(command.id, context.arg))
        }
        return result
    }

    fun selfInsert(editor: Editor, char: Char, count: Int) {
        val text = char.toString().repeat(count.coerceIn(0, 9999))
        TextTyper.type(editor, text)
        session.recorder.record(MacroStep.Insert(text))
    }
}