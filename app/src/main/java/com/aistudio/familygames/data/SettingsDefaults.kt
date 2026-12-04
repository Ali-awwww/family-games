package com.aistudio.familygames.data

/**
 * Settings defaults + DataStore key names (SPEC §4.6, §7.3).
 * Pure constants so defaults are unit-testable; SettingsStore persists them.
 *
 * Mute PERSISTS (DataStore), one tap from home, no auto-unmute (F12).
 * Music: NO music in v1 (coordinator decision) — sound effects only,
 * synthesized tones. The music-volume setting is therefore not stored;
 * only the effects volume exists in v1.
 */
object SettingsDefaults {
    const val MUTE_DEFAULT: Boolean = false
    const val EFFECTS_VOLUME_DEFAULT: Float = 0.7f
    const val LEFT_HANDED_DEFAULT: Boolean = false
    const val FONT_SIZE_DEFAULT: String = "medium" // small | medium | large

    const val KEY_MUTE = "v1_mute"
    const val KEY_EFFECTS_VOLUME = "v1_effects_volume"
    const val KEY_LEFT_HANDED = "v1_left_handed"
    const val KEY_FONT_SIZE = "v1_font_size"
    /** One flag per game: has the 3-second how-to overlay been shown? (§4.7) */
    fun keyHowToShown(gameName: String): String = "v1_howto_shown_${gameName.lowercase()}"

    /** Large font increases all UI text by ~15% (§4.6). */
    fun fontScale(fontSize: String): Float = when (fontSize) {
        "small" -> 0.9f
        "large" -> 1.15f
        else -> 1.0f
    }
}
