package co.vigilans.godofemacs.state

import co.vigilans.godofemacs.input.KeyChord

data class PrefixState(val metaPending: Boolean = false, val arg: Int? = null, val keys: List<KeyChord> = emptyList()) {
    val isIdle: Boolean get() = !metaPending && arg == null && keys.isEmpty()
}

const val MAX_PREFIX_ARG = 9999
