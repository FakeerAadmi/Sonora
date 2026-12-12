package com.example.truemusic.player

import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    companion object {
        @Volatile
        private var activePlayer: ExoPlayer? = null

        @UnstableApi
        fun applyAudioSettings(ctx: Context) {
            val prefs = ctx.getSharedPreferences("truemusic_prefs", Context.MODE_PRIVATE)
            val skipSilence = prefs.getBoolean("ytm_skip_silence", false)
            val unplugPause = prefs.getBoolean("ytm_unplug_pause", true)
            val gapless = prefs.getBoolean("ytm_gapless", true)
            val normalize = prefs.getBoolean("ytm_normalize", false)
            val focusDuck = prefs.getBoolean("ytm_audio_focus_duck", false)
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
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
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
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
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
