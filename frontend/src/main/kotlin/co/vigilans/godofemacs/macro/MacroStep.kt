package co.vigilans.godofemacs.macro

sealed interface MacroStep {
    data class Command(val commandId: String, val arg: Int?) : MacroStep
    data class Insert(val text: String) : MacroStep
    data class IdeAction(val actionId: String, val count: Int = 1) : MacroStep
    data class ZapToChar(val char: Char, val count: Int) : MacroStep
    data class Search(val query: String, val forward: Boolean, val steps: Int) : MacroStep
    data class Replace(val from: String, val to: String, val decisions: List<Decision>) : MacroStep
}

enum class Decision { REPLACE, SKIP, REPLACE_ALL, REPLACE_AND_EXIT }