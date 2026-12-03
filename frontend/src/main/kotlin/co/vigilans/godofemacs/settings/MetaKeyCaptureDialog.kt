package co.vigilans.godofemacs.settings

import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.input.MetaKeyValidator
import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.Disposable
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.ui.DialogWrapper
import java.awt.AWTEvent
import java.awt.Component
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent
import javax.swing.JComponent
import javax.swing.Action
import javax.swing.JLabel
import javax.swing.JPanel

internal class MetaKeyCaptureDialog(parent: Component) : DialogWrapper(parent, false) {
    var captured: MetaKey? = null
        private set
    private val prompt = JLabel("Press the key to use as META…")

    init {
        title = "Choose META Key"
        init()
    }

    fun capture(): MetaKey? {
        val lifetime: Disposable = Disposer.newDisposable("God of Emacs META capture")
        val dispatcher = object : IdeEventQueue.NonLockedEventDispatcher {
            override fun dispatch(e: AWTEvent): Boolean {
                if (e !is KeyEvent || KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow !== window) return false
                if (e.id == KeyEvent.KEY_PRESSED) {
                    val candidate = MetaKey(e.keyCode, MetaKeyValidator.normalizedLocation(e))
                    when (val verdict = MetaKeyValidator.validate(candidate)) {
                        MetaKeyValidator.Verdict.Ok -> {
                            captured = candidate
                            close(OK_EXIT_CODE)
                        }
                        is MetaKeyValidator.Verdict.Rejected -> prompt.text = verdict.reason
                    }
                }
                return true
            }
        }
        IdeEventQueue.getInstance().addDispatcher(dispatcher, lifetime)
        return try {
            showAndGet()
            captured
        } finally {
            Disposer.dispose(lifetime)
        }
    }

    override fun createCenterPanel(): JComponent = JPanel().apply { add(prompt) }
    override fun createActions(): Array<Action> = arrayOf(cancelAction)
}