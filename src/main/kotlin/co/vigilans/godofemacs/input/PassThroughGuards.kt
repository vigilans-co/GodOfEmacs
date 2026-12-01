package co.vigilans.godofemacs.input

import com.intellij.codeInsight.lookup.LookupManager
import com.intellij.codeInsight.template.TemplateManager
import com.intellij.openapi.editor.Editor
import java.awt.event.KeyEvent

internal class PassThroughGuards {
    fun mustPassThrough(editor: Editor, event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.VK_ESCAPE) return false
        val project = editor.project ?: return false
        return LookupManager.getActiveLookup(editor) != null || TemplateManager.getInstance(project).getActiveTemplate(editor) != null
    }
}