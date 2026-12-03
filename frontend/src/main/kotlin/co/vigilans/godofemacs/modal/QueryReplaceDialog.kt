package co.vigilans.godofemacs.modal

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import java.awt.GridLayout
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JTextField

internal class QueryReplaceDialog(project: Project?, initial: String) : DialogWrapper(project) {
    private val findField = JTextField(initial, 28)
    private val replaceField = JTextField("", 28)

    init {
        title = "Query Replace"
        init()
    }

    val replacement: Pair<String, String>?
        get() = if (showAndGet() && findField.text.isNotEmpty()) findField.text to replaceField.text else null

    override fun createCenterPanel(): JComponent = JPanel(GridLayout(2, 2, 8, 8)).apply {
        add(JLabel("Replace"))
        add(findField)
        add(JLabel("With"))
        add(replaceField)
    }

    override fun getPreferredFocusedComponent(): JComponent = replaceField
}