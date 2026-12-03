package co.vigilans.godofemacs.input

sealed interface Key {
    data class Code(val vk: Int) : Key
    data class Symbol(val ch: Char) : Key
}

data class KeyChord(
    val key: Key,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val shift: Boolean = false,
)