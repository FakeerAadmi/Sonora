package com.example.truemusic.player

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import java.nio.ByteBuffer

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    companion object {
        @Volatile
        private var activePlayer: ExoPlayer? = null
        @Volatile
        var monoAudioEnabled: Boolean = false
        @Volatile
        var stereoBalanceVal: Float = 0f

        @UnstableApi
        fun applyAudioSettings(ctx: Context) {
            val prefs = ctx.getSharedPreferences("truemusic_prefs", Context.MODE_PRIVATE)
            val skipSilence = prefs.getBoolean("ytm_skip_silence", false)
            val unplugPause = prefs.getBoolean("ytm_unplug_pause", true)
            val gapless = prefs.getBoolean("ytm_gapless", true)
            val normalize = prefs.getBoolean("ytm_normalize", false)
            val focusDuck = prefs.getBoolean("ytm_audio_focus_duck", false)
            monoAudioEnabled = prefs.getBoolean("ytm_mono_audio", false)
            stereoBalanceVal = prefs.getFloat("ytm_stereo_balance", 0f)
            AudioEffectsManager.setNormalize(normalize)
            activePlayer?.let { p ->
                p.skipSilenceEnabled = skipSilence
                p.setHandleAudioBecomingNoisy(unplugPause)
                p.pauseAtEndOfMediaItems = !gapless
                p.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(if (focusDuck) C.AUDIO_CONTENT_TYPE_SPEECH else C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    !focusDuck
                )
            }
        }
    }

    @UnstableApi
    private class BalanceMonoAudioProcessor : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
                inputAudioFormat
            } else {
                AudioProcessor.AudioFormat.NOT_SET
            }
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val mono = monoAudioEnabled
            val bal = stereoBalanceVal.coerceIn(-1f, 1f)
            val pos = inputBuffer.position()
            val lim = inputBuffer.limit()
            val out = replaceOutputBuffer(lim - pos)
            if (!mono && kotlin.math.abs(bal) < 0.02f) {
                out.put(inputBuffer)
                out.flip()
                return
            }
            val leftGain = if (bal > 0f) 1f - bal else 1f
            val rightGain = if (bal < 0f) 1f + bal else 1f
            while (inputBuffer.remaining() >= 4) {
                val l = inputBuffer.short.toInt()
                val r = inputBuffer.short.toInt()
                val outL: Int
                val outR: Int
                if (mono) {
                    val m = (l + r) / 2
                    outL = (m * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outR = (m * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                } else {
                    outL = (l * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outR = (r * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                }
                out.putShort(outL.toShort())
                out.putShort(outR.toShort())
            }
            out.flip()
        }
    }

    private val btResumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val prefs = getSharedPreferences("truemusic_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("ytm_bt_resume", false)) return
            val shouldResume = when (intent?.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> true
                AudioManager.ACTION_HEADSET_PLUG -> intent.getIntExtra("state", 0) == 1
                else -> false
            }
            if (shouldResume) {
                activePlayer?.let { p -> if (p.mediaItemCount > 0 && !p.isPlaying) p.play() }
            }
        }
    }

    @UnstableApi
    override fun onCreate() {
        super.onCreate()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(BalanceMonoAudioProcessor()))
                    .build()
            }
        }
        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        activePlayer = player
        applyAudioSettings(this)
        AudioEffectsManager.attach(player.audioSessionId)
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioEffectsManager.attach(audioSessionId)
            }
        })
        mediaSession = MediaSession.Builder(this, player).build()
        registerReceiver(
            btResumeReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(AudioManager.ACTION_HEADSET_PLUG)
            }
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(btResumeReceiver) }
        activePlayer = null
        AudioEffectsManager.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
