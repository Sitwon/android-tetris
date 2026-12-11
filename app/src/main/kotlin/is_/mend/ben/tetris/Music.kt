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
    val eighth = 0.2 // seconds per eighth note at tempo ~150
    // (frequency in Hz, length in eighths; 0 = rest). Phrase 1 + phrase 2 twice.
    val notes = listOf(
      659.25 to 2, 493.88 to 1, 523.25 to 1, 587.33 to 2, 523.25 to 1, 493.88 to 1,
      440.0 to 2, 440.0 to 2, 523.25 to 1, 659.25 to 1, 587.33 to 2, 523.25 to 1, 493.88 to 2,
      523.25 to 1, 587.33 to 1, 659.25 to 2, 523.25 to 2, 440.0 to 2, 440.0 to 2,
      0.0 to 4,
      587.33 to 2, 698.46 to 1, 880.0 to 1, 783.99 to 2, 698.46 to 1, 659.25 to 1,
      523.25 to 2, 659.25 to 1, 587.33 to 1, 523.25 to 2, 493.88 to 1, 493.88 to 1,
      523.25 to 2, 587.33 to 1, 659.25 to 2, 523.25 to 2, 440.0 to 2, 440.0 to 2,
      0.0 to 4,
      587.33 to 2, 698.46 to 1, 880.0 to 1, 783.99 to 2, 698.46 to 1, 659.25 to 1,
      523.25 to 2, 659.25 to 1, 587.33 to 1, 523.25 to 2, 493.88 to 1, 493.88 to 1,
      523.25 to 2, 587.33 to 1, 659.25 to 2, 523.25 to 2, 440.0 to 2, 440.0 to 2,
      0.0 to 4,
    )
    val out = mutableListOf<Short>()
    for ((freq, units) in notes) {
      val count = (units * eighth * sampleRate).toInt()
      if (freq == 0.0) {
        repeat(count) { out.add(0) }
        continue
      }
      var phase = 0.0
      val step = freq / sampleRate
      repeat(count) {
        out.add((if (phase < 0.5) 6000 else -6000).toShort())
        phase += step
        if (phase >= 1.0) phase -= 1.0
      }
    }
    return out.toShortArray()
  }
}
