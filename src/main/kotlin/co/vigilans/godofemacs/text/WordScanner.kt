package co.vigilans.godofemacs.text

object WordScanner {
    fun isWordChar(c: Char): Boolean = Character.isLetterOrDigit(c)

    fun forwardWordEnd(text: CharSequence, from: Int, count: Int = 1): Int {
        var index = from.coerceIn(0, text.length)
        repeat(count.coerceAtLeast(0)) {
            while (index < text.length && !isWordChar(text[index])) index++
            while (index < text.length && isWordChar(text[index])) index++
        }
        return index
    }

    fun backwardWordStart(text: CharSequence, from: Int, count: Int = 1): Int {
        var index = from.coerceIn(0, text.length)
        repeat(count.coerceAtLeast(0)) {
            while (index > 0 && !isWordChar(text[index - 1])) index--
            while (index > 0 && isWordChar(text[index - 1])) index--
        }
        return index
    }

    /** Returns the Java-identifier symbol containing the caret, or immediately to its left. */
    fun symbolAt(text: CharSequence, offset: Int): IntRange? {
        if (text.isEmpty()) return null
        var index = offset.coerceIn(0, text.lastIndex)
        if (!Character.isJavaIdentifierPart(text[index]) && index > 0 && Character.isJavaIdentifierPart(text[index - 1])) {
            index--
        }
        if (!Character.isJavaIdentifierPart(text[index])) return null
        var start = index
        var end = index
        while (start > 0 && Character.isJavaIdentifierPart(text[start - 1])) start--
        while (end < text.lastIndex && Character.isJavaIdentifierPart(text[end + 1])) end++
        return start..(end + 1)
    }
}