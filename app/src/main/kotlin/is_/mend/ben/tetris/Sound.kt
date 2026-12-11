package is_.mend.ben.tetris

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator

// R12/R14: event sink for sounds and haptics; default implementations are no-ops.
interface SoundSink {
  fun move() {}
  fun rotate() {}
  fun lock() {}
  fun clear() {}
  fun gameOver() {}
  fun buzz() {}
}

object NoSound : SoundSink

// R13: music controls; default implementations are no-ops.
interface MusicSink {
  fun start() {}
  fun pause() {}
  fun setRate(rate: Float) {}
}

object NoMusic : MusicSink

// R13: playback rate rises slightly with level (capped).
internal fun musicRate(level: Int): Float = minOf(1.25f, 1f + (level - 1) * 0.03f)

// Platform wrapper — one line per SDK call; routing is asserted by the SoundSink fakes.
class AndroidSoundSink(context: Context) : SoundSink {
  private val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
  private val vibrator = context.getSystemService(Vibrator::class.java)

  override fun move() { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 40) }
  override fun rotate() { tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 40) }
  override fun lock() { tone.startTone(ToneGenerator.TONE_PROP_NACK, 60) }
  override fun clear() { tone.startTone(ToneGenerator.TONE_CDMA_PIP, 150) }
  override fun gameOver() { tone.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 500) }

  override fun buzz() {
    vibrator.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
  }
}
