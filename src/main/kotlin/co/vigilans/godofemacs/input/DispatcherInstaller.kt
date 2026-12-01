package co.vigilans.godofemacs.input

import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import java.util.concurrent.atomic.AtomicBoolean

@Service(Service.Level.APP)
internal class DispatcherInstaller : Disposable {
    private val installed = AtomicBoolean()

    fun ensureInstalled() {
        if (!installed.compareAndSet(false, true)) return
        EditorTagger.tagExistingEditors()
        IdeEventQueue.getInstance().addDispatcher(EmacsEventDispatcher(service<co.vigilans.godofemacs.state.EmacsSession>().processor), this)
    }

    override fun dispose() = Unit
}