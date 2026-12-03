package co.vigilans.godofemacs.settings

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.components.SettingsCategory
import java.awt.event.KeyEvent

@Service(Service.Level.APP)
@State(name = "GodOfEmacsSettings", storages = [Storage("godOfEmacs.xml")], category = SettingsCategory.KEYMAP)
class EmacsSettings : SimplePersistentStateComponent<EmacsSettings.State>(State()) {
    class State : BaseState() {
        var enabled by property(true)
        var metaKeyCode by property(KeyEvent.VK_ESCAPE)
        var metaKeyLocation by property(KeyEvent.KEY_LOCATION_UNKNOWN)
        var extendedBindings by property(true)
        var fallbackKeymap by string("emacs")

        var bindingOverrides by map<String, String>()
    }

    companion object {
        fun getInstance(): EmacsSettings = service()
    }
}