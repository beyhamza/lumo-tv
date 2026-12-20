package tv.lumo.android.feature.live

import androidx.compose.ui.input.key.Key

/**
 * The remote's keys on the live player (S19-04), as pure functions so that what
 * a press means can be tested without a television.
 */

/** The digit a key types, or null: the number row and the numeric keypad alike. */
internal fun digitOf(key: Key): Int? = when (key) {
    Key.Zero, Key.NumPad0 -> 0
    Key.One, Key.NumPad1 -> 1
    Key.Two, Key.NumPad2 -> 2
    Key.Three, Key.NumPad3 -> 3
    Key.Four, Key.NumPad4 -> 4
    Key.Five, Key.NumPad5 -> 5
    Key.Six, Key.NumPad6 -> 6
    Key.Seven, Key.NumPad7 -> 7
    Key.Eight, Key.NumPad8 -> 8
    Key.Nine, Key.NumPad9 -> 9
    else -> null
}

/** The number typed so far, with one more digit. Never more than [DIAL_DIGITS]. */
internal fun dialWith(typed: String, digit: Int): String = (typed + digit).take(DIAL_DIGITS)

/** Three digits are a whole number: it is looked for at once, without waiting. */
internal fun dialComplete(typed: String): Boolean = typed.length >= DIAL_DIGITS

/**
 * What ▲ ▼ do: ▲ is the lower number, as in the list ◀ opens on the left —
 * the gesture and the picture say the same thing (the prototype's note).
 */
internal fun zapStepOf(key: Key): Int? = when (key) {
    Key.DirectionUp, Key.ChannelDown -> -1
    Key.DirectionDown, Key.ChannelUp -> 1
    else -> null
}

/** The prototype's: three digits, or a pause of 1,5 s after the last one. */
internal const val DIAL_DIGITS = 3
internal const val DIAL_PAUSE_MILLIS = 1_500L
