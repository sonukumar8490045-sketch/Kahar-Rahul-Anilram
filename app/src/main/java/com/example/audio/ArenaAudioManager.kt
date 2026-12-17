package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    TAP,
    COIN,
    WIN_FANFARE,
    BUST,
    DICE_ROLL,
    CARD_DEAL,
    SPIN_TICK,
    CANNON_SHOT,
    TAKEOFF
}

enum class MusicTrack {
    LOBBY,
    GAME_ARENA
}

/**
 * Generates and plays polyphonic background songs and zero-latency game sound effects
 * directly on-device using synthesized 16-bit PCM WAV files cached in app cacheDir.
 */
class ArenaAudioManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isMusicEnabled = MutableStateFlow(true)
    val isMusicEnabled: StateFlow<Boolean> = _isMusicEnabled.asStateFlow()

    private val _isSfxEnabled = MutableStateFlow(true)
    val isSfxEnabled: StateFlow<Boolean> = _isSfxEnabled.asStateFlow()

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<SoundEffect, Int>()
    private var mediaPlayer: MediaPlayer? = null
    private var currentTrack: MusicTrack? = null
    private var isInitialized = false
    private var isForeground = true

    private val lobbySongFile by lazy { File(appContext.cacheDir, "arena_lobby_theme.wav") }
    private val gameSongFile by lazy { File(appContext.cacheDir, "arena_game_theme.wav") }

    init {
        initializeAsync()
    }

    private fun initializeAsync() {
        scope.launch {
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val pool = SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attrs)
                    .build()

                val effectFiles = mapOf(
                    SoundEffect.TAP to generateTapWav(),
                    SoundEffect.COIN to generateCoinWav(),
                    SoundEffect.WIN_FANFARE to generateWinFanfareWav(),
                    SoundEffect.BUST to generateBustWav(),
                    SoundEffect.DICE_ROLL to generateDiceRollWav(),
                    SoundEffect.CARD_DEAL to generateCardDealWav(),
                    SoundEffect.SPIN_TICK to generateSpinTickWav(),
                    SoundEffect.CANNON_SHOT to generateCannonShotWav(),
                    SoundEffect.TAKEOFF to generateTakeoffWav()
                )

                effectFiles.forEach { (effect, bytes) ->
                    val file = File(appContext.cacheDir, "sfx_${effect.name.lowercase()}.wav")
                    FileOutputStream(file).use { it.write(bytes) }
                    soundIds[effect] = pool.load(file.absolutePath, 1)
                }

                if (!lobbySongFile.exists()) {
                    FileOutputStream(lobbySongFile).use { it.write(generateLobbySongWav()) }
                }
                if (!gameSongFile.exists()) {
                    FileOutputStream(gameSongFile).use { it.write(generateGameSongWav()) }
                }

                withContext(Dispatchers.Main) {
                    soundPool = pool
                    isInitialized = true
                    if (_isMusicEnabled.value && isForeground) {
                        startMusic(currentTrack ?: MusicTrack.LOBBY)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio synthesis initialization failed: ${e.message}")
            }
        }
    }

    fun playSfx(effect: SoundEffect, volume: Float = 0.85f) {
        if (!_isSfxEnabled.value || !isInitialized) return
        val id = soundIds[effect] ?: return
        soundPool?.play(id, volume, volume, 1, 0, 1.0f)
    }

    fun setTrack(track: MusicTrack) {
        if (currentTrack == track && mediaPlayer?.isPlaying == true) return
        currentTrack = track
        if (isInitialized && _isMusicEnabled.value && isForeground) {
            startMusic(track)
        }
    }

    fun toggleMusic() {
        val next = !_isMusicEnabled.value
        _isMusicEnabled.value = next
        if (next && isForeground) {
            startMusic(currentTrack ?: MusicTrack.LOBBY)
        } else {
            pauseMusicPlayback()
        }
        playSfx(SoundEffect.TAP, 0.5f)
    }

    fun toggleSfx() {
        val next = !_isSfxEnabled.value
        _isSfxEnabled.value = next
        if (next) {
            playSfx(SoundEffect.COIN, 0.7f)
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        if (_isMusicEnabled.value == enabled) return
        _isMusicEnabled.value = enabled
        if (enabled && isForeground) {
            startMusic(currentTrack ?: MusicTrack.LOBBY)
        } else {
            pauseMusicPlayback()
        }
    }

    fun setSfxEnabled(enabled: Boolean) {
        _isSfxEnabled.value = enabled
    }

    fun onAppForegrounded() {
        isForeground = true
        if (isInitialized && _isMusicEnabled.value) {
            startMusic(currentTrack ?: MusicTrack.LOBBY)
        }
    }

    fun onAppBackgrounded() {
        isForeground = false
        pauseMusicPlayback()
    }

    private fun startMusic(track: MusicTrack) {
        if (!isInitialized) return
        val file = if (track == MusicTrack.LOBBY) lobbySongFile else gameSongFile
        if (!file.exists()) return
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = true
                setVolume(0.32f, 0.32f)
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start background music: ${e.message}")
        }
    }

    private fun pauseMusicPlayback() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {
        }
    }

    // --- PCM WAV SYNTHESIS HELPERS (22050 Hz Mono 16-bit) ---

    private fun generateLobbySongWav(): ByteArray {
        val sr = 22050
        val bpm = 112.0
        val beatSec = 60.0 / bpm
        val totalBeats = 16 // 4 bars of 4/4 -> ~8.57s seamless loop
        val totalSamples = (totalBeats * beatSec * sr).toInt()
        val mix = DoubleArray(totalSamples)

        // Warm royal progression: Am -> F -> C -> G (4 beats each)
        val chords = listOf(
            doubleArrayOf(220.0, 261.63, 329.63),
            doubleArrayOf(174.61, 220.0, 261.63),
            doubleArrayOf(261.63, 329.63, 392.00),
            doubleArrayOf(196.00, 246.94, 293.66)
        )
        val bassRoots = doubleArrayOf(110.0, 87.31, 130.81, 98.00)
        // Catchy arcade pentatonic melody across 16 beats (half-beat steps = 32 notes)
        val melody = doubleArrayOf(
            440.0, 523.25, 659.25, 523.25, 587.33, 523.25, 440.0, 0.0,
            349.23, 440.0, 523.25, 440.0, 587.33, 523.25, 440.0, 392.0,
            523.25, 659.25, 783.99, 659.25, 587.33, 523.25, 440.0, 523.25,
            392.0, 493.88, 587.33, 659.25, 587.33, 493.88, 392.0, 329.63
        )

        val stepSamples = totalSamples / melody.size
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sr
            val bar = ((i.toDouble() / totalSamples) * 4).toInt().coerceIn(0, 3)
            val chord = chords[bar]
            val bassFreq = bassRoots[bar]

            // Soft warm pad chord
            var pad = 0.0
            for (f in chord) {
                pad += sin(2.0 * PI * f * t)
            }
            pad *= 0.11

            // Rhythmic bass pulse every beat
            val beatPos = (t / beatSec) % 1.0
            val bassEnv = exp(-beatPos * 4.5)
            val bass = sin(2.0 * PI * bassFreq * t) * bassEnv * 0.25

            // Plucked melody lead
            val stepIdx = (i / stepSamples).coerceIn(0, melody.lastIndex)
            val noteFreq = melody[stepIdx]
            val stepPos = (i % stepSamples).toDouble() / stepSamples
            val lead = if (noteFreq > 0.0) {
                val env = exp(-stepPos * 5.0) * (1.0 - exp(-stepPos * 45.0))
                (sin(2.0 * PI * noteFreq * t) + 0.3 * sin(4.0 * PI * noteFreq * t)) * env * 0.22
            } else 0.0

            // Soft hi-hat groove on offbeats
            val halfBeatPos = (t / (beatSec * 0.5)) % 1.0
            val hatEnv = if (halfBeatPos < 0.08) exp(-halfBeatPos * 60.0) else 0.0
            val hat = ((i * 7919 % 100) / 50.0 - 1.0) * hatEnv * 0.05

            mix[i] = (pad + bass + lead + hat).coerceIn(-0.95, 0.95)
        }
        return encodePcm16Wav(mix, sr)
    }

    private fun generateGameSongWav(): ByteArray {
        val sr = 22050
        val bpm = 128.0
        val beatSec = 60.0 / bpm
        val totalBeats = 16 // ~7.5s energetic loop
        val totalSamples = (totalBeats * beatSec * sr).toInt()
        val mix = DoubleArray(totalSamples)

        val bassSeq = doubleArrayOf(130.81, 130.81, 155.56, 174.61, 196.00, 174.61, 155.56, 146.83)
        val arpSeq = doubleArrayOf(
            523.25, 659.25, 783.99, 1046.50,
            523.25, 622.25, 783.99, 932.33,
            587.33, 698.46, 880.00, 1046.50,
            587.33, 783.99, 987.77, 783.99
        )

        val arpStepSamples = totalSamples / 32
        val bassStepSamples = totalSamples / bassSeq.size

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sr
            val beatPos = (t / beatSec) % 1.0

            // Kick drum on every beat
            val kickEnv = exp(-beatPos * 14.0)
            val kickFreq = 50.0 + 110.0 * exp(-beatPos * 28.0)
            val kick = sin(2.0 * PI * kickFreq * beatPos) * kickEnv * 0.35

            // Driving synth bass
            val bIdx = (i / bassStepSamples).coerceIn(0, bassSeq.lastIndex)
            val bPos = (i % bassStepSamples).toDouble() / bassStepSamples
            val bEnv = exp(-bPos * 3.5)
            val bass = sin(2.0 * PI * bassSeq[bIdx] * t) * bEnv * 0.24

            // Energetic arcade arpeggio
            val aIdx = (i / arpStepSamples) % arpSeq.size
            val aPos = (i % arpStepSamples).toDouble() / arpStepSamples
            val aEnv = exp(-aPos * 5.5)
            val lead = sin(2.0 * PI * arpSeq[aIdx] * t) * aEnv * 0.19

            mix[i] = (kick + bass + lead).coerceIn(-0.95, 0.95)
        }
        return encodePcm16Wav(mix, sr)
    }

    private fun generateTapWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.045).toInt()
        val samples = DoubleArray(n) { i ->
            val p = i.toDouble() / n
            val freq = 880.0 + 320.0 * (1.0 - p)
            sin(2.0 * PI * freq * i / sr) * exp(-p * 12.0) * 0.55
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateCoinWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.26).toInt()
        val samples = DoubleArray(n) { i ->
            val t = i.toDouble() / sr
            val freq = if (t < 0.085) 987.77 else 1318.51 // B5 -> E6 classic coin chime
            val env = exp(-t * 10.0)
            (sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)) * env * 0.55
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateWinFanfareWav(): ByteArray {
        val sr = 22050
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6
        val noteDur = 0.11
        val total = (sr * (notes.size * noteDur + 0.22)).toInt()
        val samples = DoubleArray(total) { i ->
            val t = i.toDouble() / sr
            val idx = (t / noteDur).toInt().coerceIn(0, notes.lastIndex)
            val localT = t - idx * noteDur
            val env = exp(-localT * if (idx == notes.lastIndex) 4.0 else 8.0)
            val f = notes[idx]
            (sin(2.0 * PI * f * t) + 0.35 * sin(4.0 * PI * f * t)) * env * 0.55
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateBustWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.38).toInt()
        val samples = DoubleArray(n) { i ->
            val t = i.toDouble() / sr
            val p = i.toDouble() / n
            val freq = 340.0 - 220.0 * p
            sin(2.0 * PI * freq * t) * exp(-p * 4.5) * 0.65
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateDiceRollWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.25).toInt()
        val rng = Random(42)
        val samples = DoubleArray(n) { i ->
            val p = i.toDouble() / n
            val burst = if ((i / 650) % 2 == 0) 1.0 else 0.25
            (rng.nextDouble() * 2.0 - 1.0) * burst * exp(-p * 3.0) * 0.45
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateCardDealWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.08).toInt()
        val rng = Random(99)
        val samples = DoubleArray(n) { i ->
            val p = i.toDouble() / n
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.35
            val tone = sin(2.0 * PI * 620.0 * i / sr) * 0.25
            (noise + tone) * exp(-p * 10.0)
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateSpinTickWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.055).toInt()
        val samples = DoubleArray(n) { i ->
            val p = i.toDouble() / n
            sin(2.0 * PI * 740.0 * i / sr) * exp(-p * 14.0) * 0.48
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateCannonShotWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.14).toInt()
        val samples = DoubleArray(n) { i ->
            val t = i.toDouble() / sr
            val p = i.toDouble() / n
            val freq = 1100.0 * exp(-p * 3.2)
            sin(2.0 * PI * freq * t) * exp(-p * 7.0) * 0.55
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun generateTakeoffWav(): ByteArray {
        val sr = 22050
        val n = (sr * 0.28).toInt()
        val samples = DoubleArray(n) { i ->
            val t = i.toDouble() / sr
            val p = i.toDouble() / n
            val freq = 260.0 + 520.0 * p
            sin(2.0 * PI * freq * t) * exp(-p * 3.0) * 0.45
        }
        return encodePcm16Wav(samples, sr)
    }

    private fun encodePcm16Wav(samples: DoubleArray, sampleRate: Int): ByteArray {
        val dataBytes = samples.size * 2
        val out = ByteArrayOutputStream(44 + dataBytes)

        fun writeString(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeString("RIFF")
        writeIntLE(36 + dataBytes)
        writeString("WAVE")
        writeString("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // PCM format
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeString("data")
        writeIntLE(dataBytes)

        for (s in samples) {
            val pcm = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt()
            writeShortLE(pcm)
        }
        return out.toByteArray()
    }

    companion object {
        private const val TAG = "ArenaAudioManager"

        @Volatile
        private var instance: ArenaAudioManager? = null

        fun getInstance(context: Context): ArenaAudioManager {
            return instance ?: synchronized(this) {
                instance ?: ArenaAudioManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
