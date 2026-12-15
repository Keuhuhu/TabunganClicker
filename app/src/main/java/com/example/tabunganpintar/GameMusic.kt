package com.example.tabunganpintar

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import java.io.IOException

/** What the background music plays: the game's own song, the special playlist, or the secret song. */
enum class MusicSource { GAME, PLAYLIST, SECRET }

/**
 * Looping background music played with [MediaPlayer] from assets/music/bgm.m4a.
 *
 * The player can switch to the special playlist instead: every song in assets/music/playlist, shuffled
 * and titled by its file name. The secret achievement adds the one song in assets/music/secret. All songs are optional: they are not in Git, and a build without them
 * simply has no music or no playlist.
 *
 * Lifecycle (owned by MainActivity): create in onCreate, [resume] in onResume, [pause] in onStop,
 * [release] in onDestroy. The song and its position survive a recreated Activity (language, theme, rotation).
 * At volume 0 nothing plays and audio focus is left to other apps, so the player can use their own music.
 */
class GameMusic(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var player: MediaPlayer? = null
    private var prepared = false
    private var active = false
    private var hasFocus = false

    /** 0–100, mirrors the saved setting; the settings slider updates both. */
    var volume: Int = GamePreferences.musicVolume(context)
        set(value) {
            field = value.coerceIn(0, 100)
            update()
        }

    /** Playlist file names in this build, minus any that failed to play. */
    private var songs: List<String> = songsIn(PLAYLIST_FOLDER)

    /** The secret song's file name; null when this build has none or it failed to play. */
    private var secretSong: String? = songsIn(SECRET_FOLDER).firstOrNull()

    /** What plays now; the saved choice falls back to the game's own song when its songs are missing. */
    var source: MusicSource = GamePreferences.musicSource(context).takeIf(::isAvailable) ?: MusicSource.GAME
        private set

    /** The playlist or secret song that is on, e.g. "Judul - Artis"; null for the game's own song. */
    val songTitle: String? get() = currentSong()?.substringBeforeLast('.')

    /** Called on the main thread when the song or the source changes. */
    var onSongChange: (() -> Unit)? = null

    init {
        if (source == MusicSource.PLAYLIST && track !in songs) advance()
    }

    /** Whether this build has songs for [wanted]. Whether the secret song is unlocked is up to the caller. */
    fun isAvailable(wanted: MusicSource): Boolean = when (wanted) {
        MusicSource.GAME -> true
        MusicSource.PLAYLIST -> songs.isNotEmpty()
        MusicSource.SECRET -> secretSong != null
    }

    fun play(wanted: MusicSource) {
        if (wanted == source || !isAvailable(wanted)) return
        pausePlayer()
        closePlayer()
        source = wanted
        if (wanted == MusicSource.PLAYLIST && track !in songs) advance()
        update()
        onSongChange?.invoke()
    }

    /** Skips to the next playlist song. */
    fun next() {
        if (source != MusicSource.PLAYLIST) return
        closePlayer()
        advance()
        update()
        onSongChange?.invoke()
    }

    private fun songsIn(folder: String): List<String> = appContext.assets.list(folder).orEmpty()
        .filter { it.substringAfterLast('.').lowercase() in SONG_TYPES }

    private fun currentSong(): String? = when (source) {
        MusicSource.GAME -> null
        MusicSource.PLAYLIST -> track
        MusicSource.SECRET -> secretSong
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                update()
            }
            // A call or a voice message: focus comes back by itself, and so does the music.
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                pausePlayer()
            }
            // Another app took over for good: stay quiet until the player returns or moves the slider.
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                pausePlayer()
            }
        }
    }

    fun resume() {
        active = true
        update()
    }

    fun pause() {
        active = false
        update()
    }

    fun release() {
        onSongChange = null
        pause()
        closePlayer()
    }

    private fun update() {
        if (!active || volume == 0) {
            pausePlayer()
            abandonFocus()
            return
        }
        val current = player ?: open() ?: return
        // Loudness is heard roughly as the square of the amplitude, so low slider steps stay useful.
        val gain = (volume / 100f).let { it * it }
        current.setVolume(gain, gain)
        if (prepared && !current.isPlaying && requestFocus()) current.start()
    }

    /** Opens the current song. Broken songs are skipped; with none left the game's own song returns. */
    private fun open(): MediaPlayer? {
        while (true) {
            val from = source
            val song = currentSong()
            val created = MediaPlayer()
            try {
                created.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                val file = when (from) {
                    MusicSource.GAME -> FILE
                    MusicSource.PLAYLIST -> "$PLAYLIST_FOLDER/$song"
                    MusicSource.SECRET -> "$SECRET_FOLDER/$song"
                }
                appContext.assets.openFd(file).use { created.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            } catch (error: IOException) {
                Log.i(TAG, "Song not available: ${song ?: FILE}", error)
                created.release()
                if (song == null) return null
                dropBroken(song)
                continue
            }
            created.isLooping = from != MusicSource.PLAYLIST
            created.setOnPreparedListener {
                prepared = true
                val position = positions[from] ?: 0
                if (position > 0) it.seekTo(position)
                update()
            }
            created.setOnCompletionListener { next() }
            created.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "Song failed: ${song ?: FILE} $what/$extra")
                closePlayer()
                if (song == null) {
                    abandonFocus()
                } else {
                    dropBroken(song)
                    update()
                }
                true
            }
            player = created
            created.prepareAsync()
            return created
        }
    }

    private fun closePlayer() {
        player?.release()
        player = null
        prepared = false
    }

    private fun dropBroken(song: String) {
        if (source == MusicSource.SECRET) secretSong = null else songs = songs - song
        if (!isAvailable(source)) source = MusicSource.GAME
        else advance()
        onSongChange?.invoke()
    }

    /** Every song plays once before the next shuffle, and a new shuffle never starts with the song just heard. */
    private fun advance() {
        queue = queue.filter { it in songs }
        if (queue.isEmpty()) {
            queue = songs.shuffled()
            if (queue.size > 1 && queue.first() == track) queue = queue.drop(1) + queue.first()
        }
        track = queue.first()
        queue = queue.drop(1)
        positions[MusicSource.PLAYLIST] = 0
    }

    private fun pausePlayer() {
        val current = player ?: return
        if (!prepared || !current.isPlaying) return
        current.pause()
        positions[source] = current.currentPosition
    }

    // The AudioFocusRequest API needs Android 8; these calls work on every version the game supports.
    @Suppress("DEPRECATION")
    private fun requestFocus(): Boolean {
        if (!hasFocus) {
            hasFocus = audioManager.requestAudioFocus(
                focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        return hasFocus
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        // Also after a transient loss, so the system does not hand focus back to a stopped game.
        audioManager.abandonAudioFocus(focusListener)
        hasFocus = false
    }

    private companion object {
        const val TAG = "GameMusic"
        const val FILE = "music/bgm.m4a"
        const val PLAYLIST_FOLDER = "music/playlist"
        const val SECRET_FOLDER = "music/secret"
        /** Types Android packs uncompressed, which MediaPlayer needs to read them from assets. */
        val SONG_TYPES = setOf("m4a", "mp3", "ogg")
        /** Where each source was paused, in milliseconds. */
        val positions = mutableMapOf<MusicSource, Int>()
        var track: String? = null
        var queue: List<String> = emptyList()
    }
}
