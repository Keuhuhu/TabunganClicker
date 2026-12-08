package com.example.tabunganpintar

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** The game's short sound effects. */
enum class Sfx(val priority: Int) {
    TAP(0), COMBO(2), BUY(1), UPGRADE(2), REEL_STOP(1), WIN(2), LOSE(2), MILESTONE(3),
    CRANK(1), HEARTBEAT(2), CHARGE(2), TIER_UP(2), POP(1), STAR(2), EPIC(3), LEGENDARY(3), EVOLVE(3)
}

/**
 * Chiptune sound effects played with [SoundPool].
 *
 * There are no audio files in the project: every effect is synthesized from square, triangle and
 * noise waves by [SfxSynth], written once as a WAV file in the cache folder, then loaded into
 * SoundPool. Loading is asynchronous: synthesis runs on [Dispatchers.IO], and an effect only plays
 * after SoundPool reports it loaded.
 *
 * Lifecycle (owned by MainActivity): create in onCreate, [pause] in onStop, [resume] in onStart,
 * [release] in onDestroy. Nothing plays when [enabled] is false (the saved "Suara game" setting).
 *
 * Rapid taps do not pile up: a tap within [TAP_GAP_MS] of the previous one is skipped, and a new tap
 * stops the previous tap's stream, so at most one tap sound plays at a time.
 */
class GameSounds(context: Context) {
    private val appContext = context.applicationContext
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val sampleIds = IntArray(Sfx.entries.size)
    private val loadedSamples = HashSet<Int>()
    private var released = false
    private var lastTapAt = 0L
    private var lastTapStream = 0

    /** Mirrors the saved setting; the settings switch updates both. */
    var enabled: Boolean = GamePreferences.soundEnabled(context)

    init {
        // Called on the main thread, the thread that created the pool.
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSamples.add(sampleId)
        }
    }

    /** Synthesizes missing WAV files off the main thread, then queues them in SoundPool. */
    fun load(scope: CoroutineScope) {
        scope.launch {
            val files = withContext(Dispatchers.IO) {
                val folder = File(appContext.cacheDir, "sfx").apply { mkdirs() }
                Sfx.entries.associateWith { sfx ->
                    File(folder, "v${SfxSynth.VERSION}_${sfx.name.lowercase()}.wav").also { file ->
                        if (!file.exists() || file.length() == 0L) SfxSynth.writeWav(file, SfxSynth.render(sfx))
                    }
                }
            }
            if (released) return@launch
            files.forEach { (sfx, file) -> sampleIds[sfx.ordinal] = pool.load(file.path, 1) }
        }
    }

    /** Plays [sfx] at [rate] (0.5–2.0, 1 = normal pitch) if sound is on and the effect has loaded. */
    fun play(sfx: Sfx, rate: Float = 1f, volume: Float = 1f) {
        if (!enabled || released) return
        val sample = sampleIds[sfx.ordinal]
        if (sample == 0 || sample !in loadedSamples) return
        if (sfx == Sfx.TAP) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTapAt < TAP_GAP_MS) return
            lastTapAt = now
            if (lastTapStream != 0) pool.stop(lastTapStream)
        }
        val stream = pool.play(sample, volume, volume, sfx.priority, 0, rate.coerceIn(0.5f, 2f))
        if (sfx == Sfx.TAP) lastTapStream = stream
    }

    fun pause() {
        if (!released) pool.autoPause()
    }

    fun resume() {
        if (!released) pool.autoResume()
    }

    fun release() {
        if (released) return
        released = true
        loadedSamples.clear()
        pool.release()
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val TAP_GAP_MS = 45L
    }
}

/** Tiny chiptune synthesizer: notes of square, triangle or noise waves rendered to 16-bit mono PCM. */
internal object SfxSynth {
    /** Bump when a sound changes so cached WAV files are written again. */
    const val VERSION = 2
    private const val SAMPLE_RATE = 22_050

    private enum class Wave { SQUARE, PULSE, TRIANGLE, NOISE, REST }

    /** One note: pitch slides from [startHz] to [endHz] over [millis] while the volume decays. */
    private class Note(
        val startHz: Float,
        val endHz: Float,
        val millis: Int,
        val wave: Wave = Wave.SQUARE,
        val volume: Float = 0.45f,
        val decay: Float = 1.2f
    )

    private fun tone(hz: Float, millis: Int, wave: Wave = Wave.SQUARE, volume: Float = 0.45f, decay: Float = 1.2f) =
        Note(hz, hz, millis, wave, volume, decay)

    private fun rest(millis: Int) = Note(0f, 0f, millis, Wave.REST, 0f)

    // Note frequencies (Hz).
    private const val G4 = 392f
    private const val C5 = 523.25f
    private const val E5 = 659.25f
    private const val G5 = 783.99f
    private const val B5 = 987.77f
    private const val C6 = 1046.5f
    private const val E6 = 1318.51f
    private const val G6 = 1567.98f
    private const val C7 = 2093f
    private const val E7 = 2637f

    private fun notes(sfx: Sfx): List<Note> = when (sfx) {
        // A quick upward blip; its pitch rises with the combo through SoundPool's rate.
        Sfx.TAP -> listOf(Note(700f, 1050f, 45, Wave.PULSE, 0.4f, 2f))
        // Classic two-note coin.
        Sfx.BUY -> listOf(tone(B5, 55, decay = 0.3f), tone(E6, 190, decay = 1.6f))
        Sfx.UPGRADE -> listOf(tone(C5, 60), tone(E5, 60), tone(G5, 60), tone(C6, 260, Wave.PULSE, decay = 1.8f))
        Sfx.COMBO -> listOf(tone(E6, 40, Wave.PULSE), tone(G6, 40, Wave.PULSE), tone(C7, 40, Wave.PULSE), tone(E7, 160, Wave.PULSE, decay = 2f))
        Sfx.REEL_STOP -> listOf(Note(220f, 90f, 80, Wave.TRIANGLE, 0.8f, 1.5f))
        Sfx.WIN -> listOf(tone(C6, 75), tone(E6, 75), tone(G6, 75), tone(C7, 300, decay = 1.8f))
        // Gacha. The knob: a clunk and its ratchet.
        Sfx.CRANK -> buildList {
            add(Note(180f, 80f, 45, Wave.TRIANGLE, 0.8f, 1.2f))
            repeat(4) {
                add(tone(1200f, 12, Wave.PULSE, 0.25f, 3f))
                add(rest(24))
            }
        }
        // Lub-dub; it climbs through SoundPool's rate as the capsule gets closer to opening.
        Sfx.HEARTBEAT -> listOf(Note(120f, 55f, 90, Wave.TRIANGLE, 0.95f, 1.1f), rest(60), Note(100f, 45f, 120, Wave.TRIANGLE, 0.8f, 1.3f))
        // A long climb that makes you hold your breath.
        Sfx.CHARGE -> List(18) { i -> tone(220f * 2f.pow(i / 7f), 50, Wave.PULSE, 0.12f + i * 0.014f, 0.3f) }
        Sfx.TIER_UP -> listOf(tone(G5, 45, Wave.PULSE), tone(C6, 45, Wave.PULSE), tone(G6, 260, Wave.PULSE, decay = 1.8f))
        Sfx.POP -> listOf(Note(0f, 0f, 30, Wave.NOISE, 0.45f, 1.5f), Note(500f, 1500f, 70, Wave.SQUARE, 0.4f, 1.4f))
        Sfx.STAR -> listOf(tone(E6, 35, Wave.PULSE, 0.4f), tone(B5 * 2f, 170, Wave.PULSE, 0.4f, 2f))
        Sfx.EPIC -> buildList {
            listOf(C6, E6, G6, C7, E6, G6, C7, E7).forEach { add(tone(it, 55, Wave.PULSE, decay = 0.6f)) }
            repeat(4) {
                add(tone(C7, 45, volume = 0.4f, decay = 0.5f))
                add(tone(E7, 45, volume = 0.4f, decay = 0.5f))
            }
            add(tone(C7, 480, decay = 2f))
        }
        // Boom, then a full fanfare with a bell roll at the end.
        Sfx.LEGENDARY -> buildList {
            add(Note(0f, 0f, 130, Wave.NOISE, 0.6f, 1.2f))
            listOf(G5 to 110, G5 to 55, G5 to 55, C6 to 220, G5 to 110, C6 to 110, E6 to 330).forEach { (hz, ms) -> add(tone(hz, ms, decay = 0.7f)) }
            listOf(C6, E6, G6, C7).forEach { add(tone(it, 70, Wave.PULSE, decay = 0.5f)) }
            repeat(8) {
                add(tone(E7, 40, Wave.PULSE, 0.4f, 0.5f))
                add(tone(C7, 40, Wave.PULSE, 0.4f, 0.5f))
            }
            add(tone(C7, 700, Wave.PULSE, decay = 1.8f))
        }
        // Two voices climbing past each other until the human form appears.
        Sfx.EVOLVE -> buildList {
            for (i in 0 until 14) {
                add(tone(C5 * 2f.pow(i / 12f), 55, Wave.TRIANGLE, 0.6f, 0.4f))
                add(tone(G5 * 2f.pow(i / 12f), 55, Wave.PULSE, 0.3f, 0.4f))
            }
        }
        // "Wah wah wah": three falling notes.
        Sfx.LOSE -> listOf(
            Note(G4, G4 * 0.95f, 170, Wave.SQUARE, 0.35f, 0.8f),
            Note(G4 * 0.84f, G4 * 0.8f, 170, Wave.SQUARE, 0.35f, 0.8f),
            Note(C5 * 0.5f, C5 * 0.42f, 380, Wave.SQUARE, 0.35f, 1.4f)
        )
        Sfx.MILESTONE -> listOf(tone(G5, 90), tone(C6, 90), tone(E6, 90), tone(G6, 90), tone(E6, 90), tone(G6, 420, Wave.PULSE, decay = 2f))
    }

    fun render(sfx: Sfx): ShortArray {
        val list = notes(sfx)
        val total = list.sumOf { it.millis * SAMPLE_RATE / 1000 }
        val out = ShortArray(total)
        var index = 0
        var phase = 0.0
        var noise = 0x1234
        for (note in list) {
            val length = note.millis * SAMPLE_RATE / 1000
            val fade = (SAMPLE_RATE * 0.004).toInt().coerceAtMost(length / 2) // 4 ms edges avoid clicks
            for (i in 0 until length) {
                val progress = i.toFloat() / length
                val hz = note.startHz + (note.endHz - note.startHz) * progress
                phase = (phase + hz / SAMPLE_RATE) % 1.0
                val raw = when (note.wave) {
                    Wave.SQUARE -> if (phase < 0.5) 1.0 else -1.0
                    Wave.PULSE -> if (phase < 0.25) 1.0 else -1.0
                    Wave.TRIANGLE -> 4.0 * kotlin.math.abs(phase - 0.5) - 1.0
                    Wave.NOISE -> {
                        // 15-bit LFSR, like an 8-bit console's noise channel.
                        val bit = (noise xor (noise shr 1)) and 1
                        noise = (noise shr 1) or (bit shl 14)
                        if (noise and 1 == 1) 1.0 else -1.0
                    }
                    Wave.REST -> 0.0
                }
                var envelope = (1f - progress).pow(note.decay)
                if (i < fade) envelope *= i.toFloat() / fade
                if (i > length - fade) envelope *= (length - i).toFloat() / fade
                // A faint sine under the square softens its edge a little.
                val body = raw * 0.85 + sin(2 * PI * phase) * 0.15
                out[index++] = (body * envelope * note.volume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    /** Writes a standard 16-bit mono PCM WAV file. */
    fun writeWav(file: File, samples: ShortArray) {
        val dataBytes = samples.size * 2
        val buffer = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16)
        buffer.putShort(1).putShort(1) // PCM, mono
        buffer.putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2)
        buffer.putShort(2).putShort(16) // block align, bits per sample
        buffer.put("data".toByteArray(Charsets.US_ASCII)).putInt(dataBytes)
        samples.forEach { buffer.putShort(it) }
        // Write to a temporary file first so a half-written file is never loaded.
        val partial = File(file.parentFile, file.name + ".part")
        FileOutputStream(partial).use { it.write(buffer.array()) }
        partial.renameTo(file)
    }
}
