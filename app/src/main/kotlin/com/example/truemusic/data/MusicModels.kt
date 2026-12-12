package com.example.truemusic.data

data class ServerConfig(
    val url: String = "http://100.83.26.115:4535",
    val fallbackUrl: String = "http://192.168.10.100:4535",
    val username: String = "shreyas",
    val password: String = ""
)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String? = null,
    val artistId: String? = null,
    val coverArt: String?,
    val durationSec: Int,
    val starred: Boolean = false,
    val created: String = ""
)

data class Album(
    val id: String,
    val name: String,
    val artist: String,
    val coverArt: String?,
    val songCount: Int
)

data class Artist(
    val id: String,
    val name: String,
    val albumCount: Int
)

data class Playlist(
    val id: String,
    val name: String,
    val songCount: Int,
    val coverArt: String? = null
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricChoice(
    val name: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val syncedLyrics: String?,
    val plainLyrics: String?
)

data class SyncDevice(
    val deviceId: String,
    val deviceName: String,
    val playing: Boolean,
    val positionSec: Double,
    val trackId: String?,
    val trackTitle: String?,
    val trackArtist: String?,
    val queueIds: List<String>,
    val idx: Int
)

data class TrackInsights(
    val format: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val sizeBytes: Long = 0L,
    val year: Int = 0,
    val genre: String = "",
    val sourceLabel: String = "Local Pi",
    val artistBio: String = "",
    val didYouKnow: List<String> = emptyList(),
    val similarArtists: List<String> = emptyList()
)
