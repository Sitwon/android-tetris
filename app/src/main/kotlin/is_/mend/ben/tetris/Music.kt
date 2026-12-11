package is_.mend.ben.tetris

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

// R13: square-wave Korobeiniki loop on a static AudioTrack.
// The melody is a 19th-century Russian folk song (public domain); transcription by hand.
class AndroidMusic : MusicSink {
  private val sampleRate = 22_050
  private val track: AudioTrack by lazy {
    val samples = renderLoop()
    AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_GAME)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build(),
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(sampleRate)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build(),
      )
      .setTransferMode(AudioTrack.MODE_STATIC)
      .setBufferSizeInBytes(samples.size * 2)
      .build()
      .apply {
        write(samples, 0, samples.size)
        setLoopPoints(0, samples.size, -1) // loop forever
      }
  }

  override fun start() {
    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
  }

  override fun pause() {
    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
  }

  override fun setRate(rate: Float) {
    track.playbackRate = (sampleRate * rate).toInt()
  }

  private fun renderLoop(): ShortArray {
    val eighth = 0.2 // seconds per eighth note (~150 BPM, close to the NES tempo)
    // Korobeiniki / NES Type-A transcription (rhythm per the standard transcription):
    // (note name, length in eighths; 0.5 = sixteenth; "R" = rest). A section twice + bass break.
    val loop = listOf(
      // A section, first pass
      "E5" to 2.0, "B4" to 1.0, "C5" to 1.0, "D5" to 1.0, "E5" to 0.5, "D5" to 0.5, "C5" to 1.0, "B4" to 1.0,
      "A4" to 2.0, "A4" to 1.0, "C5" to 1.0, "E5" to 2.0, "D5" to 1.0, "C5" to 1.0,
      "B4" to 3.0, "C5" to 1.0, "D5" to 2.0, "E5" to 2.0,
      "C5" to 2.0, "A4" to 2.0, "A4" to 4.0,
      "R" to 1.0, "D5" to 2.0, "F5" to 1.0, "A5" to 2.0, "G5" to 1.0, "F5" to 1.0,
      "E5" to 3.0, "C5" to 1.0, "E5" to 2.0, "D5" to 1.0, "C5" to 1.0,
      "B4" to 2.0, "B4" to 1.0, "C5" to 1.0, "D5" to 2.0, "E5" to 2.0,
      "C5" to 2.0, "A4" to 2.0, "A4" to 2.0, "R" to 2.0,
      // A section, repeat
      "E5" to 2.0, "B4" to 1.0, "C5" to 1.0, "D5" to 1.0, "E5" to 0.5, "D5" to 0.5, "C5" to 1.0, "B4" to 1.0,
      "A4" to 2.0, "A4" to 1.0, "C5" to 1.0, "E5" to 2.0, "D5" to 1.0, "C5" to 1.0,
      "B4" to 3.0, "C5" to 1.0, "D5" to 2.0, "E5" to 2.0,
      "C5" to 2.0, "A4" to 2.0, "A4" to 4.0,
      "R" to 1.0, "D5" to 2.0, "F5" to 1.0, "A5" to 2.0, "G5" to 1.0, "F5" to 1.0,
      "E5" to 3.0, "C5" to 1.0, "E5" to 2.0, "D5" to 1.0, "C5" to 1.0,
      "B4" to 2.0, "B4" to 1.0, "C5" to 1.0, "D5" to 2.0, "E5" to 2.0,
      "C5" to 2.0, "A4" to 2.0, "A4" to 2.0, "R" to 2.0,
      // Bass break
      "E4" to 4.0, "C4" to 4.0, "D4" to 4.0, "B3" to 4.0,
      "C4" to 4.0, "A3" to 4.0, "G#3" to 4.0, "B3" to 4.0,
      "E4" to 4.0, "C4" to 4.0, "D4" to 4.0, "B3" to 4.0,
      "C4" to 2.0, "E4" to 2.0, "C5" to 4.0, "G#4" to 8.0,
    )
    val freqs = mapOf(
      "A3" to 220.0, "B3" to 246.94, "G#3" to 207.65,
      "C4" to 261.63, "D4" to 293.66, "E4" to 329.63,
      "G#4" to 415.3, "A4" to 440.0, "B4" to 493.88,
      "C5" to 523.25, "D5" to 587.33, "E5" to 659.25,
      "F5" to 698.46, "G5" to 783.99, "A5" to 880.0, "R" to 0.0,
    )
    val gate = 0.85 // crisp articulation: each note sounds for 85% of its slot
    val out = mutableListOf<Short>()
    for ((name, units) in loop) {
      val freq = freqs.getValue(name)
      val count = (units * eighth * sampleRate).toInt()
      val sounding = if (freq == 0.0) 0 else (count * gate).toInt()
      var phase = 0.0
      val step = freq / sampleRate
      for (i in 0 until count) {
        val value = when {
          i >= sounding -> 0 // gate: note rests for the last 15% of its slot
          phase < 0.5 -> 6000
          else -> -6000
        }
        out.add(value.toShort())
        phase += step
        if (phase >= 1.0) phase -= 1.0
      }
    }
    return out.toShortArray()
  }
}
