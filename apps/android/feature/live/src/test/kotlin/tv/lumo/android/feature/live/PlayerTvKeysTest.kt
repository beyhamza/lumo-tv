package tv.lumo.android.feature.live

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerTvKeysTest {

    @Test
    fun `the number row and the keypad type the same digits`() {
        assertEquals(0, digitOf(Key.Zero))
        assertEquals(7, digitOf(Key.Seven))
        assertEquals(7, digitOf(Key.NumPad7))
        assertNull(digitOf(Key.DirectionUp))
    }

    @Test
    fun `a number is three digits at most, and complete at three`() {
        val two = dialWith(dialWith("", 1), 2)
        assertEquals("12", two)
        assertFalse(dialComplete(two))
        val three = dialWith(two, 3)
        assertTrue(dialComplete(three))
        assertEquals("123", dialWith(three, 4))
    }

    @Test
    fun `up is the lower number, as in the list on the left`() {
        assertEquals(-1, zapStepOf(Key.DirectionUp))
        assertEquals(1, zapStepOf(Key.DirectionDown))
        assertEquals(1, zapStepOf(Key.ChannelUp))
        assertEquals(-1, zapStepOf(Key.ChannelDown))
        assertNull(zapStepOf(Key.DirectionLeft))
    }
}
