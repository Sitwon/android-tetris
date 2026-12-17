package is_.mend.ben.tetris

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

// R17: immutable render snapshot the UI collects — the only thing Compose reads.
data class GameUiState(
  val board: IntArray,
  val pieceCells: List<Pair<Int, Int>>?,
  val ghostCells: List<Pair<Int, Int>>?,
  val pieceType: PieceType?,
  val nextPiece: PieceType?,
  val clearedRows: List<Int>,
  val clearFx: Int,
  val bestScore: Int,
  val score: Int,
  val level: Int,
  val lines: Int,
  val state: GameState,
  val ghostEnabled: Boolean,
  val sfxEnabled: Boolean,
  val musicEnabled: Boolean,
  val bagEnabled: Boolean,
  val speedPct: Int, // R23
  val bagEffective: Boolean, // R18: the running game's mode — what the toggle displays
  val canChangeBag: Boolean, // R18: toggle locked while a game is in progress
)

// R2, R11: owns the tick loop and pause/resume. R19: the lifecycle ON_STOP wiring calls pause();
// resume stays explicit. Tests inject `scope`/`game` for deterministic dispatchers and pieces.
class GameViewModel(
  scope: CoroutineScope? = null,
  initialGame: Game? = null,
  private val sound: SoundSink = NoSound,
  private val music: MusicSink = NoMusic,
  private val prefs: PrefsStore = NoPrefsStore,
) : ViewModel() {
  private val tickScope: CoroutineScope = scope ?: viewModelScope
  private val loadedPrefs = prefs.load()

  // R18: with no injected game (the app's real path), the first dealt game honors the bag pref.
  var game: Game = initialGame ?: Game(useBag = loadedPrefs.bag)
    private set
  private val _state = MutableStateFlow<GameState>(GameState.Playing)
  val state: StateFlow<GameState> = _state
  private var tickJob: Job? = null

  // The render snapshot — rebuilt after every mutation.
  private val _uiState = MutableStateFlow(uiStateOf())
  val uiState: StateFlow<GameUiState> = _uiState

  private fun uiStateOf(): GameUiState = GameUiState(
    board = game.board.cells.copyOf(),
    pieceCells = game.piece?.cells,
    ghostCells = if (ghostEnabled) game.ghost()?.cells else null, // R8: ghost only when enabled
    pieceType = game.piece?.type,
    nextPiece = game.nextPiece, // R22
    clearedRows = game.lastClearedRows,
    clearFx = game.clearCount,
    bestScore = bestScore,
    score = game.score,
    level = game.level,
    lines = game.lines,
    state = _state.value,
    ghostEnabled = ghostEnabled,
    sfxEnabled = sfxEnabled,
    musicEnabled = musicEnabled,
    bagEnabled = bagEnabled,
    speedPct = speedPct, // R23
    // R18: show the running game's mode; unlocked only when no piece has been dealt yet.
    bagEffective = game.useBag,
    canChangeBag = game.piece == null && !game.isOver && game.score == 0 && game.lines == 0,
  )

  private fun refresh() {
    _uiState.value = uiStateOf()
  }

  // R12: SFX toggle (persistence lands with item 17).
  var sfxEnabled = true
    private set

  fun setSfxEnabled(enabled: Boolean) {
    sfxEnabled = enabled
    persist()
    refresh()
  }

  // R13: music toggle.
  var musicEnabled = true
    private set

  fun setMusicEnabled(enabled: Boolean) {
    musicEnabled = enabled
    if (!enabled) music.pause() else if (_state.value == GameState.Playing) music.start()
    persist()
    refresh()
  }

  // R8: ghost visibility.
  var ghostEnabled = true
    private set

  fun setGhostEnabled(enabled: Boolean) {
    ghostEnabled = enabled
    persist()
    refresh()
  }

  // R18: 7-bag applies to the next new game.
  var bagEnabled = false
    private set

  fun setBagEnabled(enabled: Boolean) {
    bagEnabled = enabled
    persist()
    refresh()
  }

  // R23: gravity speed as a percent — 100 Normal, 75 Easy, 50 Cozy.
  var speedPct = 100
    private set

  fun setSpeed(pct: Int) {
    require(pct in listOf(100, 75, 50))
    speedPct = pct
    persist()
    refresh()
  }

  // R15: best score.
  var bestScore = 0
    private set

  private fun persist() {
    prefs.save(PrefsState(bestScore, ghostEnabled, sfxEnabled, musicEnabled, bagEnabled, speedPct))
  }

  init {
    // R16: persisted toggles apply before anything starts.
    ghostEnabled = loadedPrefs.ghost
    sfxEnabled = loadedPrefs.sfx
    musicEnabled = loadedPrefs.music
    bagEnabled = loadedPrefs.bag
    speedPct = loadedPrefs.speed // R23
    bestScore = loadedPrefs.bestScore
    game.spawn()
    // R20: launch paused — the overlay is the settings screen; resume() starts play + music.
    _state.value = GameState.Paused
    refresh()
  }

  // R15 + R18: a fresh game applies the bag setting.
  fun newGame() {
    tickJob?.cancel()
    game = Game(useBag = bagEnabled)
    _state.value = GameState.Playing
    game.spawn()
    if (musicEnabled) music.start()
    startTick()
    refresh()
  }

  private fun startTick() {
    tickJob = tickScope.launch {
      while (_state.value == GameState.Playing) {
        delay(game.tickIntervalMs * 100L / speedPct) // R23: speed scales gravity only
        val pieceBefore = game.piece
        val linesBefore = game.lines
        val levelBefore = game.level
        game.tick()
        onPieceLocked(pieceBefore, linesBefore, levelBefore)
        if (game.isOver) {
          _state.value = GameState.GameOver
          if (sfxEnabled) sound.gameOver()
          music.pause()
          // R15: save the best score when a game ends.
          if (game.score > bestScore) bestScore = game.score
          persist()
        }
        refresh()
      }
    }
  }

  // R7: after a lock the next piece spawns immediately (game-over spawn overlap still applies).
  private fun spawnAfterLock() {
    if (!game.isOver && game.piece == null) game.spawn()
  }

  // R12 + R14: a locked piece plays lock/clear sound and buzzes, then the next piece spawns.
  // R13: a level raise nudges the music rate.
  private fun onPieceLocked(pieceBefore: Piece?, linesBefore: Int, levelBefore: Int) {
    if (pieceBefore == null || game.piece != null) return
    if (sfxEnabled) {
      if (game.lines > linesBefore) sound.clear() else sound.lock()
      sound.buzz()
    }
    if (game.level > levelBefore && musicEnabled) music.setRate(musicRate(game.level))
    spawnAfterLock()
  }

  // R11 + R19: pausing stops the loop and the music; only an explicit resume() restarts them.
  fun pause() {
    if (_state.value != GameState.Playing) return
    _state.value = GameState.Paused
    tickJob?.cancel()
    music.pause()
    refresh()
  }

  // R18: discard the run into the pre-game settings state — paused, unspawned, mode selectable.
  fun configureNewGame() {
    tickJob?.cancel()
    game = Game(useBag = bagEnabled)
    _state.value = GameState.Paused
    music.pause()
    refresh()
  }

  fun resume() {
    if (_state.value != GameState.Paused) return
    _state.value = GameState.Playing
    if (musicEnabled) music.start()
    startTick()
    refresh()
  }

  // R9: input routes only while playing.
  fun move(dx: Int) {
    if (_state.value == GameState.Playing) {
      game.move(dx)
      if (sfxEnabled) sound.move()
    }
    refresh()
  }

  fun rotate() {
    if (_state.value == GameState.Playing) {
      game.rotate()
      if (sfxEnabled) sound.rotate()
    }
    refresh()
  }

  fun softDrop() {
    if (_state.value == GameState.Playing) game.softDrop()
    refresh()
  }

  fun hardDrop() {
    if (_state.value == GameState.Playing) {
      val pieceBefore = game.piece
      val linesBefore = game.lines
      val levelBefore = game.level
      game.hardDrop()
      onPieceLocked(pieceBefore, linesBefore, levelBefore) // spawns the next piece
    }
    refresh()
  }
}
