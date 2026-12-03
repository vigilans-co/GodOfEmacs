package co.vigilans.godofemacs.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.components.service
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import java.awt.Component

class EchoAreaWidgetFactory : StatusBarWidgetFactory {
    override fun getId(): String = EchoAreaWidget.ID
    override fun getDisplayName(): String = "God of Emacs"
    override fun createWidget(project: Project): StatusBarWidget = EchoAreaWidget()
    override fun isAvailable(project: Project): Boolean = true
}

@JvmDefaultWithoutCompatibility
class EchoAreaWidget : StatusBarWidget, StatusBarWidget.TextPresentation {
    override fun ID(): String = ID
    override fun getPresentation(): StatusBarWidget.WidgetPresentation = this
    override fun getText(): String = service<EchoArea>().text
    override fun getAlignment(): Float = Component.LEFT_ALIGNMENT
    override fun getTooltipText(): String = "God of Emacs command feedback"
    override fun install(statusBar: StatusBar) = Unit
    override fun dispose() = Unit

    companion object {
        const val ID = "GodOfEmacs.EchoArea"
    }
}