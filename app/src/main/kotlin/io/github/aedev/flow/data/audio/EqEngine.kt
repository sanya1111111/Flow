package io.github.aedev.flow.data.audio

import android.media.audiofx.Equalizer

data class EqPreset(
    val id: String,
    val name: String,
    val gainsDb: List<Float>, // 5 standard bands in dB (-12..+12)
)

object BuiltInEqPresets {
    const val FLAT_ID = "builtin:flat"

    val all: List<EqPreset> =
        listOf(
            EqPreset(FLAT_ID, "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
            EqPreset("acoustic", "Acoustic", listOf(2.5f, 1.0f, 0f, 2.0f, 3.0f)),
            EqPreset("bass_boost", "Bass Boost", listOf(8.5f, 4.5f, 0f, -1.0f, 0f)),
            EqPreset("classical", "Classical", listOf(3.0f, -1.5f, 0f, 2.0f, 3.5f)),
            EqPreset("electronic", "Electronic", listOf(7.0f, 2.5f, -1.0f, 3.0f, 5.5f)),
            EqPreset("heavy_metal", "Heavy Metal", listOf(6.0f, 2.0f, -3.0f, 4.0f, 5.0f)),
            EqPreset("hip_hop", "Hip-Hop", listOf(8.0f, 3.0f, -2.0f, 1.5f, 3.0f)),
            EqPreset("jazz", "Jazz", listOf(2.0f, 1.0f, -1.0f, 1.5f, 2.5f)),
            EqPreset("metal", "Metal", listOf(4.0f, 3.0f, 1.0f, 4.0f, 2.0f)),
            EqPreset("pop", "Pop", listOf(3.5f, 1.0f, 0f, 2.5f, 3.5f)),
            EqPreset("rnb", "R&B", listOf(6.0f, 2.0f, -1.5f, 2.0f, 1.5f)),
            EqPreset("rock", "Rock", listOf(5.0f, 3.0f, -2.0f, 3.5f, 5.0f)),
            EqPreset("vocal", "Vocal / Podcast", listOf(-2.0f, 0.5f, 3.5f, 2.5f, 0f)),
        )

    fun byId(id: String): EqPreset = all.firstOrNull { it.id == id } ?: all.first()
}

class EqEngine {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = 0

    fun attach(audioSessionId: Int, enabled: Boolean, presetId: String) {
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            runCatching {
                equalizer = Equalizer(0, audioSessionId)
                attachedSessionId = audioSessionId
            }
        }
        apply(enabled, BuiltInEqPresets.byId(presetId))
    }

    fun apply(enabled: Boolean, preset: EqPreset) {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = enabled
            if (!enabled) return
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (b in 0 until bands) {
                val gainDb = preset.gainsDb.getOrElse(b) { preset.gainsDb.lastOrNull() ?: 0f }
                val targetMb = (gainDb * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(b.toShort(), targetMb)
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = 0
    }
}
