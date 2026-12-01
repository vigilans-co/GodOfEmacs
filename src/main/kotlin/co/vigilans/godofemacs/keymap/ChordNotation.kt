package co.vigilans.godofemacs.keymap

import co.vigilans.godofemacs.input.Key
import co.vigilans.godofemacs.input.KeyChord
import java.awt.event.KeyEvent

object ChordNotation {
    private val namedCodes = mapOf(
        "minus" to KeyEvent.VK_MINUS,
        "backspace" to KeyEvent.VK_BACK_SPACE,
        "delete" to KeyEvent.VK_DELETE,
        "return" to KeyEvent.VK_ENTER,
        "tab" to KeyEvent.VK_TAB,
        "escape" to KeyEvent.VK_ESCAPE,
        "space" to KeyEvent.VK_SPACE,
        "left" to KeyEvent.VK_LEFT,
        "right" to KeyEvent.VK_RIGHT,
        "up" to KeyEvent.VK_UP,
        "down" to KeyEvent.VK_DOWN,
        "home" to KeyEvent.VK_HOME,
        "end" to KeyEvent.VK_END,
        "prior" to KeyEvent.VK_PAGE_UP,
        "next" to KeyEvent.VK_PAGE_DOWN,
        "insert" to KeyEvent.VK_INSERT,
    )

    private val prefixTokens = setOf("C-x", "C-x 4")

    fun parseSequence(notation: String): List<KeyChord> {
        val chords = notation.trim().split(Regex("\\s+")).map(::parse)
        require((0 until chords.lastIndex).all { index -> formatSequence(chords.take(index + 1)) in prefixTokens }) {
            "Unsupported key sequence prefix: $notation"
        }
        return chords
    }

    fun formatSequence(chords: List<KeyChord>): String = chords.joinToString(" ", transform = ::format)

    /** Splits a space-separated binding list, keeping prefix keys such as `C-x` with the key that follows them. */
    fun parseBindings(encoded: String): List<String> {
        val result = ArrayList<String>()
        var pending = ""
        encoded.split(Regex("\\s+")).filter(String::isNotBlank).forEach { token ->
            val sequence = if (pending.isEmpty()) token else "$pending $token"
            if (sequence in prefixTokens) pending = sequence
            else {
                result += sequence
                pending = ""
            }
        }
        require(pending.isEmpty()) { "Incomplete key sequence: $pending" }
        return result
    }

    fun parse(notation: String): KeyChord {
        require(notation.isNotBlank()) { "Chord cannot be blank" }
        var rest = notation
        var ctrl = false
        var meta = false
        var shift = false
        while (rest.startsWith("C-") || rest.startsWith("M-") || rest.startsWith("S-")) {
            when (rest.substring(0, 2)) {
                "C-" -> { require(!ctrl); ctrl = true }
                "M-" -> { require(!meta); meta = true }
                "S-" -> { require(!shift); shift = true }
            }
            rest = rest.substring(2)
        }

        val key = when {
            rest == "SPC" -> Key.Code(KeyEvent.VK_SPACE)
            rest == "RET" -> Key.Code(KeyEvent.VK_ENTER)
            rest == "TAB" -> Key.Code(KeyEvent.VK_TAB)
            rest == "DEL" -> Key.Code(KeyEvent.VK_BACK_SPACE)
            rest == "ESC" -> Key.Code(KeyEvent.VK_ESCAPE)
            rest.matches(Regex("[a-z]")) -> Key.Code(KeyEvent.VK_A + rest[0].code - 'a'.code)
            rest.matches(Regex("[0-9]")) -> Key.Code(KeyEvent.VK_0 + rest[0].code - '0'.code)
            rest.matches(Regex("<f([1-9]|1[0-9]|2[0-4])>")) -> {
                val number = rest.substring(2, rest.length - 1).toInt()
                Key.Code(KeyEvent.VK_F1 + number - 1)
            }
            rest.startsWith("<") && rest.endsWith(">") -> {
                val name = rest.substring(1, rest.length - 1)
                Key.Code(namedCodes[name] ?: throw IllegalArgumentException("Unknown key name: $name"))
            }
            rest.length == 1 && rest[0].code in 0x21..0x7e -> {
                require(!shift) { "S- is only valid for key-code chords" }
                Key.Symbol(rest[0])
            }
            else -> throw IllegalArgumentException("Invalid chord: $notation")
        }
        return KeyChord(key, ctrl, meta, shift)
    }

    fun format(chord: KeyChord): String = buildString {
        if (chord.ctrl) append("C-")
        if (chord.meta) append("M-")
        if (chord.shift) append("S-")
        when (val key = chord.key) {
            is Key.Symbol -> append(key.ch)
            is Key.Code -> append(formatCode(key.vk))
        }
    }

    private fun formatCode(code: Int): String = when (code) {
        KeyEvent.VK_SPACE -> "SPC"
        KeyEvent.VK_ENTER -> "RET"
        KeyEvent.VK_TAB -> "TAB"
        KeyEvent.VK_BACK_SPACE -> "DEL"
        KeyEvent.VK_ESCAPE -> "ESC"
        in KeyEvent.VK_A..KeyEvent.VK_Z -> (('a'.code + code - KeyEvent.VK_A).toChar()).toString()
        in KeyEvent.VK_0..KeyEvent.VK_9 -> (('0'.code + code - KeyEvent.VK_0).toChar()).toString()
        in KeyEvent.VK_F1..KeyEvent.VK_F24 -> "<f${code - KeyEvent.VK_F1 + 1}>"
        else -> namedCodes.entries.firstOrNull { it.value == code }?.key?.let { "<$it>" }
            ?: throw IllegalArgumentException("Unsupported key code: $code")
    }
}