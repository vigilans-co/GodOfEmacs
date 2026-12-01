package co.vigilans.godofemacs

import co.vigilans.godofemacs.settings.EmacsSettings
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent

class ToggleEmacsAction : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val settings = EmacsSettings.getInstance()
        settings.state.enabled = !settings.state.enabled
        if (!settings.state.enabled) EmacsSession.getInstance().abandon()
    }
}