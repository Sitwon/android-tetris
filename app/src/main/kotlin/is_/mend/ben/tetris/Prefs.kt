package is_.mend.ben.tetris

import android.content.Context

// R15/R16: persisted settings + best score.
data class PrefsState(
  val bestScore: Int = 0,
  val ghost: Boolean = true,
  val sfx: Boolean = true,
  val music: Boolean = true,
  val bag: Boolean = false,
)

interface PrefsStore {
  fun load(): PrefsState
  fun save(state: PrefsState)
}

object NoPrefsStore : PrefsStore {
  override fun load() = PrefsState()
  override fun save(state: PrefsState) {}
}

// Platform wrapper — one call per field.
class SharedPrefsStore(context: Context) : PrefsStore {
  private val prefs = context.getSharedPreferences("tetris", Context.MODE_PRIVATE)

  override fun load() = PrefsState(
    bestScore = prefs.getInt("bestScore", 0),
    ghost = prefs.getBoolean("ghost", true),
    sfx = prefs.getBoolean("sfx", true),
    music = prefs.getBoolean("music", true),
    bag = prefs.getBoolean("bag", false),
  )

  override fun save(state: PrefsState) {
    prefs.edit()
      .putInt("bestScore", state.bestScore)
      .putBoolean("ghost", state.ghost)
      .putBoolean("sfx", state.sfx)
      .putBoolean("music", state.music)
      .putBoolean("bag", state.bag)
      .apply()
  }
}
