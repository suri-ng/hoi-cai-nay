package com.example.hoicainay.ui.assistant

import android.content.Context
import android.content.SharedPreferences

internal data class SavedGuideProgress(
    val session: GuideSession?,
    val voiceSpeed: VoiceSpeed = VoiceSpeed.NORMAL
)

internal class GuideProgressStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("offline_guidance", Context.MODE_PRIVATE))

    fun load(): SavedGuideProgress? {
        val values = preferences.all
        if ("voice_speed" !in values) return null
        return SavedGuideProgress(
            session = OfflineGuides.resume(values["guide_id"] as? String, values["step_id"] as? String),
            voiceSpeed = VoiceSpeed.entries.firstOrNull { it.name == values["voice_speed"] } ?: VoiceSpeed.NORMAL
        )
    }

    fun save(progress: SavedGuideProgress) {
        preferences.edit()
            .putString("guide_id", progress.session?.guide?.topic?.id)
            .putString("step_id", progress.session?.step?.id)
            .putString("voice_speed", progress.voiceSpeed.name)
            .apply()
    }
}
