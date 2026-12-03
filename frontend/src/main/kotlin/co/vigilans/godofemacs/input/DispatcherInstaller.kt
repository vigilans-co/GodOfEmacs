package co.vigilans.godofemacs.input

import com.intellij.openapi.components.Service
import java.util.concurrent.atomic.AtomicBoolean

@Service(Service.Level.APP)
internal class DispatcherInstaller {
    private val installed = AtomicBoolean()

    fun ensureInstalled() {
        if (!installed.compareAndSet(false, true)) return
        EditorTagger.tagExistingEditors()
    }
}