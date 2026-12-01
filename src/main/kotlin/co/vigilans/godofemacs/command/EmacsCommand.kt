package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.state.PrefixState
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project

interface EmacsCommand {
    val id: String
    val recordable: Boolean get() = true
    fun isApplicable(ctx: CommandContext): Boolean = true
    fun execute(ctx: CommandContext): CommandResult
}

class CommandContext(val editor: Editor, val prefix: PrefixState, val session: EmacsSession) {
    val project: Project? get() = editor.project
    val arg: Int? get() = prefix.arg
    val count: Int get() = prefix.arg ?: 1
}

sealed interface CommandResult {
    data object Ok : CommandResult
    data class Failed(val message: String) : CommandResult
}