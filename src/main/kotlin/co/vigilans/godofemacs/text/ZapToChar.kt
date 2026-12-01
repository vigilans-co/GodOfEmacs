package co.vigilans.godofemacs.text

object ZapToChar {
    fun endOffset(text: CharSequence, from: Int, target: Char, count: Int = 1): Int? {
        val ignoreCase = target.isLowerCase()
        var index = from.coerceIn(0, text.length)
        repeat(count.coerceAtLeast(0)) {
            var found = index
            while (found < text.length && !matches(text[found], target, ignoreCase)) found++
            if (found == text.length) return null
            index = found + 1
        }
        return index
    }

    private fun matches(candidate: Char, target: Char, ignoreCase: Boolean): Boolean =
        if (ignoreCase) candidate.equals(target, ignoreCase = true) else candidate == target
}