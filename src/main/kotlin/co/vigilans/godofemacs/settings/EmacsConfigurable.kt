package co.vigilans.godofemacs.settings

import co.vigilans.godofemacs.input.MetaKey
import co.vigilans.godofemacs.input.MetaKeyValidator
import co.vigilans.godofemacs.keymap.DefaultBindings
import co.vigilans.godofemacs.state.EmacsSession
import com.intellij.openapi.options.Configurable
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTable
import javax.swing.table.DefaultTableModel

class EmacsConfigurable : Configurable {
    private var panel: JPanel? = null
    private lateinit var enabled: JCheckBox
    private lateinit var extended: JCheckBox
    private lateinit var fallback: JComboBox<String>
    private lateinit var metaName: JLabel
    private lateinit var tableModel: DefaultTableModel
    private var metaKey: MetaKey = MetaKey.DEFAULT
    private var bindingOverrides = mutableMapOf<String, String>()

    override fun getDisplayName(): String = "God of Emacs"

    override fun createComponent(): JComponent {
        val state = EmacsSettings.getInstance().state
        enabled = JCheckBox("Enable Emacs key handling in editors")
        extended = JCheckBox("Enable extended Emacs bindings (cursor, transpose, zap, fill, and window commands)")
        fallback = JComboBox(arrayOf("Emacs", "Active IDE keymap", "None"))
        metaKey = MetaKey(state.metaKeyCode, state.metaKeyLocation)
        metaName = JLabel(MetaKeyValidator.displayName(metaKey))
        val change = JButton("Change…").apply {
            addActionListener {
                MetaKeyCaptureDialog(panel ?: return@addActionListener).capture()?.let {
                    metaKey = it
                    metaName.text = MetaKeyValidator.displayName(it)
                }
            }
        }
        val resetMeta = JButton("Reset to Default (Escape)").apply {
            addActionListener {
                metaKey = MetaKey.DEFAULT
                metaName.text = MetaKeyValidator.displayName(metaKey)
            }
        }
        val resetBindings = JButton("Reset All Bindings").apply {
            addActionListener {
                bindingOverrides.clear()
                refreshBindingRows()
            }
        }
        tableModel = DefaultTableModel(arrayOf("Command", "Keys"), 0)
        val root = JPanel(BorderLayout(0, 8))
        val controls = JPanel().apply {
            layout = javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS)
            add(enabled)
            add(extended)
            add(JLabel("META key (Escape and other ordinary keys are prefixes; Alt/Option/Cmd act as modifiers)"))
            add(JPanel(FlowLayout(FlowLayout.LEFT)).apply { add(metaName); add(change); add(resetMeta) })
            add(JLabel("Fallback keymap for unbound keys"))
            add(fallback)
            add(JLabel("Key bindings (defaults; custom overrides reset below)"))
        }
        root.add(controls, BorderLayout.NORTH)
        root.add(JScrollPane(JTable(tableModel).apply { isEnabled = false }), BorderLayout.CENTER)
        root.add(JPanel(FlowLayout(FlowLayout.LEFT)).apply { add(resetBindings) }, BorderLayout.SOUTH)
        panel = root
        reset()
        return root
    }

    override fun isModified(): Boolean {
        val state = EmacsSettings.getInstance().state
        return enabled.isSelected != state.enabled || extended.isSelected != state.extendedBindings ||
            metaKey.keyCode != state.metaKeyCode || metaKey.location != state.metaKeyLocation ||
            fallback.selectedItem != fallbackLabel(state.fallbackKeymap) || bindingOverrides != state.bindingOverrides
    }

    override fun apply() {
        val settings = EmacsSettings.getInstance()
        val state = settings.state
        val wasEnabled = state.enabled
        val metaChanged = state.metaKeyCode != metaKey.keyCode || state.metaKeyLocation != metaKey.location
        state.enabled = enabled.isSelected
        state.extendedBindings = extended.isSelected
        state.metaKeyCode = metaKey.keyCode
        state.metaKeyLocation = metaKey.location
        state.fallbackKeymap = fallbackValue(fallback.selectedItem as? String)
        state.bindingOverrides.clear()
        state.bindingOverrides.putAll(bindingOverrides)
        if (!state.enabled || metaChanged || wasEnabled != state.enabled) EmacsSession.getInstance().abandon()
    }

    override fun reset() {
        val state = EmacsSettings.getInstance().state
        enabled.isSelected = state.enabled
        extended.isSelected = state.extendedBindings
        metaKey = MetaKey(state.metaKeyCode, state.metaKeyLocation)
        bindingOverrides = state.bindingOverrides.toMutableMap()
        metaName.text = MetaKeyValidator.displayName(metaKey)
        fallback.selectedItem = fallbackLabel(state.fallbackKeymap)
        refreshBindingRows()
    }

    override fun disposeUIResources() {
        panel = null
    }

    private fun refreshBindingRows() {
        if (!::tableModel.isInitialized) return
        tableModel.rowCount = 0
        (DefaultBindings.TIER1 + DefaultBindings.TIER2).forEach { (command, defaults) ->
            val keys = bindingOverrides[command]?.let { if (it.isBlank()) "(unbound)" else it } ?: defaults.joinToString(", ")
            tableModel.addRow(arrayOf(command, keys))
        }
    }

    private fun fallbackLabel(value: String?): String = when (value) {
        "active" -> "Active IDE keymap"
        "none" -> "None"
        else -> "Emacs"
    }

    private fun fallbackValue(label: String?): String = when (label) {
        "Active IDE keymap" -> "active"
        "None" -> "none"
        else -> "emacs"
    }
}