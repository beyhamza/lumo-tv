package tv.lumo.android.core.common.playback

/**
 * How big subtitles are drawn (S21-03), on the television.
 *
 * Here for the reason [TrackPreferences] is: `core:data` stores it, `core:player`
 * draws with it, and neither depends on the other.
 *
 * @property key what is stored. Never the enum's name, so that a rename does not
 *   lose somebody's choice.
 * @property heightShare text height as a share of the picture's, so that a size
 *   looks the same on every panel. [Medium] is what every surface drew before the
 *   setting existed — about 48 px on a 1080p television — and the others keep the
 *   prototype's proportions to it (26 / 34 / 44 / 54, `tv/settings.js`).
 */
enum class SubtitleSize(val key: String, val heightShare: Float) {
    Small("small", 0.0345f),
    Medium("medium", 0.045f),
    Large("large", 0.058f),
    VeryLarge("very_large", 0.0715f),
    ;

    companion object {
        /** [Medium] for a key this version does not know, or none. */
        fun fromKey(key: String?): SubtitleSize = entries.firstOrNull { it.key == key } ?: Medium
    }
}
