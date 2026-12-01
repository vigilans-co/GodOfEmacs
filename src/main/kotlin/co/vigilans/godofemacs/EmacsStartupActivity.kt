package co.vigilans.godofemacs

import co.vigilans.godofemacs.input.DispatcherInstaller
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity

internal class EmacsStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        service<DispatcherInstaller>().ensureInstalled()
    }
}