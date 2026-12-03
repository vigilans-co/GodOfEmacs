package co.vigilans.godofemacs.input

import co.vigilans.godofemacs.settings.EmacsSettings
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.awt.event.InputEvent
import java.awt.event.KeyEvent

class AltEnterReproPlatformTest : BasePlatformTestCase() {
    fun testLeftAltEnterPassesThroughWhenLeftAltIsMeta() {
        assertAltEnterPassesThrough(KeyEvent.KEY_LOCATION_LEFT)
    }

    fun testLeftAltEnterPassesThroughWhenRightAltIsMeta() {
        assertAltEnterPassesThrough(KeyEvent.KEY_LOCATION_RIGHT)
    }

    fun testIdleEnterPassesThroughWithEscapeAsMeta() {
        withSettings(KeyEvent.VK_ESCAPE, KeyEvent.KEY_LOCATION_UNKNOWN) { editor, processor ->
            val enter = key(editor, KeyEvent.VK_ENTER, '\n', 0)
            assertFalse(processor.process(enter, editor))
            assertEquals("abc", editor.document.text)
        }
    }

    private fun assertAltEnterPassesThrough(metaLocation: Int) {
        withSettings(KeyEvent.VK_ALT, metaLocation) { editor, processor ->
            val altDown = key(editor, KeyEvent.VK_ALT, KeyEvent.CHAR_UNDEFINED, InputEvent.ALT_DOWN_MASK, KeyEvent.KEY_LOCATION_LEFT)
            assertFalse(processor.process(altDown, editor))
            val altEnter = key(editor, KeyEvent.VK_ENTER, '\n', InputEvent.ALT_DOWN_MASK)
            assertFalse(processor.process(altEnter, editor))
            assertEquals("abc", editor.document.text)
        }
    }

    private fun withSettings(metaKeyCode: Int, metaLocation: Int, action: (com.intellij.openapi.editor.Editor, KeyProcessor) -> Unit) {
        val state = EmacsSettings.getInstance().state
        val oldMetaKeyCode = state.metaKeyCode
        val oldMetaKeyLocation = state.metaKeyLocation
        val oldFallbackKeymap = state.fallbackKeymap
        try {
            myFixture.configureByText("alt-enter.txt", "ab<caret>c")
            state.metaKeyCode = metaKeyCode
            state.metaKeyLocation = metaLocation
            state.fallbackKeymap = "emacs"
            val processor = EmacsSession.getInstance().processor
            processor.resetAll()
            action(myFixture.editor, processor)
        } finally {
            state.metaKeyCode = oldMetaKeyCode
            state.metaKeyLocation = oldMetaKeyLocation
            state.fallbackKeymap = oldFallbackKeymap
            EmacsSession.getInstance().processor.resetAll()
        }
    }

    private fun key(editor: com.intellij.openapi.editor.Editor, code: Int, char: Char, modifiers: Int, location: Int = KeyEvent.KEY_LOCATION_STANDARD) =
        KeyEvent(editor.contentComponent, KeyEvent.KEY_PRESSED, 0L, modifiers, code, char, location)
}
