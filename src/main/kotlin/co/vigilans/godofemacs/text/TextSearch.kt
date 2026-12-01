package co.vigilans.godofemacs.text

object TextSearch {
    fun find(text: CharSequence, query: String, from: Int, forward: Boolean, ignoreCase: Boolean): Int {
        if (query.isEmpty()) return -1
        val start = from.coerceIn(0, text.length)
        if (forward) {
            val lastStart = text.length - query.length
            if (start > lastStart) return -1
            for (candidate in start..lastStart) {
                if (matchesAt(text, query, candidate, ignoreCase)) return candidate
            }
        } else {
            val lastStart = minOf(start, text.length - query.length)
            if (lastStart < 0) return -1
            for (candidate in lastStart downTo 0) {
                if (matchesAt(text, query, candidate, ignoreCase)) return candidate
            }
        }
        return -1
    }

    private fun matchesAt(text: CharSequence, query: String, start: Int, ignoreCase: Boolean): Boolean {
        for (index in query.indices) {
            val left = text[start + index]
            val right = query[index]
            if (if (ignoreCase) !left.equals(right, ignoreCase = true) else left != right) return false
        }
        return true
    }
}