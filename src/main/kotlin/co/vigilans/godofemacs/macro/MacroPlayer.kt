package co.vigilans.godofemacs.macro

import co.vigilans.godofemacs.command.CommandContext
import co.vigilans.godofemacs.command.CommandRegistry
import co.vigilans.godofemacs.command.CommandResult
import co.vigilans.godofemacs.command.CommandRunner
import co.vigilans.godofemacs.command.TextTyper
import co.vigilans.godofemacs.modal.ISearchSession
import co.vigilans.godofemacs.modal.QueryReplaceSession
import co.vigilans.godofemacs.modal.ZapToCharSession
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.PrefixState
import com.intellij.openapi.editor.Editor

internal class MacroPlayer(
    private val session: EmacsSession,
    private val runner: CommandRunner,
    private val registry: CommandRegistry,
) {
    private var playing = false

    fun play(editor: Editor, times: Int): CommandResult {
        val macro = session.lastMacro ?: return CommandResult.Failed("No kbd macro has been defined")
        if (session.recorder.isRecording) return CommandResult.Failed("Can't execute a macro while defining one")
        if (playing) return CommandResult.Failed("Macro is already executing")
        playing = true
        try {
            return session.recorder.withListenerSuppressed {
                repeat(times.coerceIn(1, 9999)) {
                    val before = editor.document.modificationStamp to editor.caretModel.offset
                    for (step in macro) {
                        if (editor.isDisposed || !execute(step, editor)) return@withListenerSuppressed CommandResult.Failed("Keyboard macro terminated")
                    }
                    if ((editor.document.modificationStamp to editor.caretModel.offset) == before) return@withListenerSuppressed CommandResult.Ok
                }
                CommandResult.Ok
            }
        } finally {
            playing = false
        }
    }

    private fun execute(step: MacroStep, editor: Editor): Boolean = when (step) {
        is MacroStep.Command -> registry[step.commandId]?.let {
            runner.run(it, CommandContext(editor, PrefixState(arg = step.arg), session)) == CommandResult.Ok
        } ?: false
        is MacroStep.Insert -> {
            TextTyper.type(editor, step.text)
            true
        }
        is MacroStep.IdeAction -> repeat(step.count.coerceIn(0, 9999)) {
            if (!co.vigilans.godofemacs.command.IdeActionInvoker.invoke(editor, step.actionId)) return false
        }.let { true }
        is MacroStep.ZapToChar -> ZapToCharSession.replay(editor, step.char, step.count)
        is MacroStep.Search -> ISearchSession.replay(editor, step)
        is MacroStep.Replace -> QueryReplaceSession.replay(editor, step)
    }
}