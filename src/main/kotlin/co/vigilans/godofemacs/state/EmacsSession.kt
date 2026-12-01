package co.vigilans.godofemacs.state

import co.vigilans.godofemacs.input.KeyProcessor
import co.vigilans.godofemacs.command.CommandRegistry
import co.vigilans.godofemacs.command.CommandRunner
import co.vigilans.godofemacs.keymap.ChordNotation
import co.vigilans.godofemacs.macro.MacroPlayer
import co.vigilans.godofemacs.macro.MacroRecorder
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.modal.ModalSession
import co.vigilans.godofemacs.ui.EchoArea
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor

@Service(Service.Level.APP)
class EmacsSession {
    val recorder = MacroRecorder()
    var prefix: PrefixState = PrefixState()
        set(value) {
            field = value
            updateEcho()
        }
    var modal: ModalSession? = null
    var lastMacro: List<MacroStep>? = null
    var lastSearch: String = ""
    val echo: EchoArea get() = EchoArea.getInstance()
    val commandRegistry: CommandRegistry by lazy { CommandRegistry(this) }
    internal val commandRunner: CommandRunner by lazy { CommandRunner(this, echo) }
    internal val macroPlayer: MacroPlayer by lazy { MacroPlayer(this, commandRunner, commandRegistry) }
    internal val processor: KeyProcessor by lazy { KeyProcessor(this) }

    fun resetPrefix() {
        prefix = PrefixState()
    }

    fun finishModal() {
        val active = modal ?: return
        modal = null
        active.finish()
    }

    fun abandon() {
        resetPrefix()
        finishModal()
    }

    fun editorReleased(editor: Editor) {
        if (modal?.editor === editor) finishModal()
    }

    private fun updateEcho() {
        val keysText = if (prefix.keys.isEmpty()) "" else "${ChordNotation.formatSequence(prefix.keys)}-"
        val prefixText = when {
            prefix.arg != null && prefix.metaPending -> "Arg: ${prefix.arg} ESC-"
            prefix.arg != null && keysText.isNotEmpty() -> "Arg: ${prefix.arg} $keysText"
            prefix.arg != null -> "Arg: ${prefix.arg}"
            prefix.metaPending -> "ESC-"
            else -> keysText
        }
        val recording = if (recorder.isRecording) "Defining kbd macro…" else ""
        service<EchoArea>().show(listOf(recording, prefixText).filter(String::isNotEmpty).joinToString("  "))
    }

    fun refreshEcho() = updateEcho()

    companion object {
        fun getInstance(): EmacsSession = service()
    }
}