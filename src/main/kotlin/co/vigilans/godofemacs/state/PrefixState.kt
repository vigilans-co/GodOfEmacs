package co.vigilans.godofemacs.state

data class PrefixState(val metaPending: Boolean = false, val arg: Int? = null) {
    val isIdle: Boolean get() = !metaPending && arg == null
}

const val MAX_PREFIX_ARG = 9999