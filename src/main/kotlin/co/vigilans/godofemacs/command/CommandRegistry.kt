package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.modal.ISearchCommand
import co.vigilans.godofemacs.modal.QueryReplaceCommand
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.text.CaseOp

class CommandRegistry(session: EmacsSession) {
    private val commands: Map<String, EmacsCommand> = listOf(
        ISearchCommand(session),
        QueryReplaceCommand(session),
        SetMarkCommand(),
        KillRegionCommand("kill-region", "command.kill.region"),
        KillRegionCommand("kill-ring-save", "command.kill.region", copy = true),
        WordMotionCommand("forward-word", forward = true),
        WordMotionCommand("backward-word", forward = false),
        KillWordCommand("kill-word", "command.kill.word"),
        KillWordCommand("backward-kill-word", "command.backward.kill.word", backward = true),
        KillLineCommand(),
        CaseCommand("capitalize-word", "command.capitalize.word", CaseOp.CAPITALIZE),
        CaseCommand("downcase-word", "command.downcase.word", CaseOp.DOWNCASE),
        CaseCommand("upcase-word", "command.upcase.word", CaseOp.UPCASE),
        UndoCommand(),
        MacroStartCommand(),
        MacroEndCommand(),
        MacroCallCommand(),
        KeyboardQuitCommand(),
        YankCommand(),
        DelegatingCommand("forward-char", "EditorRight"),
        DelegatingCommand("backward-char", "EditorLeft"),
        DelegatingCommand("next-line", "EditorDown"),
        DelegatingCommand("previous-line", "EditorUp"),
        DelegatingCommand("move-beginning-of-line", "EditorLineStart"),
        DelegatingCommand("move-end-of-line", "EditorLineEnd"),
        DelegatingCommand("delete-char", "EditorDelete"),
        DelegatingCommand("beginning-of-buffer", "EditorTextStart"),
        DelegatingCommand("end-of-buffer", "EditorTextEnd"),
        TransposeCharsCommand(),
        TransposeWordsCommand(),
        ZapToCharCommand(session),
        DelegatingCommand("fill-paragraph", "FillParagraph"),
        DelegatingCommand("list-buffers", "RecentFiles"),
        OtherWindowCommand("other-window-find-file", "GotoFile"),
        OtherWindowCommand("other-window-buffer", "RecentFiles"),
    ).associateBy(EmacsCommand::id)

    operator fun get(id: String): EmacsCommand? = commands[id]
}