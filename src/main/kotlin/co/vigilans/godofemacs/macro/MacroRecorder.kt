package co.vigilans.godofemacs.macro

class MacroRecorder {
    private var steps: MutableList<MacroStep>? = null
    private var suppressDepth = 0

    val isRecording: Boolean get() = steps != null
    val isListening: Boolean get() = isRecording && suppressDepth == 0

    fun start() {
        steps = mutableListOf()
    }

    fun stop(): List<MacroStep> = steps.orEmpty().toList().also { steps = null }

    fun abort() {
        steps = null
    }

    fun record(step: MacroStep) {
        if (!isListening) return
        val list = steps ?: return
        val previous = list.lastOrNull()
        if (step is MacroStep.Insert && previous is MacroStep.Insert) {
            list[list.lastIndex] = MacroStep.Insert(previous.text + step.text)
        } else {
            list += step
        }
    }

    fun <T> withListenerSuppressed(block: () -> T): T {
        suppressDepth++
        try {
            return block()
        } finally {
            suppressDepth--
        }
    }
}