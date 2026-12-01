package co.vigilans.godofemacs.ui

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.wm.WindowManager
import co.vigilans.godofemacs.state.EmacsSession

@Service(Service.Level.APP)
class EchoArea {
    @Volatile
    var text: String = ""
        private set

    fun show(message: String) {
        text = message
        refresh()
    }

    fun transient(message: String) = show(message)

    fun clear() = show("")

    fun clearTransient() {
        val session = EmacsSession.getInstance()
        if (session.recorder.isRecording || !session.prefix.isIdle || session.modal != null) return
        clear()
    }

    private fun refresh() {
        ProjectManager.getInstance().openProjects.forEach { project ->
            WindowManager.getInstance().getStatusBar(project)?.updateWidget(EchoAreaWidget.ID)
        }
    }

    companion object {
        fun getInstance(): EchoArea = service()
    }
}