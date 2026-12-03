package co.vigilans.godofemacs.keymap

object DefaultBindings {
    val TIER1 = linkedMapOf(
        "isearch-forward" to listOf("C-s"),
        "set-mark-command" to listOf("C-SPC"),
        "kill-ring-save" to listOf("M-w"),
        "kill-region" to listOf("C-w"),
        "forward-word" to listOf("M-f"),
        "backward-word" to listOf("M-b"),
        "kill-word" to listOf("M-d"),
        "kill-line" to listOf("C-k"),
        "undo" to listOf("C-_", "C-S-<minus>", "C-x u"),
        "capitalize-word" to listOf("M-c"),
        "downcase-word" to listOf("M-l"),
        "upcase-word" to listOf("M-u"),
        "query-replace" to listOf("M-%", "M-S-5"),
        "kmacro-start-macro" to listOf("C-x (", "C-x S-9"),
        "kmacro-end-macro" to listOf("C-x )", "C-x S-0"),
        "kmacro-call-macro" to listOf("C-x e"),
        "yank" to listOf("C-y"),
        "keyboard-quit" to listOf("C-g"),
    )

    val TIER2 = linkedMapOf(
        "forward-char" to listOf("C-f"),
        "backward-char" to listOf("C-b"),
        "next-line" to listOf("C-n"),
        "previous-line" to listOf("C-p"),
        "move-beginning-of-line" to listOf("C-a"),
        "move-end-of-line" to listOf("C-e"),
        "delete-char" to listOf("C-d"),
        "beginning-of-buffer" to listOf("M-<"),
        "end-of-buffer" to listOf("M->"),
        "backward-kill-word" to listOf("M-DEL"),
        "transpose-chars" to listOf("C-t"),
        "transpose-words" to listOf("M-t"),
        "zap-to-char" to listOf("M-z"),
        "fill-paragraph" to listOf("M-q"),
        "list-buffers" to listOf("C-x C-b"),
        "other-window-find-file" to listOf("C-x 4 f", "C-x 4 C-f"),
        "other-window-buffer" to listOf("C-x 4 b"),
    )
}