package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.GodOfEmacsBundle
import co.vigilans.godofemacs.input.KeyEventHelpers
import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.macro.Decision
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.Mark
import co.vigilans.godofemacs.text.TextSearch
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.editor.colors.EditorColors
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.editor.ex.EditorEx
import java.awt.event.KeyEvent

internal class QueryReplaceSession(
    private val session: EmacsSession,
    override val editor: Editor,
    private val from: String,
    private val to: String,
    startOffset: Int,
) : ModalSession {
    private var position = startOffset
    private var match: Int? = null
    private var count = 0
    private val decisions = mutableListOf<Decision>()
    private val groupId = "GodOfEmacs.QueryReplace.${System.identityHashCode(this)}"
    private var highlighter: RangeHighlighter? = null
    private var finished = false

    init {
        session.modal = this
        Mark.deactivate(editor)
        (editor as? EditorEx)?.isStickySelection = false
        advance()
    }

    override fun handleKey(event: KeyEvent, meta: MetaKey): ModalResult {
        if (event.id != KeyEvent.KEY_PRESSED) return ModalResult.CONSUMED
        val current = match ?: return ModalResult.CONSUMED
        if (event.keyCode == KeyEvent.VK_ESCAPE || event.keyCode == KeyEvent.VK_ENTER || KeyEventHelpers.isControl(event, KeyEvent.VK_G) || (!meta.isModifier && meta.matches(event))) {
            finish()
            return ModalResult.CONSUMED
        }
        when {
            event.keyChar.lowercaseChar() == 'y' || event.keyCode == KeyEvent.VK_SPACE -> replace(current, Decision.REPLACE)
            event.keyChar.lowercaseChar() == 'n' || event.keyCode == KeyEvent.VK_BACK_SPACE || event.keyCode == KeyEvent.VK_DELETE -> {
                decisions += Decision.SKIP
                position = current + from.length
                advance()
            }
            event.keyChar == '!' -> replaceAll(current)
            event.keyChar == '.' -> {
                replace(current, Decision.REPLACE_AND_EXIT)
                finish()
            }
            event.keyChar.lowercaseChar() == 'q' -> finish()
            else -> showPrompt()
        }
        return ModalResult.CONSUMED
    }

    private fun replace(start: Int, decision: Decision) {
        if (!write { editor.document.replaceString(start, start + from.length, to) }) return
        decisions += decision
        count++
        position = start + to.length
        if (decision != Decision.REPLACE_AND_EXIT) advance()
    }

    private fun replaceAll(start: Int) {
        decisions += Decision.REPLACE_ALL
        val document = editor.document
        val project = editor.project ?: return
        WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.query.replace"), groupId, {
                var next = start
                while (true) {
                    val found = TextSearch.find(document.charsSequence, from, next, forward = true, ignoreCase = false)
                    if (found < 0) break
                    document.replaceString(found, found + from.length, to)
                    count++
                    next = found + to.length
                }
            })
        finish()
    }

    private fun write(action: () -> Unit): Boolean {
        val project = editor.project ?: return false
        if (!editor.document.isWritable || editor.isViewer) return false
        WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.query.replace"), groupId, Runnable(action))
        return true
    }

    private fun advance() {
        val found = TextSearch.find(editor.document.charsSequence, from, position, forward = true, ignoreCase = false)
        match = found.takeIf { it >= 0 }
        if (found >= 0) {
            editor.caretModel.moveToOffset(found + from.length)
            editor.scrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE)
            highlight(found, found + from.length)
            showPrompt()
        } else {
            finish()
            session.echo.show("Replaced $count occurrences")
        }
    }

    private fun highlight(start: Int, end: Int) {
        removeHighlight()
        highlighter = editor.markupModel.addRangeHighlighter(
            EditorColors.SEARCH_RESULT_ATTRIBUTES,
            start,
            end,
            HighlighterLayer.LAST + 1,
            HighlighterTargetArea.EXACT_RANGE,
        )
    }

    private fun removeHighlight() {
        highlighter?.let(editor.markupModel::removeHighlighter)
        highlighter = null
    }

    private fun showPrompt() = session.echo.show("Query replacing $from with $to: (y, n, !, ., q)")

    override fun finish() {
        if (finished) return
        finished = true
        removeHighlight()
        if (decisions.isNotEmpty()) session.recorder.record(MacroStep.Replace(from, to, decisions.toList()))
        if (session.modal === this) session.modal = null
        session.echo.clear()
        session.refreshEcho()
    }

    companion object {
        fun replay(editor: Editor, step: MacroStep.Replace): Boolean {
            var pos = editor.caretModel.offset
            var matchedAny = false
            for (decision in step.decisions) {
                val found = TextSearch.find(editor.document.charsSequence, step.from, pos,
                    forward = true,
                    ignoreCase = false
                )
                if (found < 0) return decision == Decision.REPLACE_ALL || matchedAny
                val end = found + step.from.length
                if (decision == Decision.REPLACE || decision == Decision.REPLACE_AND_EXIT || decision == Decision.REPLACE_ALL) {
                    val project = editor.project ?: return false
                    WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.query.replace"), null, {
                        editor.document.replaceString(found, end, step.to)
                    })
                    matchedAny = true
                    pos = found + step.to.length
                } else {
                    pos = end
                }
                if (decision == Decision.REPLACE_ALL) {
                    while (true) {
                        val next = TextSearch.find(editor.document.charsSequence, step.from, pos,
                            forward = true,
                            ignoreCase = false
                        )
                        if (next < 0) break
                        val project = editor.project ?: return false
                        WriteCommandAction.runWriteCommandAction(project, GodOfEmacsBundle.message("command.query.replace"), null, {
                            editor.document.replaceString(next, next + step.from.length, step.to)
                        })
                        pos = next + step.to.length
                    }
                    return true
                }
            }
            return matchedAny
        }
    }
}

internal class QueryReplaceCommand(private val session: EmacsSession) : co.vigilans.godofemacs.command.EmacsCommand {
    override val id = "query-replace"
    override val recordable = false
    override fun execute(ctx: co.vigilans.godofemacs.command.CommandContext): co.vigilans.godofemacs.command.CommandResult {
        val editor = ctx.editor
        val hasSelection = editor.selectionModel.hasSelection() && !editor.selectionModel.selectedText.orEmpty().contains('\n')
        val selected = if (hasSelection) editor.selectionModel.selectedText.orEmpty() else null
        val symbolRange = if (selected == null) co.vigilans.godofemacs.text.WordScanner.symbolAt(editor.document.charsSequence, editor.caretModel.offset) else null
        val initial = selected ?: symbolRange?.let { editor.document.getText(com.intellij.openapi.util.TextRange(it.first, it.last)) }.orEmpty()
        val answer = QueryReplaceDialog(ctx.project, initial).replacement ?: return co.vigilans.godofemacs.command.CommandResult.Ok
        val start = when {
            selected != null -> editor.selectionModel.selectionStart
            symbolRange != null && answer.first == initial -> symbolRange.first
            else -> editor.caretModel.offset
        }
        QueryReplaceSession(session, editor, answer.first, answer.second, start)
        return co.vigilans.godofemacs.command.CommandResult.Ok
    }
}