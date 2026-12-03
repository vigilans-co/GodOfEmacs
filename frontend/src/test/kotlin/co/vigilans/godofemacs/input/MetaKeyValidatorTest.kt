package co.vigilans.godofemacs.input

import java.awt.event.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaKeyValidatorTest {
    @Test
    fun allowsEscapeAndModifierButRejectsTypingKeys() {
        assertEquals(MetaKeyValidator.Verdict.Ok, MetaKeyValidator.validate(MetaKey.DEFAULT))
        assertEquals(MetaKeyValidator.Verdict.Ok, MetaKeyValidator.validate(MetaKey(KeyEvent.VK_ALT, KeyEvent.KEY_LOCATION_LEFT)))
        assertTrue(MetaKeyValidator.validate(MetaKey(KeyEvent.VK_A, KeyEvent.KEY_LOCATION_UNKNOWN)) is MetaKeyValidator.Verdict.Rejected)
    }
}