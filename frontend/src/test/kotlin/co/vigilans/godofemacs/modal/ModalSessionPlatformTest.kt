package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.macro.Decision
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.testFramework.EditorTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.awt.event.KeyEvent

class ModalSessionPlatformTest : BasePlatformTestCase() {
    fun testISearchFindsThenAcceptsTheMatch() {
        myFixture.configureByText("search.txt", "before target after")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        val search = ISearchSession(session, editor)
        session.modal = search
        "target".forEach { char ->
            search.handleKey(keyEvent(char), MetaKey.DEFAULT)
        }
        assertEquals(13, editor.caretModel.offset)
        search.finish()
        assertEquals("target", session.lastSearch)
        session.modal = null
    }

    fun testISearchScrollsToOffscreenMatch() {
        myFixture.configureByText("search-offscreen.txt", longText())
        val editor = myFixture.editor
        EditorTestUtil.setEditorVisibleSize(editor, 80, 20)
        val search = ISearchSession(EmacsSession.getInstance(), editor)
        "target".forEach { char -> search.handleKey(keyEvent(char), MetaKey.DEFAULT) }

        assertTrue(editor.scrollingModel.visibleArea.contains(editor.visualPositionToXY(editor.caretModel.visualPosition)))
        search.finish()
    }

    fun testQueryReplaceScrollsToOffscreenMatch() {
        myFixture.configureByText("replace-offscreen.txt", longText())
        val editor = myFixture.editor
        EditorTestUtil.setEditorVisibleSize(editor, 80, 20)
        val replace = QueryReplaceSession(EmacsSession.getInstance(), editor, "target", "changed", 0)

        assertTrue(editor.scrollingModel.visibleArea.contains(editor.visualPositionToXY(editor.caretModel.visualPosition)))
        replace.finish()
    }

    fun testQueryReplaceReplacesAndRecordsDecision() {
        myFixture.configureByText("replace.txt", "foo foo")
        val editor = myFixture.editor
        val session = EmacsSession.getInstance()
        session.recorder.start()
        val replace = QueryReplaceSession(session, editor, "foo", "bar", 0)
        session.modal = replace
        val yes = KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_Y, 'y')
        replace.handleKey(yes, MetaKey.DEFAULT)
        replace.finish()
        myFixture.checkResult("bar foo")
        assertEquals(listOf(MacroStep.Replace("foo", "bar", listOf(Decision.REPLACE))), session.recorder.stop())
    }

    private fun keyEvent(char: Char) = KeyEvent(
        myFixture.editor.contentComponent,
        KeyEvent.KEY_PRESSED,
        0L,
        0,
        KeyEvent.getExtendedKeyCodeForChar(char.code),
        char,
    )

    private fun longText(target: String = "target", targetLine: Int = 480): String =
        (0..500).joinToString("\n") { line -> if (line == targetLine) target else "line $line" }
}