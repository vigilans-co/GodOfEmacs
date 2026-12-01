package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.ui.EchoArea
import com.intellij.openapi.editor.Editor
import java.awt.event.InputEvent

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

    fun runIdeAction(editor: Editor, actionIds: List<String>, count: Int, inputEvent: InputEvent?): Boolean {
        for (actionId in actionIds) {
            val succeeded = session.recorder.withListenerSuppressed {
                var completed = true
                repeat(count.coerceIn(0, 9999)) {
                    if (completed && !IdeActionInvoker.invoke(editor, actionId, inputEvent)) completed = false
                }
                completed
            }
            if (succeeded) {
                session.recorder.record(MacroStep.IdeAction(actionId, count.coerceIn(0, 9999)))
                return true
            }
        }
        return false
    }
}