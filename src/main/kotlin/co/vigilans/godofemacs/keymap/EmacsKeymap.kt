package co.vigilans.godofemacs.keymap

import co.vigilans.godofemacs.command.CommandRegistry
import co.vigilans.godofemacs.input.KeyChord
import co.vigilans.godofemacs.settings.EmacsSettings

class EmacsKeymap private constructor(private val bindings: Map<KeyChord, co.vigilans.godofemacs.command.EmacsCommand>) {
    fun lookup(chord: KeyChord) = bindings[chord]

    companion object {
        fun build(state: EmacsSettings.State, registry: CommandRegistry): EmacsKeymap {
            val chordsByCommand = linkedMapOf<String, List<String>>()
            chordsByCommand.putAll(DefaultBindings.TIER1)
            if (state.extendedBindings) chordsByCommand.putAll(DefaultBindings.TIER2)
            state.bindingOverrides.forEach { (commandId, encoded) ->
                chordsByCommand[commandId] = if (encoded.isBlank()) emptyList() else encoded.split(' ').filter(String::isNotBlank)
            }
            val result = linkedMapOf<KeyChord, co.vigilans.godofemacs.command.EmacsCommand>()
            chordsByCommand.forEach { (id, notations) ->
                val command = registry[id] ?: return@forEach
                notations.forEach { notation -> result[ChordNotation.parse(notation)] = command }
            }
            return EmacsKeymap(result)
        }
    }
}