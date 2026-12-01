package co.vigilans.godofemacs.command

import co.vigilans.godofemacs.state.EmacsSession
import co.vigilans.godofemacs.state.PrefixState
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
        session.lastMacro = listOf(co.vigilans.godofemacs.macro.MacroStep.Insert("xy"))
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

    private fun key(editor: com.intellij.openapi.editor.Editor, code: Int, char: Char) =
        KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, 0, code, char)
}