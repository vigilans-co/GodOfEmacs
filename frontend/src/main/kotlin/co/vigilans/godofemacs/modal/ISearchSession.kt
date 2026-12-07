package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.input.KeyEventHelpers
import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.text.TextSearch
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ScrollType
import com.intellij.openapi.editor.colors.EditorColors
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import java.awt.event.KeyEvent

internal class ISearchSession(
    private val session: EmacsSession,
    override val editor: Editor,
) : ModalSession {
    private val origin = editor.caretModel.offset
    private var query = ""
    private var forward = true
    private var matchStart: Int? = null
    private var steps = 0
    private var highlighter: RangeHighlighter? = null
    private var finished = false

    init {
        updatePrompt()
    }

    override fun handleKey(event: KeyEvent, meta: MetaKey): ModalResult {
        if (event.id != KeyEvent.KEY_PRESSED) return ModalResult.CONSUMED
        if (KeyEventHelpers.isControl(event, KeyEvent.VK_G)) {
            moveCaret(origin)
            finish(record = false)
            return ModalResult.CONSUMED
        }
        if (KeyEventHelpers.isControl(event, KeyEvent.VK_S)) {
            if (query.isEmpty() && session.lastSearch.isNotEmpty()) query = session.lastSearch
            forward = true
            searchNext(repeat = true)
            return ModalResult.CONSUMED
        }
        if (KeyEventHelpers.isControl(event, KeyEvent.VK_R)) {
            if (query.isEmpty() && session.lastSearch.isNotEmpty()) query = session.lastSearch
            forward = false
            searchNext(repeat = true)
            return ModalResult.CONSUMED
        }
        if (event.keyCode == KeyEvent.VK_BACK_SPACE) {
            if (query.isNotEmpty()) query = query.dropLast(1)
            matchStart = null
            moveCaret(origin)
            steps = 0
            searchNext(repeat = false)
            return ModalResult.CONSUMED
        }
        if (event.keyCode == KeyEvent.VK_ENTER || (!meta.isModifier && meta.matches(event))) {
            finish()
            return ModalResult.CONSUMED
        }
        if (KeyEventHelpers.isPlainPrintable(event, meta)) {
            query += event.keyChar
            steps = 0
            searchNext(repeat = false)
            return ModalResult.CONSUMED
        }
        finish()
        return ModalResult.EXIT_AND_REPROCESS
    }

    private fun searchNext(repeat: Boolean) {
        if (query.isEmpty()) {
            removeHighlight()
            moveCaret(origin)
            updatePrompt()
            return
        }
        val ignoreCase = query.none(Char::isUpperCase)
        val text = editor.document.charsSequence
        val current = matchStart
        var from = when {
            repeat && current != null -> if (forward) current + 1 else current - 1
            current != null -> current
            else -> origin
        }
        var found = TextSearch.find(text, query, from, forward, ignoreCase)
        if (found < 0 && repeat) {
            from = if (forward) 0 else text.length
            found = TextSearch.find(text, query, from, forward, ignoreCase)
        }
        if (found >= 0) {
            matchStart = found
            if (repeat || steps == 0) steps++
            moveCaret(if (forward) found + query.length else found)
            highlight(found, found + query.length)
        } else {
            removeHighlight()
        }
        updatePrompt(failing = found < 0)
    }

    private fun highlight(start: Int, end: Int) {
        removeHighlight()
        if (end <= start) return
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

    private fun moveCaret(offset: Int) {
        editor.caretModel.moveToOffset(offset)
        editor.scrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE)
    }

    private fun updatePrompt(failing: Boolean = false) {
        val direction = if (forward) "" else " backward"
        val prefix = if (failing) "Failing I-search$direction" else "I-search$direction"
        session.echo.show("$prefix: $query")
    }

    override fun finish() = finish(record = true)

    private fun finish(record: Boolean) {
        if (finished) return
        finished = true
        removeHighlight()
        if (record && query.isNotEmpty()) {
            session.lastSearch = query
            session.recorder.record(MacroStep.Search(query, forward, steps.coerceAtLeast(1)))
        }
        session.echo.clear()
        if (session.modal === this) session.modal = null
        session.refreshEcho()
    }

    companion object {
        fun replay(editor: Editor, step: MacroStep.Search): Boolean {
            val ignoreCase = step.query.none(Char::isUpperCase)
            var from = editor.caretModel.offset
            var found = -1
            repeat(step.steps.coerceAtLeast(1)) {
                found = TextSearch.find(editor.document.charsSequence, step.query, from, step.forward, ignoreCase)
                if (found < 0) return false
                from = if (step.forward) found + step.query.length else found - 1
            }
            editor.caretModel.moveToOffset(if (step.forward) found + step.query.length else found)
            editor.scrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE)
            return true
        }
    }
}

internal class ISearchCommand(private val session: EmacsSession) : co.vigilans.godofemacs.command.EmacsCommand {
    override val id = "isearch-forward"
    override val recordable = false
    override fun execute(ctx: co.vigilans.godofemacs.command.CommandContext): co.vigilans.godofemacs.command.CommandResult {
        session.modal = ISearchSession(session, ctx.editor)
        return co.vigilans.godofemacs.command.CommandResult.Ok
    }
}