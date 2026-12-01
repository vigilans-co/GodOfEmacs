package co.vigilans.godofemacs.text

enum class CaseOp { UPCASE, DOWNCASE, CAPITALIZE }

object CaseConverter {
    fun convert(segment: CharSequence, op: CaseOp): String = when (op) {
        CaseOp.UPCASE -> segment.toString().uppercase()
        CaseOp.DOWNCASE -> segment.toString().lowercase()
        CaseOp.CAPITALIZE -> {
            val result = StringBuilder(segment.length)
            var inWord = false
            for (char in segment) {
                if (!WordScanner.isWordChar(char)) {
                    result.append(char)
                    inWord = false
                } else {
                    result.append(if (inWord) char.lowercaseChar() else char.titlecaseChar())
                    inWord = true
                }
            }
            result.toString()
        }
    }
}