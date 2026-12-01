package co.vigilans.godofemacs.macro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MacroRecorderTest {
    @Test
    fun coalescesInsertionsAndRespectsSuppressionAndAbort() {
        val recorder = MacroRecorder()
        recorder.start()
        recorder.record(MacroStep.Insert("a"))
        recorder.record(MacroStep.Insert("b"))
        recorder.withListenerSuppressed { recorder.record(MacroStep.IdeAction("EditorEnter")) }
        recorder.record(MacroStep.Command("forward-word", 2))
        assertEquals(listOf(MacroStep.Insert("ab"), MacroStep.Command("forward-word", 2)), recorder.stop())
        assertFalse(recorder.isRecording)
        recorder.start()
        recorder.record(MacroStep.Insert("discard"))
        recorder.abort()
        assertFalse(recorder.isRecording)
    }

    @Test
    fun emptyRecordingStopsEmpty() {
        val recorder = MacroRecorder()
        recorder.start()
        assertTrue(recorder.stop().isEmpty())
    }
}