package co.vigilans.godofemacs.input

import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import java.awt.AWTEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent

internal class EmacsEventDispatcher : IdeEventQueue.EventDispatcher {
    private val processor: KeyProcessor by lazy { service<EmacsSession>().processor }
    override fun dispatch(e: AWTEvent): Boolean {
        try {
            if (e is MouseEvent) {
                if (e.id == MouseEvent.MOUSE_PRESSED) processor.onMousePressed()
                return false
            }
            if (e !is KeyEvent) return false
            if (e.id == KeyEvent.KEY_TYPED) return processor.process(e, null)
            if (!co.vigilans.godofemacs.settings.EmacsSettings.getInstance().state.enabled) return false
            return processor.process(e, EditorTagger.focusedEditor())
        } catch (cancelled: ProcessCanceledException) {
            throw cancelled
        } catch (failure: Throwable) {
            LOG.error(failure)
            processor.resetAll()
            return false
        }
    }

    companion object {
        private val LOG = logger<EmacsEventDispatcher>()
    }
}