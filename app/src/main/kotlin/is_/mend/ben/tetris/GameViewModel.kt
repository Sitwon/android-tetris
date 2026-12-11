package is_.mend.ben.tetris

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface GameState {
  data object Playing : GameState
  data object Paused : GameState
  data object GameOver : GameState
}

// R2, R11: owns the tick loop and pause/resume. R19: the lifecycle ON_STOP wiring calls pause();
// resume stays explicit. Tests inject `scope`/`game` for deterministic dispatchers and pieces.
class GameViewModel(scope: CoroutineScope? = null, val game: Game = Game(), private val sound: SoundSink = NoSound) : ViewModel() {
  private val tickScope: CoroutineScope = scope ?: viewModelScope
  private val _state = MutableStateFlow<GameState>(GameState.Playing)
  val state: StateFlow<GameState> = _state
  private var tickJob: Job? = null

  // Recomposition trigger: bumped after every game mutation so Compose redraws.
  var version by mutableIntStateOf(0)
    private set

  private fun bump() {
    version++
  }

  // R12: SFX toggle (persistence lands with item 17).
  var sfxEnabled = true
    private set

  fun setSfxEnabled(enabled: Boolean) {
    sfxEnabled = enabled
  }

  init {
    game.spawn()
    startTick()
  }

  private fun startTick() {
    tickJob = tickScope.launch {
      while (_state.value == GameState.Playing) {
        delay(game.tickIntervalMs.toLong())
        val pieceBefore = game.piece
        val linesBefore = game.lines
        game.tick()
        onPieceLocked(pieceBefore, linesBefore)
        bump()
        if (game.isOver) {
          _state.value = GameState.GameOver
          if (sfxEnabled) sound.gameOver()
        }
      }
    }
  }

  // R7: after a lock the next piece spawns immediately (game-over spawn overlap still applies).
  private fun spawnAfterLock() {
    if (!game.isOver && game.piece == null) game.spawn()
  }

  // R12 + R14: a locked piece plays lock/clear sound and buzzes, then the next piece spawns.
  private fun onPieceLocked(pieceBefore: Piece?, linesBefore: Int) {
    if (pieceBefore == null || game.piece != null) return
    if (sfxEnabled) {
      if (game.lines > linesBefore) sound.clear() else sound.lock()
      sound.buzz()
    }
    spawnAfterLock()
  }

  // R11 + R19: pausing stops the loop; only an explicit resume() restarts it.
  fun pause() {
    if (_state.value != GameState.Playing) return
    _state.value = GameState.Paused
    tickJob?.cancel()
  }

  fun resume() {
    if (_state.value != GameState.Paused) return
    _state.value = GameState.Playing
    startTick()
  }

  // R9: input routes only while playing.
  fun move(dx: Int) {
    if (_state.value == GameState.Playing) {
      game.move(dx)
      if (sfxEnabled) sound.move()
    }
    bump()
  }

  fun rotate() {
    if (_state.value == GameState.Playing) {
      game.rotate()
      if (sfxEnabled) sound.rotate()
    }
    bump()
  }

  fun softDrop() {
    if (_state.value == GameState.Playing) game.softDrop()
    bump()
  }

  fun hardDrop() {
    if (_state.value == GameState.Playing) {
      val pieceBefore = game.piece
      val linesBefore = game.lines
      game.hardDrop()
      onPieceLocked(pieceBefore, linesBefore) // spawns the next piece
    }
    bump()
  }
}
