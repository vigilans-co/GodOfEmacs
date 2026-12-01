package co.vigilans.godofemacs.text

data class TextEdit(val text: String, val caretOffset: Int)

object Transpose {
    fun characters(text: String, offset: Int, count: Int = 1): TextEdit? {
        var value = text
        var caret = offset.coerceIn(0, text.length)
        for (iteration in 0 until count.coerceAtLeast(0)) {
            val right = if (caret == value.length || value[caret] == '\n') caret - 1 else caret
            val left = right - 1
            if (left < 0) return if (iteration == 0) null else TextEdit(value, caret)
            value = value.substring(0, left) + value[right] + value[left] + value.substring(right + 1)
            caret = if (right == caret) caret + 1 else caret
        }
        return TextEdit(value, caret)
    }

    fun words(text: String, offset: Int, count: Int = 1): TextEdit? {
        var value = text
        var caret = offset.coerceIn(0, text.length)
        for (iteration in 0 until count.coerceAtLeast(0)) {
            val words = wordRanges(value)
            val leftIndex = words.indexOfLast { it.first < caret }
            val rightIndex = leftIndex + 1
            if (leftIndex < 0 || rightIndex >= words.size) return if (iteration == 0) null else TextEdit(value, caret)
            val left = words[leftIndex]
            val right = words[rightIndex]
            val between = value.substring(left.last + 1, right.first)
            val leftWord = value.substring(left.first, left.last + 1)
            val rightWord = value.substring(right.first, right.last + 1)
            value = value.substring(0, left.first) + rightWord + between + leftWord + value.substring(right.last + 1)
            caret = left.first + rightWord.length + between.length + leftWord.length
        }
        return TextEdit(value, caret)
    }

    private fun wordRanges(text: String): List<IntRange> {
        val result = ArrayList<IntRange>()
        var index = 0
        while (index < text.length) {
            while (index < text.length && !WordScanner.isWordChar(text[index])) index++
            if (index == text.length) break
            val start = index
            while (index < text.length && WordScanner.isWordChar(text[index])) index++
            result += start until index
        }
        return result
    }
}