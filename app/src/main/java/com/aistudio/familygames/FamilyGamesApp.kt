package com.aistudio.familygames

import android.app.Application
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.data.RecordsStore
import com.aistudio.familygames.data.SettingsStore

/**
 * Application class: owns the DataStore-backed stores and the sound engine.
 * The mute state is read before any sound is first played (SPEC §7.3).
 */
class FamilyGamesApp : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var recordsStore: RecordsStore
        private set
    val soundEngine = SoundEngine()

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        recordsStore = RecordsStore(this)
    }
}
