package co.vigilans.godofemacs.keymap

import co.vigilans.godofemacs.input.Key
import co.vigilans.godofemacs.input.KeyChord
import co.vigilans.godofemacs.input.KeyTranslator
import co.vigilans.godofemacs.input.MetaKey
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.awt.event.InputEvent
import java.awt.event.KeyEvent

class FallbackKeymapPlatformTest : BasePlatformTestCase() {
    fun testEmacsKeymapResolvesCommonFallbackSequences() {
        myFixture.configureByText("fallback.txt", "<caret>")
        val editor = myFixture.editor
        val ctrlX = KeyChord(Key.Code(KeyEvent.VK_X), ctrl = true)
        assertTrue(FallbackKeymap.actionIds("emacs", listOf(ctrlX),
            metaPending = false,
            metaHeld = false,
            event = key(editor, KeyEvent.VK_F, 'f', InputEvent.CTRL_DOWN_MASK),
            candidates = listOf(KeyChord(Key.Code(KeyEvent.VK_F), ctrl = true))
        ).contains("GotoFile"))
        val metaX = KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_X, 'x')
        assertTrue(FallbackKeymap.actionIds("emacs", emptyList(),
            metaPending = true,
            metaHeld = false,
            event = metaX,
            candidates = KeyTranslator.candidates(metaX, true, MetaKey.DEFAULT)
        ).contains("GotoAction"))
        val o = key(editor, KeyEvent.VK_O, 'o', 0)
        assertTrue(FallbackKeymap.actionIds("emacs", listOf(ctrlX),
            metaPending = false,
            metaHeld = false,
            event = o,
            candidates = listOf(KeyChord(Key.Code(KeyEvent.VK_O)))
        ).contains("NextSplitter"))
        assertTrue(FallbackKeymap.actionIds("none", listOf(ctrlX),
            metaPending = false,
            metaHeld = false,
            event = o,
            candidates = emptyList()
        ).isEmpty())
    }

    private fun key(editor: com.intellij.openapi.editor.Editor, code: Int, char: Char, modifiers: Int) =
        KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, modifiers, code, char)
}