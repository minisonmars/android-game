package com.sparkbots

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.pow

/**
 * Old handheld style sound, made in code: two square-wave voices, a triangle bass and a noise
 * drum, mixed live with the sound effects.
 */
class Song(val bpm: Int, val loop: Boolean, val lead: String, val bass: String, val drums: String = "", val harmony: String = "",
           val leadDuty: Float = 0.5f, val harmonyDuty: Float = 0.25f) {
    companion object {
        val TITLE = Song(112, true,
            lead = "C5:4 G4:2 C5:2 E5:4 G5:4 F5:2 E5:2 D5:2 C5:2 D5:8 E5:4 C5:2 E5:2 G5:4 C6:4 B5:2 A5:2 G5:2 F5:2 G5:8 " +
                "A5:4 F5:2 A5:2 G5:4 E5:4 F5:2 E5:2 D5:2 E5:2 C5:8 R:8",
            bass = "C3:4 G3:4 E3:4 G3:4 F3:4 C4:4 G3:8 C3:4 G3:4 E3:4 G3:4 G2:4 D3:4 G3:8 F3:4 C4:4 C3:4 G3:4 G2:4 D3:4 C3:8 C3:8",
            drums = "K:4 H:4 S:4 H:4 ".repeat(6) + "K:4 S:2 S:2",
            harmony = "E4:4 R:4 G4:4 R:4 A4:4 R:4 B4:8 G4:4 R:4 C5:4 R:4 D5:4 R:4 B4:8 C5:4 R:4 C5:4 R:4 A4:4 R:4 G4:8 R:8")
        val TOWN = Song(120, true,
            lead = "C5:2 E5:2 G5:2 E5:2 F5:2 A5:2 G5:4 E5:2 G5:2 C6:2 G5:2 A5:2 G5:2 E5:4 " +
                "F5:2 A5:2 G5:2 F5:2 E5:2 D5:2 C5:2 D5:2 E5:4 D5:4 C5:4 R:4 " +
                "A4:2 C5:2 F5:2 C5:2 G4:2 B4:2 D5:4 C5:2 E5:2 G5:2 C6:2 B5:2 G5:2 A5:4 " +
                "F5:2 E5:2 D5:2 F5:2 E5:2 D5:2 C5:2 B4:2 C5:6 G4:2 C5:8",
            bass = "C3:4 G3:4 C3:4 G3:4 C3:4 G3:4 E3:4 G3:4 F3:4 C4:4 G3:4 D4:4 C3:4 G3:4 C3:8 " +
                "F3:4 C4:4 G3:4 D4:4 C3:4 G3:4 A3:4 E4:4 F3:4 A3:4 G3:4 B3:4 C3:4 G3:4 C3:8",
            drums = "K:4 H:2 H:2 S:4 H:2 H:2 ".repeat(8),
            harmony = "R:2 G4:2 R:2 G4:2 R:2 A4:2 R:2 B4:2 ".repeat(8))
        val ROUTE = Song(138, true,
            lead = "A4:2 C5:2 E5:2 A5:4 G5:2 E5:2 C5:2 D5:2 F5:2 A5:2 G5:4 F5:2 E5:2 D5:2 " +
                "C5:2 E5:2 G5:2 C6:4 B5:2 G5:2 E5:2 F5:4 E5:4 D5:4 E5:4 " +
                "A5:3 G5:1 E5:4 C5:2 D5:2 E5:4 F5:3 E5:1 D5:4 B4:2 C5:2 D5:4 " +
                "E5:2 A5:2 G5:2 E5:2 F5:2 D5:2 B4:2 G4:2 A4:8 E5:4 A5:4",
            bass = "A2:2 A3:2 ".repeat(4) + "D3:2 D4:2 ".repeat(4) + "C3:2 C4:2 ".repeat(4) + "G2:2 G3:2 ".repeat(4) +
                "A2:2 A3:2 ".repeat(4) + "G2:2 G3:2 ".repeat(4) + "C3:2 C4:2 C3:2 C4:2 G2:2 G3:2 G2:2 G3:2 " + "A2:2 A3:2 ".repeat(4),
            drums = "K:2 H:2 S:2 H:2 K:2 K:2 S:2 H:2 ".repeat(8),
            leadDuty = 0.25f)
        val CAVE = Song(84, true,
            lead = "E5:4 R:4 B4:4 R:4 D5:4 R:2 C5:2 B4:8 E5:4 R:4 G5:4 R:4 F#5:4 E5:4 B4:8",
            bass = "E2:8 E3:8 G2:8 G3:8 C3:8 C4:8 B2:8 B3:8",
            drums = "H:8 H:8 ".repeat(4),
            leadDuty = 0.125f)
        val BATTLE = Song(162, true,
            lead = "E5:1 R:1 E5:1 R:1 G5:2 E5:2 B5:2 A5:2 G5:2 F#5:2 E5:2 D5:2 E5:2 G5:2 F#5:4 D5:4 " +
                "C5:1 R:1 C5:1 R:1 E5:2 C5:2 G5:2 F#5:2 E5:2 D5:2 B4:4 D5:4 F#5:4 B5:4 " +
                "E5:1 R:1 E5:1 R:1 G5:2 E5:2 B5:2 A5:2 G5:2 F#5:2 E5:2 D5:2 E5:2 G5:2 F#5:4 D5:4 " +
                "C5:2 E5:2 G5:2 C6:2 B5:2 G5:2 D5:2 F#5:2 E5:8 E6:4 R:4",
            bass = "E3:1 E3:1 E4:2 ".repeat(4) + "E3:1 E3:1 E4:2 E3:1 E3:1 E4:2 D3:1 D3:1 D4:2 D3:1 D3:1 D4:2 " +
                "C3:1 C3:1 C4:2 ".repeat(4) + "B2:1 B2:1 B3:2 ".repeat(4) +
                "E3:1 E3:1 E4:2 ".repeat(4) + "E3:1 E3:1 E4:2 E3:1 E3:1 E4:2 D3:1 D3:1 D4:2 D3:1 D3:1 D4:2 " +
                "C3:1 C3:1 C4:2 C3:1 C3:1 C4:2 D3:1 D3:1 D4:2 D3:1 D3:1 D4:2 " + "E3:1 E3:1 E4:2 ".repeat(4),
            drums = "K:2 H:1 H:1 S:2 H:2 K:2 H:2 S:2 H:1 H:1 ".repeat(8),
            harmony = "B4:4 R:4 B4:4 R:4 G4:4 R:4 A4:4 R:4 G4:4 R:4 G4:4 R:4 F#4:4 R:4 B4:4 R:4 ".repeat(2),
            leadDuty = 0.25f)
        val BOSS = Song(150, true,
            lead = "A4:1 R:1 A4:1 R:1 A4:2 C5:2 E5:2 D#5:2 E5:2 G5:2 F5:4 E5:2 D5:2 E5:8 " +
                "A4:1 R:1 A4:1 R:1 A4:2 C5:2 E5:2 F5:2 G5:2 A5:2 G#5:4 F5:4 E5:4 B4:4",
            bass = "A2:1 A2:1 A3:2 ".repeat(4) + "F2:1 F2:1 F3:2 F2:1 F2:1 F3:2 E2:1 E2:1 E3:2 E2:1 E2:1 E3:2 " +
                "A2:1 A2:1 A3:2 ".repeat(4) + "E2:1 E2:1 E3:2 ".repeat(4),
            drums = "K:2 S:1 K:1 K:2 S:2 ".repeat(8),
            harmony = "E4:2 R:2 ".repeat(8) + "C4:2 R:2 ".repeat(4) + "B3:2 R:2 ".repeat(4),
            leadDuty = 0.5f)
        val VICTORY = Song(132, false,
            lead = "G4:2 C5:2 E5:2 G5:4 E5:2 G5:2 C6:10",
            bass = "C3:4 G3:4 C3:4 E3:4 C3:8",
            harmony = "E4:2 G4:2 C5:2 E5:4 C5:2 E5:2 G5:10")
        val HEAL = Song(140, false, lead = "C5:2 E5:2 G5:2 C6:2 G5:2 C6:6", bass = "C3:8 G3:8")
        val LEVEL = Song(160, false, lead = "C5:1 D5:1 E5:1 G5:1 C6:4", bass = "C3:4 G3:4")
        val ITEM = Song(150, false, lead = "G5:2 G5:1 A5:1 B5:2 D6:6", bass = "G3:6 D3:6")
        val FRIEND = Song(140, false, lead = "E5:2 G5:2 C6:2 E6:2 D6:2 C6:6", bass = "C3:4 G3:4 E3:4 C3:4",
            harmony = "C5:2 E5:2 G5:2 C6:2 B5:2 G5:6")
        val BADGE = Song(120, false, lead = "C5:2 C5:2 C5:2 E5:4 G5:2 E5:2 G5:2 C6:12",
            bass = "C3:6 G3:4 C3:6 C3:12", harmony = "G4:2 G4:2 G4:2 C5:4 E5:2 C5:2 E5:2 G5:12")
    }
}

enum class Sfx { BLIP, SELECT, BUMP, HIT, SUPER, WEAK, MISS, FAINT, UP, DOWN, HEAL, THROW, WOBBLE, CLICK, DOOR, ENCOUNTER, ERROR }

class Audio {
    companion object {
        const val RATE = 22050
        private val NOTE_INDEX = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)

        private fun noteFreq(name: String): Float {
            if (name == "R" || name.isEmpty()) return 0f
            var i = 0
            var semis = NOTE_INDEX[name[i++]] ?: return 0f
            if (i < name.length && name[i] == '#') { semis++; i++ }
            val octave = name.substring(i).toIntOrNull() ?: 4
            val midi = (octave + 1) * 12 + semis
            return 440f * 2f.pow((midi - 69) / 12f)
        }

        /** "C5:2 E5:2 R:4" = note:length in sixteenths. */
        private fun parse(s: String): List<Note> = s.trim().split(Regex("\\s+")).filter { it.contains(':') }.map {
            val (n, l) = it.split(':')
            Note(noteFreq(n), l.toIntOrNull() ?: 1)
        }

        /** "K:2 S:2 H:1" = kick, snare, hat. */
        private fun parseDrums(s: String): List<Note> = s.trim().split(Regex("\\s+")).filter { it.contains(':') }.map {
            val (n, l) = it.split(':')
            Note(when (n) { "K" -> 1f; "S" -> 2f; "H" -> 3f; else -> 0f }, l.toIntOrNull() ?: 1)
        }
    }

    @Volatile var musicOn = true
    @Volatile var soundOn = true

    private class Note(val freq: Float, val len: Int)   // freq <= 0 is a rest; for drums freq is the kind

    private class Track(val notes: List<Note>) {
        var index = 0
        var left = 0           // samples left in this note
        var total = 0
        var phase = 0f
        var freq = 0f
    }

    private class Playing(val song: Song) {
        val samplesPer16th = (RATE * 60f / song.bpm / 4f).toInt()
        val lead = Track(parse(song.lead))
        val harmony = Track(parse(song.harmony))
        val bass = Track(parse(song.bass))
        val drums = Track(parseDrums(song.drums))
        var finished = false
    }

    private class Seg(val f0: Float, val f1: Float, val ms: Int, val wave: Int, val vol: Float = 0.5f, val duty: Float = 0.5f)

    private val effects: Map<Sfx, List<Seg>> = mapOf(
        Sfx.BLIP to listOf(Seg(1400f, 1400f, 25, 0, 0.25f, 0.25f)),
        Sfx.SELECT to listOf(Seg(900f, 900f, 30, 0, 0.3f), Seg(1800f, 1800f, 50, 0, 0.3f)),
        Sfx.BUMP to listOf(Seg(140f, 100f, 70, 0, 0.35f)),
        Sfx.HIT to listOf(Seg(0f, 0f, 70, 1, 0.6f), Seg(300f, 90f, 90, 0, 0.4f)),
        Sfx.SUPER to listOf(Seg(0f, 0f, 120, 1, 0.7f), Seg(600f, 60f, 160, 0, 0.5f)),
        Sfx.WEAK to listOf(Seg(220f, 160f, 90, 0, 0.3f, 0.125f)),
        Sfx.MISS to listOf(Seg(900f, 300f, 140, 0, 0.25f, 0.125f)),
        Sfx.FAINT to listOf(Seg(900f, 80f, 600, 0, 0.4f, 0.5f)),
        Sfx.UP to listOf(Seg(400f, 800f, 80, 0, 0.35f), Seg(600f, 1300f, 100, 0, 0.35f)),
        Sfx.DOWN to listOf(Seg(1300f, 600f, 80, 0, 0.35f), Seg(800f, 300f, 100, 0, 0.35f)),
        Sfx.HEAL to listOf(Seg(600f, 900f, 90, 2, 0.6f), Seg(900f, 1300f, 120, 2, 0.6f)),
        Sfx.THROW to listOf(Seg(1300f, 500f, 220, 0, 0.3f, 0.25f)),
        Sfx.WOBBLE to listOf(Seg(300f, 340f, 60, 0, 0.35f), Seg(0f, 0f, 30, 1, 0.3f)),
        Sfx.CLICK to listOf(Seg(2000f, 2000f, 20, 0, 0.4f), Seg(0f, 0f, 40, 1, 0.3f)),
        Sfx.DOOR to listOf(Seg(0f, 0f, 60, 1, 0.4f), Seg(200f, 150f, 80, 0, 0.3f)),
        Sfx.ENCOUNTER to listOf(Seg(500f, 1500f, 120, 0, 0.35f), Seg(1500f, 500f, 120, 0, 0.35f), Seg(500f, 1500f, 120, 0, 0.35f)),
        Sfx.ERROR to listOf(Seg(200f, 200f, 80, 0, 0.35f), Seg(150f, 150f, 120, 0, 0.35f))
    )

    @Volatile private var music: Playing? = null
    @Volatile private var jingleSong: Playing? = null
    @Volatile private var resumeSong: Song? = null
    @Volatile private var sfxQueue: List<Seg>? = null
    private var sfxSegs: List<Seg>? = null
    private var sfxIndex = 0
    private var sfxPos = 0
    private var sfxPhase = 0f
    private var lfsr = 0x7FFF
    private var noiseTimer = 0f

    @Volatile private var running = false
    @Volatile private var paused = false
    private var thread: Thread? = null
    var current: Song? = null
        private set

    fun start() {
        if (running) { paused = false; return }
        running = true
        paused = false
        thread = Thread { loop() }.apply { name = "audio"; start() }
    }

    fun pause() { paused = true }
    fun stop() { running = false }

    fun play(s: Song?) {
        if (s == current && music != null) return
        current = s
        music = if (s == null) null else Playing(s)
    }

    /** Plays a short tune over the music, then the music carries on. */
    fun jingle(s: Song) { jingleSong = Playing(s) }
    fun jinglePlaying() = jingleSong != null && musicOn
    fun sfx(s: Sfx) { if (soundOn) sfxQueue = effects[s] }

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) { running = false; return }
        track.play()
        val buf = ShortArray(512)
        var isPaused = false
        while (running) {
            if (paused) {
                if (!isPaused) { track.pause(); isPaused = true }
                Thread.sleep(50)
                continue
            }
            if (isPaused) { track.play(); isPaused = false }
            for (i in buf.indices) buf[i] = (mix() * 9000f).toInt().coerceIn(-32000, 32000).toShort()
            track.write(buf, 0, buf.size)
        }
        track.stop()
        track.release()
    }

    private fun mix(): Float {
        var out = 0f
        val j = jingleSong
        if (j != null) {
            if (musicOn) out += render(j) else jingleSong = null
            if (j.finished) jingleSong = null
        } else {
            val m = music
            if (m != null && musicOn) out += render(m)
        }
        out += sfxSample()
        return out
    }

    private fun render(p: Playing): Float {
        var v = 0f
        v += voice(p, p.lead, 0, p.song.leadDuty) * 0.32f
        v += voice(p, p.harmony, 0, p.song.harmonyDuty) * 0.16f
        v += voice(p, p.bass, 2, 0f) * 0.42f
        v += voice(p, p.drums, 3, 0f) * 0.22f
        if (p.lead.notes.isNotEmpty() && p.lead.index >= p.lead.notes.size && p.lead.left <= 0) {
            if (p.song.loop) {
                for (t in listOf(p.lead, p.harmony, p.bass, p.drums)) { t.index = 0; t.left = 0 }
            } else p.finished = true
        }
        return v
    }

    /** One sample of a track. wave: 0 square, 2 triangle, 3 drums. */
    private fun voice(p: Playing, t: Track, wave: Int, duty: Float): Float {
        if (t.notes.isEmpty()) return 0f
        if (t.left <= 0) {
            if (t.index >= t.notes.size) {
                if (!p.song.loop) return 0f
                if (t !== p.lead) return 0f
                return 0f
            }
            val n = t.notes[t.index++]
            t.total = n.len * p.samplesPer16th
            t.left = t.total
            t.freq = n.freq
        }
        t.left--
        if (t.freq <= 0f) return 0f
        val pos = (t.total - t.left).toFloat()
        val env: Float
        when (wave) {
            3 -> {
                // Drums: K kick, S snare, H hat
                val kind = t.freq.toInt()
                val len = when (kind) { 1 -> 0.12f; 2 -> 0.10f; else -> 0.03f } * RATE
                if (pos > len) return 0f
                val e = 1f - pos / len
                return when (kind) {
                    1 -> { t.phase += (140f - 90f * (pos / len)) / RATE; tri(t.phase) * e * 1.6f }
                    2 -> noise(6000f) * e
                    else -> noise(14000f) * e * 0.6f
                }
            }
            else -> {
                val rel = t.total * 0.15f
                env = when {
                    t.left < rel -> t.left / rel
                    else -> 1f - 0.3f * (pos / t.total).coerceAtMost(1f)
                }
                t.phase += t.freq / RATE
                if (t.phase > 1f) t.phase -= 1f
                return if (wave == 0) (if (t.phase < duty) 1f else -1f) * env else tri(t.phase) * env
            }
        }
    }

    private fun tri(ph: Float): Float {
        val f = ph - kotlin.math.floor(ph)
        val v = if (f < 0.5f) f * 4f - 1f else 3f - f * 4f
        return kotlin.math.round(v * 7f) / 7f
    }

    private fun noise(clock: Float): Float {
        noiseTimer += clock / RATE
        while (noiseTimer >= 1f) {
            noiseTimer -= 1f
            val bit = (lfsr xor (lfsr shr 1)) and 1
            lfsr = (lfsr shr 1) or (bit shl 14)
        }
        return if (lfsr and 1 == 0) 1f else -1f
    }

    private fun sfxSample(): Float {
        val q = sfxQueue
        if (q != null) { sfxSegs = q; sfxQueue = null; sfxIndex = 0; sfxPos = 0 }
        val segs = sfxSegs ?: return 0f
        if (sfxIndex >= segs.size) { sfxSegs = null; return 0f }
        val s = segs[sfxIndex]
        val len = s.ms * RATE / 1000
        val t = sfxPos.toFloat() / len
        sfxPos++
        if (sfxPos >= len) { sfxIndex++; sfxPos = 0 }
        val e = s.vol * (1f - 0.5f * t)
        return if (s.wave == 1) noise(8000f) * e
        else {
            val f = s.f0 + (s.f1 - s.f0) * t
            sfxPhase += f / RATE
            if (sfxPhase > 1f) sfxPhase -= 1f
            if (s.wave == 2) tri(sfxPhase) * e else (if (sfxPhase < s.duty) 1f else -1f) * e
        }
    }
}

