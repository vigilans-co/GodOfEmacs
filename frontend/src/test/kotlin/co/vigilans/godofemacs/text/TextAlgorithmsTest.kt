package co.vigilans.godofemacs.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextAlgorithmsTest {
    @Test
    fun wordMotionClampsAndCounts() {
        assertEquals(3, WordScanner.forwardWordEnd("one two", 0))
        assertEquals(7, WordScanner.forwardWordEnd("one two", 0, 2))
        assertEquals(4, WordScanner.backwardWordStart("one two", 7))
        assertEquals(0, WordScanner.backwardWordStart("one two", 7, 2))
        assertEquals(1, WordScanner.forwardWordEnd("é _go!", 0))
    }

    @Test
    fun symbolUnderOrBeforeCaret() {
        assertEquals(WordScanner.symbolAt("foo bar", 1), 0..3)
        assertEquals(WordScanner.symbolAt("foo bar", 3), 0..3)
        assertEquals(WordScanner.symbolAt("foo bar", 4), 4..7)
    }

    @Test
    fun caseConversionPreservesSeparators() {
        assertEquals("FOO BAR", CaseConverter.convert("foo bar", CaseOp.UPCASE))
        assertEquals("foo bar", CaseConverter.convert("FOO BAR", CaseOp.DOWNCASE))
        assertEquals("Foo Bar", CaseConverter.convert("fOO bAR", CaseOp.CAPITALIZE))
    }

    @Test
    fun searchSupportsDirectionAndCase() {
        assertEquals(0, TextSearch.find("Foo foo", "foo", 0, forward = true, ignoreCase = true))
        assertEquals(4, TextSearch.find("Foo foo", "foo", 6, forward = false, ignoreCase = true))
        assertEquals(-1, TextSearch.find("Foo", "foo", 0, forward = true, ignoreCase = false))
    }

    @Test
    fun killLineRanges() {
        assertEquals(OffsetRange(2, 5), KillLine.range("ab  \ncd", 2, null))
        assertEquals(OffsetRange(2, 4), KillLine.range("abXY\ncd", 2, null))
        assertEquals(OffsetRange(0, 2), KillLine.range("abcd\nef", 2, 0))
        assertEquals(OffsetRange(2, 3), KillLine.range("ab\ncd", 2, 1))
    }

    @Test
    fun transposeCharactersAndWords() {
        assertEquals(TextEdit("bac", 2), Transpose.characters("abc", 1))
        assertEquals(TextEdit("acb", 3), Transpose.characters("abc", 3))
        assertEquals(TextEdit("two one three", 7), Transpose.words("one two three", 4))
        assertEquals(null, Transpose.characters("abc", 0))
        assertEquals(null, Transpose.words("one", 3))
    }

    @Test
    fun zapToCharKillsThroughNthCharacterAndFoldsLowercaseTargets() {
        assertEquals(5, ZapToChar.endOffset("aBcdEf", 0, 'e'))
        assertEquals(4, ZapToChar.endOffset("abeEc", 0, 'E'))
        assertEquals(null, ZapToChar.endOffset("abc", 0, 'z'))
    }
}