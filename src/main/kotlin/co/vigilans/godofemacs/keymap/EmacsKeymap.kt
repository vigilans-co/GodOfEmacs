package co.vigilans.godofemacs.keymap

import co.vigilans.godofemacs.command.CommandRegistry
import co.vigilans.godofemacs.input.KeyChord
import co.vigilans.godofemacs.settings.EmacsSettings

class EmacsKeymap private constructor(private val bindings: Map<List<KeyChord>, co.vigilans.godofemacs.command.EmacsCommand>) {
    private val prefixes: Set<List<KeyChord>> = bindings.keys.flatMap { keys -> (1 until keys.size).map { keys.subList(0, it) } }.toSet()

    fun lookup(chord: KeyChord) = bindings[listOf(chord)]

    fun lookup(keys: List<KeyChord>) = bindings[keys]

    fun isPrefix(keys: List<KeyChord>) = keys in prefixes

    companion object {
        fun build(state: EmacsSettings.State, registry: CommandRegistry): EmacsKeymap {
            val chordsByCommand = linkedMapOf<String, List<String>>()
            chordsByCommand.putAll(DefaultBindings.TIER1)
            if (state.extendedBindings) chordsByCommand.putAll(DefaultBindings.TIER2)
            state.bindingOverrides.forEach { (commandId, encoded) ->
                chordsByCommand[commandId] = ChordNotation.parseBindings(encoded)
            }
            val result = linkedMapOf<List<KeyChord>, co.vigilans.godofemacs.command.EmacsCommand>()
            chordsByCommand.forEach { (id, notations) ->
                val command = registry[id] ?: return@forEach
                notations.forEach { notation -> result[ChordNotation.parseSequence(notation)] = command }
            }
            return EmacsKeymap(result)
        }
    }
}
