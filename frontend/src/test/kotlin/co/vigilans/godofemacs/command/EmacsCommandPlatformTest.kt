package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.PrefixState
import co.vigilans.godofemacs.keymap.ChordNotation
import co.vigilans.godofemacs.keymap.EmacsKeymap
import co.vigilans.godofemacs.settings.EmacsSettings
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.Mark
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.awt.event.KeyEvent

class EmacsCommandPlatformTest : BasePlatformTestCase() {
    fun testForwardWordCountAndKillLine() {
        myFixture.configureByText("sample.txt", "foo <caret>bar baz")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val forward = session.commandRegistry["forward-word"]!!
        session.commandRunner.run(forward, CommandContext(editor, PrefixState(arg = 2), session))
        assertEquals(11, editor.caretModel.offset)

        myFixture.configureByText("line.txt", "abc<caret>\nnext")
        val lineEditor = myFixture.editor
        val killLine = session.commandRegistry["kill-line"]!!
        session.commandRunner.run(killLine, CommandContext(lineEditor, PrefixState(), session))
        myFixture.checkResult("abcnext")
    }

    fun testMacroReplaysInsertionsRepeatedly() {
        myFixture.configureByText("macro.txt", "<caret>")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        session.lastMacro = listOf(MacroStep.Insert("xy"))
        assertEquals(CommandResult.Ok, session.macroPlayer.play(editor, 2))
        myFixture.checkResult("xyxy")
        session.lastMacro = null
    }

    fun testMetaNumericArgumentMovesForwardTenWords() {
        myFixture.configureByText("count.txt", "one two three four five six seven eight nine ten eleven")
        val editor = myFixture.editor
        val processor = EmacsSession.getInstance().processor
        processor.resetAll()
        listOf(
            key(editor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(editor, KeyEvent.VK_1, '1'),
            key(editor, KeyEvent.VK_0, '0'),
            key(editor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(editor, KeyEvent.VK_F, 'f'),
        ).forEach { assertTrue(processor.process(it, editor)) }
        assertEquals("one two three four five six seven eight nine ten".length, editor.caretModel.offset)
        processor.resetAll()
    }

    fun testCtrlXSequencesRecordAndCallMacro() {
        myFixture.configureByText("cx.txt", "<caret>")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val processor = session.processor
        processor.resetAll()
        val ctrlX = key(editor, KeyEvent.VK_X, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK)

        assertTrue(processor.process(ctrlX, editor))
        assertTrue(processor.process(key(editor, KeyEvent.VK_9, '(', KeyEvent.SHIFT_DOWN_MASK), editor))
        assertTrue(session.recorder.isRecording)
        assertTrue(processor.process(ctrlX, editor))
        assertTrue(processor.process(key(editor, KeyEvent.VK_0, ')', KeyEvent.SHIFT_DOWN_MASK), editor))
        assertFalse(session.recorder.isRecording)

        session.lastMacro = listOf(MacroStep.Insert("xy"))
        listOf(
            key(editor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(editor, KeyEvent.VK_2, '2'),
            ctrlX,
            key(editor, KeyEvent.VK_E, 'e'),
        ).forEach { assertTrue(processor.process(it, editor)) }
        myFixture.checkResult("xyxy")

        assertTrue(processor.process(ctrlX, editor))
        assertTrue(processor.process(key(editor, KeyEvent.VK_Z, 'z'), editor))
        assertTrue(session.prefix.isIdle)
        myFixture.checkResult("xyxy")

        assertTrue(processor.process(ctrlX, editor))
        assertTrue(processor.process(key(editor, KeyEvent.VK_G, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
        assertTrue(session.prefix.isIdle)
        session.lastMacro = null
        processor.resetAll()
    }

    fun testFallbackSelectAllAndNumericMetaControlWord() {
        myFixture.configureByText("fallback-action.txt", "one two three four")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val processor = session.processor
        processor.resetAll()
        val ctrlX = key(editor, KeyEvent.VK_X, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK)
        session.recorder.start()
        assertTrue(processor.process(ctrlX, editor))
        assertTrue(processor.process(key(editor, KeyEvent.VK_H, 'h'), editor))
        assertTrue(editor.selectionModel.hasSelection())
        assertEquals(listOf(MacroStep.IdeAction("\$SelectAll")), session.recorder.stop())

        editor.selectionModel.removeSelection()
        editor.caretModel.moveToOffset(0)
        listOf(
            key(editor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(editor, KeyEvent.VK_3, '3'),
            key(editor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(editor, KeyEvent.VK_F, 'f', KeyEvent.CTRL_DOWN_MASK),
        ).forEach { assertTrue(processor.process(it, editor)) }
        assertEquals("one two three".length, editor.caretModel.offset)
        processor.resetAll()
    }

    fun testFallbackNoneLeavesUnboundPrefixWithoutExecutingIdeAction() {
        myFixture.configureByText("no-fallback.txt", "unchanged")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val processor = session.processor
        val state = EmacsSettings.getInstance().state
        val previous = state.fallbackKeymap
        try {
            state.fallbackKeymap = "none"
            processor.resetAll()
            assertTrue(processor.process(key(editor, KeyEvent.VK_X, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
            assertTrue(processor.process(key(editor, KeyEvent.VK_F, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
            assertTrue(session.prefix.isIdle)
            myFixture.checkResult("unchanged")
        } finally {
            state.fallbackKeymap = previous
            processor.resetAll()
        }
    }

    fun testMarkSelectionSurvivesCaretMovementWithoutStickySelection() {
        myFixture.configureByText("mark.txt", "ab<caret>cdef")
        val editor = myFixture.editor
        val processor = EmacsSession.getInstance().processor
        processor.resetAll()

        assertTrue(processor.process(key(editor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK), editor))
        (editor as EditorEx).isStickySelection = false
        editor.caretModel.moveToOffset(5)

        assertTrue(editor.selectionModel.hasSelection())
        assertEquals(2, editor.selectionModel.selectionStart)
        assertEquals(5, editor.selectionModel.selectionEnd)
        processor.resetAll()
    }

    fun testMarkExpandsThroughArrowAndEmacsMotionWithoutStickySelection() {
        myFixture.configureByText("mark-right.txt", "ab<caret>cdef")
        val rightEditor = myFixture.editor
        val processor = EmacsSession.getInstance().processor
        processor.resetAll()
        assertTrue(processor.process(key(rightEditor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK), rightEditor))
        (rightEditor as EditorEx).isStickySelection = false
        assertTrue(processor.process(key(rightEditor, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED), rightEditor))
        assertTrue(processor.process(key(rightEditor, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED), rightEditor))
        assertEquals(2, rightEditor.selectionModel.selectionStart)
        assertEquals(4, rightEditor.selectionModel.selectionEnd)

        myFixture.configureByText("mark-emacs-motion.txt", "ab<caret>cdef")
        val motionEditor = myFixture.editor
        assertTrue(processor.process(key(motionEditor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK), motionEditor))
        (motionEditor as EditorEx).isStickySelection = false
        assertTrue(processor.process(key(motionEditor, KeyEvent.VK_F, 'f', KeyEvent.CTRL_DOWN_MASK), motionEditor))
        assertEquals(2, motionEditor.selectionModel.selectionStart)
        assertEquals(3, motionEditor.selectionModel.selectionEnd)

        myFixture.configureByText("mark-left.txt", "ab<caret>cdef")
        val leftEditor = myFixture.editor
        leftEditor.caretModel.moveToOffset(4)
        assertTrue(processor.process(key(leftEditor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK), leftEditor))
        (leftEditor as EditorEx).isStickySelection = false
        assertTrue(processor.process(key(leftEditor, KeyEvent.VK_LEFT, KeyEvent.CHAR_UNDEFINED), leftEditor))
        assertTrue(processor.process(key(leftEditor, KeyEvent.VK_LEFT, KeyEvent.CHAR_UNDEFINED), leftEditor))
        assertEquals(2, leftEditor.selectionModel.selectionStart)
        assertEquals(4, leftEditor.selectionModel.selectionEnd)
        processor.resetAll()
    }

    fun testMarkReappliesSelectionAndDeactivatesOnQuitCopyAndEdit() {
        myFixture.configureByText("mark-lifecycle.txt", "ab<caret>cdef")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val processor = session.processor
        processor.resetAll()
        val setMark = key(editor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK)

        assertTrue(processor.process(setMark, editor))
        (editor as EditorEx).isStickySelection = false
        editor.caretModel.moveToOffset(5)
        editor.selectionModel.removeSelection()
        assertTrue(editor.selectionModel.hasSelection())
        assertEquals(2, editor.selectionModel.selectionStart)
        assertEquals(5, editor.selectionModel.selectionEnd)

        assertTrue(processor.process(key(editor, KeyEvent.VK_G, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
        assertFalse(Mark.isActive(editor))
        assertFalse(editor.selectionModel.hasSelection())

        assertTrue(processor.process(setMark, editor))
        editor.caretModel.moveToOffset(3)
        val copyRegion = session.commandRegistry["kill-ring-save"]!!
        assertEquals(CommandResult.Ok, session.commandRunner.run(copyRegion, CommandContext(editor, PrefixState(), session)))
        assertFalse(Mark.isActive(editor))

        myFixture.configureByText("mark-edit.txt", "ab<caret>cdef")
        val editEditor = myFixture.editor
        assertTrue(processor.process(key(editEditor, KeyEvent.VK_SPACE, ' ', KeyEvent.CTRL_DOWN_MASK), editEditor))
        WriteCommandAction.runWriteCommandAction(project) { editEditor.document.insertString(2, "x") }
        assertFalse(Mark.isActive(editEditor))
        processor.resetAll()
    }

    fun testTransposeZapAndAdditionalBindings() {
        val session = EmacsSession.getInstance()
        val state = EmacsSettings.getInstance().state
        val keymap = EmacsKeymap.build(state, session.commandRegistry)
        assertEquals("undo", keymap.lookup(ChordNotation.parseSequence("C-x u"))?.id)
        assertEquals("other-window-find-file", keymap.lookup(ChordNotation.parseSequence("C-x 4 f"))?.id)
        assertEquals("other-window-find-file", keymap.lookup(ChordNotation.parseSequence("C-x 4 C-f"))?.id)
        assertEquals("other-window-buffer", keymap.lookup(ChordNotation.parseSequence("C-x 4 b"))?.id)
        assertEquals("list-buffers", keymap.lookup(ChordNotation.parseSequence("C-x C-b"))?.id)

        myFixture.configureByText("transpose.txt", "a<caret>bc")
        val editor = myFixture.editor
        val processor = session.processor
        val listenerLifetime = Disposer.newDisposable()
        var transposeEvent: DocumentEvent? = null
        try {
            editor.document.addDocumentListener(object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    transposeEvent = event
                }
            }, listenerLifetime)
            processor.resetAll()
            assertTrue(processor.process(key(editor, KeyEvent.VK_T, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
            myFixture.checkResult("bac")
            assertEquals(0, transposeEvent?.offset)
            assertEquals(2, transposeEvent?.oldFragment?.length)
            assertEquals(2, transposeEvent?.newFragment?.length)
        } finally {
            Disposer.dispose(listenerLifetime)
        }

        myFixture.configureByText("word.txt", "one <caret>two three")
        val wordEditor = myFixture.editor
        listOf(
            key(wordEditor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(wordEditor, KeyEvent.VK_T, 't'),
        ).forEach { assertTrue(processor.process(it, wordEditor)) }
        myFixture.checkResult("two one three")

        myFixture.configureByText("zap.txt", "ab<caret>cdx!")
        val zapEditor = myFixture.editor
        listOf(
            key(zapEditor, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED),
            key(zapEditor, KeyEvent.VK_Z, 'z'),
            key(zapEditor, KeyEvent.VK_X, 'x'),
        ).forEach { assertTrue(processor.process(it, zapEditor)) }
        myFixture.checkResult("ab!")
        processor.resetAll()
    }

    fun testFallbackActionIsRecordedAsOneCountedMacroStep() {
        myFixture.configureByText("macro-action.txt", "<caret>one two three")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        session.recorder.start()
        assertTrue(session.commandRunner.runIdeAction(editor, listOf("EditorRight"), 2, null))
        assertEquals(listOf(MacroStep.IdeAction("EditorRight", 2)), session.recorder.stop())
    }

    private fun key(editor: com.intellij.openapi.editor.Editor, code: Int, char: Char, modifiers: Int = 0) =
        KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, modifiers, code, char)
}