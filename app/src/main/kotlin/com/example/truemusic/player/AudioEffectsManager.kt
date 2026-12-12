package com.example.truemusic.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer

object AudioEffectsManager {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0

    var bandLevels: List<Int> = listOf(0, 0, 0, 0, 0)
        private set
    var bandFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000)
        private set
    var minLevelMb: Int = -1500
        private set
    var maxLevelMb: Int = 1500
        private set
    var bassStrength: Int = 0
        private set
    var enabled: Boolean = false
        private set
    var normalizeEnabled: Boolean = false
        private set

    fun attach(sessionId: Int) {
        if (sessionId <= 0 || sessionId == attachedSessionId) return
        release()
        attachedSessionId = sessionId
        try {
            val eq = Equalizer(0, sessionId)
            minLevelMb = eq.bandLevelRange[0].toInt()
            maxLevelMb = eq.bandLevelRange[1].toInt()
            val numBands = eq.numberOfBands.toInt().coerceAtMost(5)
            bandFreqsHz = (0 until numBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            bandLevels = (0 until numBands).map { eq.getBandLevel(it.toShort()).toInt() }
            eq.enabled = enabled
            equalizer = eq

            val bb = BassBoost(0, sessionId)
            bb.enabled = enabled && bassStrength > 0
            if (bb.strengthSupported && bassStrength > 0) bb.setStrength(bassStrength.toShort())
            bassBoost = bb

            val le = LoudnessEnhancer(sessionId)
            le.setTargetGain(450)
            le.enabled = normalizeEnabled
            loudness = le
        } catch (_: Exception) {}
    }

    fun setEnabled(on: Boolean) {
        enabled = on
        try {
            equalizer?.enabled = on
            bassBoost?.enabled = on && bassStrength > 0
        } catch (_: Exception) {}
    }

    fun setBandLevel(band: Int, levelMb: Int) {
        val list = bandLevels.toMutableList()
        if (band in list.indices) list[band] = levelMb
        bandLevels = list
        try {
            equalizer?.setBandLevel(band.toShort(), levelMb.coerceIn(minLevelMb, maxLevelMb).toShort())
        } catch (_: Exception) {}
    }

    fun applyPreset(name: String) {
        val target = when (name) {
            "Bass Boost" -> listOf(600, 350, 0, 100, 200)
            "Pop" -> listOf(-100, 250, 400, 250, -100)
            "Rock" -> listOf(450, 250, -100, 300, 450)
            "Vocal" -> listOf(-250, -100, 450, 350, 100)
            "Jazz" -> listOf(300, 150, -150, 200, 350)
            else -> listOf(0, 0, 0, 0, 0)
        }
        setEnabled(name != "Flat" || bassStrength > 0)
        target.forEachIndexed { i, v -> setBandLevel(i, v) }
    }

    fun setBass(strength: Int) {
        bassStrength = strength.coerceIn(0, 1000)
        try {
            bassBoost?.enabled = enabled && bassStrength > 0
            if (bassBoost?.strengthSupported == true) bassBoost?.setStrength(bassStrength.toShort())
        } catch (_: Exception) {}
    }

    fun setNormalize(on: Boolean) {
        normalizeEnabled = on
        try {
            loudness?.setTargetGain(450)
            loudness?.enabled = on
        } catch (_: Exception) {}
    }

    fun release() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { loudness?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        loudness = null
        attachedSessionId = 0
    }
}
