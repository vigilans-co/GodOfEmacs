package co.vigilans.godofemacs.modal

import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.macro.Decision
import co.vigilans.godofemacs.macro.MacroStep
import co.vigilans.godofemacs.state.EmacsSession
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
}