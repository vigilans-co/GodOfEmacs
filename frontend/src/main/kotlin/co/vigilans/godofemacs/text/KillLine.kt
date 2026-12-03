package co.vigilans.godofemacs.text

data class OffsetRange(val start: Int, val end: Int)

object KillLine {
    fun range(text: CharSequence, offset: Int, arg: Int?): OffsetRange {
        val caret = offset.coerceIn(0, text.length)
        if (arg == 0) {
            var lineStart = caret
            while (lineStart > 0 && text[lineStart - 1] != '\n') lineStart--
            return OffsetRange(lineStart, caret)
        }

        if (arg != null) {
            var end = caret
            repeat(arg.coerceAtLeast(0)) {
                val nextBreak = (end until text.length).firstOrNull { text[it] == '\n' }
                if (nextBreak != null) end = nextBreak + 1 else end = text.length
            }
            return OffsetRange(caret, end)
        }

        var lineEnd = caret
        while (lineEnd < text.length && text[lineEnd] != '\n') lineEnd++
        val onlyWhitespaceRemains = (caret until lineEnd).all { text[it].isWhitespace() }
        if (onlyWhitespaceRemains && lineEnd < text.length) lineEnd++
        return OffsetRange(caret, lineEnd)
    }
}