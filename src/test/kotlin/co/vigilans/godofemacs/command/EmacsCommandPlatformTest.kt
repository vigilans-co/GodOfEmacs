package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.PrefixState
import co.vigilans.godofemacs.keymap.ChordNotation
import co.vigilans.godofemacs.keymap.EmacsKeymap
import co.vigilans.godofemacs.settings.EmacsSettings
import co.vigilans.godofemacs.macro.MacroStep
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
        processor.resetAll()
        assertTrue(processor.process(key(editor, KeyEvent.VK_T, KeyEvent.CHAR_UNDEFINED, KeyEvent.CTRL_DOWN_MASK), editor))
        myFixture.checkResult("bac")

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