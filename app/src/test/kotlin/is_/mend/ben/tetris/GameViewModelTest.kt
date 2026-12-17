package is_.mend.ben.tetris

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameViewModelTest {
  // R2: the tick loop drops the piece at the level's interval.
  @Test
  fun tickingAdvancesGame() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    val y0 = viewModel.game.piece!!.y
    advanceTimeBy(600) // level 1 interval is 550 ms
    runCurrent()
    assertEquals(y0 + 1, viewModel.game.piece!!.y)
  }

  // R23: speed 50 halves the gravity rate — 600 ms (the normal interval) no longer drops.
  @Test
  fun speedSlowsTicksLive() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    viewModel.setSpeed(50) // Cozy: interval doubles to 1100 ms
    val y0 = viewModel.game.piece!!.y
    advanceTimeBy(600)
    runCurrent()
    assertEquals(y0, viewModel.game.piece!!.y) // no drop at the normal interval
    advanceTimeBy(600) // total 1200 ms > 1100 ms
    runCurrent()
    assertEquals(y0 + 1, viewModel.game.piece!!.y)
  }

  // R23: Easy slows the gravity rate by 25%.
  @Test
  fun easySpeedSlowsTicksBy25Percent() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    viewModel.setSpeed(75) // interval ×4/3 ≈ 733 ms
    val y0 = viewModel.game.piece!!.y
    advanceTimeBy(600)
    runCurrent()
    assertEquals(y0, viewModel.game.piece!!.y) // 600 < 733
    advanceTimeBy(600) // total 1200 > 733
    runCurrent()
    assertEquals(y0 + 1, viewModel.game.piece!!.y)
  }

  // R11: pause stops the loop; resume continues with the exact prior state.
  @Test
  fun pauseStopsAndResumeContinues() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    advanceTimeBy(600)
    runCurrent()
    assertEquals(1, viewModel.game.piece!!.y)
    viewModel.pause()
    assertEquals(GameState.Paused, viewModel.state.value)
    advanceTimeBy(5000)
    runCurrent()
    assertEquals(1, viewModel.game.piece!!.y) // no ticks while paused
    viewModel.resume()
    assertEquals(GameState.Playing, viewModel.state.value)
    advanceTimeBy(600)
    runCurrent()
    assertEquals(2, viewModel.game.piece!!.y) // ticks resume exactly where they stopped
  }

  // R9: input routes only while playing.
  @Test
  fun inputsNoOpWhenPaused() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope)
    viewModel.pause()
    val before = viewModel.game.piece!!.cells
    viewModel.move(-1)
    viewModel.rotate()
    viewModel.softDrop()
    viewModel.hardDrop()
    assertEquals(before, viewModel.game.piece!!.cells)
    assertEquals(0, viewModel.game.score)
  }

  @Test
  fun inputsWorkWhilePlaying() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    val x0 = viewModel.game.piece!!.x
    viewModel.move(-1)
    assertEquals(x0 - 1, viewModel.game.piece!!.x)
  }

  // R7 + R11: the loop notices game over and flips the state.
  @Test
  fun gameOverFlipsState() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    for (row in 0..1) for (col in 3..6) viewModel.game.board.cells[row * 10 + col] = 1
    viewModel.game.spawn()
    assertTrue(viewModel.game.isOver)
    advanceTimeBy(1000)
    runCurrent()
    assertEquals(GameState.GameOver, viewModel.state.value)
  }

  // After a lock the driver spawns the next piece (R7); otherwise the game would freeze.
  @Test
  fun hardDropSpawnsNextPiece() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    viewModel.hardDrop()
    assertTrue(viewModel.game.board.cells.any { it != 0 })
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(false, viewModel.game.isOver)
    assertEquals(false, viewModel.game.piece == null) // a new piece must be falling
  }

  private class FakeSoundSink : SoundSink {    val played = mutableListOf<String>()
    override fun move() { played += "move" }
    override fun rotate() { played += "rotate" }
    override fun lock() { played += "lock" }
    override fun clear() { played += "clear" }
    override fun gameOver() { played += "gameOver" }
    override fun buzz() { played += "buzz" }
  }

  // R12: input routes the move/rotate sounds.
  @Test
  fun inputsRouteSounds() = runTest {
    val sound = FakeSoundSink()
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound).play()
    viewModel.move(-1)
    viewModel.rotate()
    assertTrue("move" in sound.played)
    assertTrue("rotate" in sound.played)
  }

  // R12 + R14: a piece lock plays the lock sound and buzzes.
  @Test
  fun lockRoutesSoundAndBuzz() = runTest {
    val sound = FakeSoundSink()
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound).play()
    viewModel.hardDrop()
    assertTrue("lock" in sound.played)
    assertTrue("buzz" in sound.played)
  }

  // R12 + R14: a line clear plays the clear sound (not the lock sound) and buzzes.
  @Test
  fun clearRoutesSoundAndBuzz() = runTest {
    val sound = FakeSoundSink()
    val game = Game(Random(seedFor(PieceType.I)))
    val viewModel = GameViewModel(scope = backgroundScope, initialGame = game, sound = sound).play()
    for (row in 16..19) for (col in 0 until 9) game.board.cells[row * 10 + col] = 1
    game.rotate()
    repeat(3) { game.move(1) }
    viewModel.hardDrop()
    assertTrue("clear" in sound.played)
    assertTrue("lock" !in sound.played)
    assertTrue("buzz" in sound.played)
  }

  // R12: game over routes its sound via the tick loop.
  @Test
  fun gameOverRoutesSound() = runTest {
    val sound = FakeSoundSink()
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound).play()
    for (row in 0..1) for (col in 3..6) viewModel.game.board.cells[row * 10 + col] = 1
    viewModel.game.spawn()
    advanceTimeBy(1000)
    runCurrent()
    assertTrue("gameOver" in sound.played)
  }

  // R12: the SFX toggle silences routing.
  @Test
  fun sfxToggleSilencesRouting() = runTest {
    val sound = FakeSoundSink()
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound).play()
    viewModel.setSfxEnabled(false)
    viewModel.move(-1)
    assertEquals(emptyList<String>(), sound.played)
  }

  private class FakeMusicSink : MusicSink {
    val calls = mutableListOf<String>()
    val rates = mutableListOf<Float>()
    override fun start() { calls += "start" }
    override fun pause() { calls += "pause" }
    override fun setRate(rate: Float) { rates += rate }
  }

  // R13 + R20: music starts when play starts (the app launches paused).
  @Test
  fun musicStartsWithTheGame() = runTest {
    val music = FakeMusicSink()
    GameViewModel(scope = backgroundScope, music = music).play()
    assertTrue("start" in music.calls)
  }

  // R13 + R20: music pauses with the game and restarts on resume.
  @Test
  fun musicPausesWithGameAndResumes() = runTest {
    val music = FakeMusicSink()
    val viewModel = GameViewModel(scope = backgroundScope, music = music).play()
    viewModel.pause()
    viewModel.resume()
    assertTrue("pause" in music.calls)
    assertTrue(music.calls.count { it == "start" } == 2)
  }

  // R13: game over pauses the music.
  @Test
  fun gameOverPausesMusic() = runTest {
    val music = FakeMusicSink()
    val viewModel = GameViewModel(scope = backgroundScope, music = music).play()
    for (row in 0..1) for (col in 3..6) viewModel.game.board.cells[row * 10 + col] = 1
    viewModel.game.spawn()
    advanceTimeBy(1000)
    runCurrent()
    assertTrue("pause" in music.calls)
  }

  // R13: reaching level 2 raises the playback rate slightly.
  @Test
  fun levelUpRaisesMusicRate() = runTest {
    val music = FakeMusicSink()
    val game = Game(Random(seedFor(PieceType.I, PieceType.I, PieceType.O)))
    val viewModel = GameViewModel(scope = backgroundScope, initialGame = game, music = music).play()
    clearFourLinesWithI(game) // the init-spawned I
    viewModel.game.spawn() // I
    clearFourLinesWithI(game)
    viewModel.game.spawn() // O falls through the 4/5 gap, clears rows 18–19
    for (row in 16..19) for (col in 0 until 10) if (col < 4 || col > 5) game.board.cells[row * 10 + col] = 1
    viewModel.hardDrop()
    assertEquals(2, viewModel.game.level)
    assertEquals(listOf(musicRate(2)), music.rates)
  }

  // R13: the music toggle silences without stopping SFX.
  @Test
  fun musicToggleControlsRouting() = runTest {
    val music = FakeMusicSink()
    val viewModel = GameViewModel(scope = backgroundScope, music = music).play()
    viewModel.setMusicEnabled(false)
    assertTrue("pause" in music.calls)
    viewModel.setMusicEnabled(true)
    assertEquals(2, music.calls.count { it == "start" })
  }

  // R20: the app launches into the paused state; settings come before play.
  @Test
  fun launchesIntoPausedState() = runTest {
    val music = FakeMusicSink()
    val viewModel = GameViewModel(scope = backgroundScope, music = music)
    assertEquals(GameState.Paused, viewModel.state.value)
    assertEquals(false, viewModel.game.piece == null) // board visible behind the overlay
    assertEquals(emptyList<String>(), music.calls) // no music until an explicit resume
    viewModel.resume()
    assertEquals(GameState.Playing, viewModel.state.value)
    assertTrue("start" in music.calls)
  }

  // Most tests start play immediately; the app itself launches paused (R20).
  private fun GameViewModel.play(): GameViewModel = apply { resume() }

  // R18 + R16: 7-bag is the default on a fresh install.
  @Test
  fun defaultPrefsEnableSevenBag() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope)
    assertTrue(viewModel.bagEnabled)
  }

  private class FakePrefsStore(var state: PrefsState = PrefsState()) : PrefsStore {
    override fun load() = state
    override fun save(state: PrefsState) { this.state = state }
  }

  // R16: toggles and best score load from prefs; music respects the pref on resume.
  @Test
  fun loadedPrefsApply() = runTest {
    val music = FakeMusicSink()
    val store = FakePrefsStore(PrefsState(bestScore = 5, ghost = false, sfx = false, music = false, bag = true))
    val viewModel = GameViewModel(scope = backgroundScope, music = music, prefs = store)
    assertEquals(false, viewModel.sfxEnabled)
    assertEquals(false, viewModel.musicEnabled)
    assertEquals(false, viewModel.ghostEnabled)
    assertEquals(true, viewModel.bagEnabled)
    assertEquals(5, viewModel.bestScore)
    viewModel.resume()
    assertTrue("start" !in music.calls) // music off in prefs stays off
  }

  // R16: toggle changes persist immediately.
  @Test
  fun togglesPersist() = runTest {
    val store = FakePrefsStore()
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store)
    viewModel.setGhostEnabled(false)
    viewModel.setSfxEnabled(false)
    viewModel.setMusicEnabled(false)
    viewModel.setBagEnabled(true)
    assertEquals(false, store.state.ghost)
    assertEquals(false, store.state.sfx)
    assertEquals(false, store.state.music)
    assertEquals(true, store.state.bag)
  }

  // R23: the speed setting persists immediately and applies after restart.
  @Test
  fun speedPersistsAndLoads() = runTest {
    val store = FakePrefsStore()
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store).play()
    viewModel.setSpeed(50)
    assertEquals(50, store.state.speed)
    val restarted = GameViewModel(scope = backgroundScope, prefs = store).play()
    assertEquals(50, restarted.speedPct)
    val y0 = restarted.game.piece!!.y
    advanceTimeBy(600)
    runCurrent()
    assertEquals(y0, restarted.game.piece!!.y) // Cozy: 600 ms < the 1100 ms interval
  }

  // R15: the best score is saved when a game ends with a higher score.
  @Test
  fun bestScoreSavedOnGameOver() = runTest {
    val store = FakePrefsStore()
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store).play()
    viewModel.hardDrop() // earn some points
    val score = viewModel.game.score
    assertTrue(score > 0)
    for (row in 0..1) for (col in 3..6) viewModel.game.board.cells[row * 10 + col] = 1
    viewModel.game.spawn()
    advanceTimeBy(1000)
    runCurrent()
    assertEquals(GameState.GameOver, viewModel.state.value)
    assertEquals(score, store.state.bestScore)
  }

  // R18 + R15: new game starts fresh with the bag setting applied.
  @Test
  fun newGameResetsAndAppliesBag() = runTest {
    val store = FakePrefsStore(PrefsState(bag = true))
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store).play()
    viewModel.hardDrop() // put something on the board
    viewModel.newGame()
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(true, viewModel.game.useBag)
    assertEquals(0, viewModel.game.score)
    assertEquals(false, viewModel.game.isOver)
    assertTrue(viewModel.game.board.cells.all { it == 0 })
    assertEquals(false, viewModel.game.piece == null)
  }

  // The UI renders from uiState; mutations emit a fresh immutable snapshot.
  @Test
  fun uiStateReflectsHardDrop() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    val states = mutableListOf<GameUiState>()
    backgroundScope.launch { viewModel.uiState.collect { states += it } }
    runCurrent()
    viewModel.hardDrop()
    runCurrent()
    val latest = states.last()
    assertTrue(latest.board.any { it != 0 }) // locked cells
    assertTrue(latest.pieceCells != null) // next piece falling
    assertTrue(latest.ghostCells != null)
    assertTrue(latest.score > 0)
    assertEquals(GameState.Playing, latest.state)
  }

  // R22: the render snapshot carries the upcoming piece for the HUD preview.
  @Test
  fun uiStateCarriesNextPiece() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    assertEquals(viewModel.game.nextPiece, viewModel.uiState.value.nextPiece)
    viewModel.hardDrop() // locks and spawns the next piece
    assertEquals(viewModel.game.nextPiece, viewModel.uiState.value.nextPiece)
  }

  // R8: the ghost toggle is visible in the render snapshot.
  @Test
  fun uiStateReflectsGhostToggle() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope)
    val states = mutableListOf<GameUiState>()
    backgroundScope.launch { viewModel.uiState.collect { states += it } }
    runCurrent()
    viewModel.setGhostEnabled(false)
    runCurrent()
    assertEquals(null, states.last().ghostCells)
    assertEquals(false, states.last().ghostEnabled)
  }

  // R18: the toggle shows the RUNNING game's effective mode; a mid-run flip does not
  // change it — only the next new game applies the preference.
  @Test
  fun bagEffectiveMirrorsRunningGameAndChangesOnlyOnNewGame() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play() // prefs default: 7-bag
    assertEquals(true, viewModel.uiState.value.bagEffective)
    viewModel.setBagEnabled(false) // flip the preference mid-run
    assertEquals(true, viewModel.uiState.value.bagEffective) // running game unchanged
    viewModel.newGame() // starts with the preference
    assertEquals(false, viewModel.uiState.value.bagEffective)
  }

  // R18: the 7-bag toggle is locked while a game is in progress.
  @Test
  fun bagToggleLockedDuringGame() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    assertEquals(false, viewModel.uiState.value.canChangeBag)
  }

  // R18: the first launch's dealt game honors the loaded bag preference.
  @Test
  fun firstLaunchDealsGameWithBagPreference() = runTest {
    val store = FakePrefsStore(PrefsState(bag = true))
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store)
    assertEquals(true, viewModel.uiState.value.bagEffective)
  }

  // R18: starting a new game first presents a settings state — the run is discarded
  // into a pre-game screen (paused, unspawned) where the mode is freely selectable.
  @Test
  fun configureNewGameDiscardsRunIntoPreGame() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope).play()
    viewModel.hardDrop() // make the run non-trivial
    viewModel.configureNewGame()
    assertEquals(GameState.Paused, viewModel.state.value)
    assertEquals(null, viewModel.game.piece)
    assertEquals(0, viewModel.game.score)
    assertEquals(0, viewModel.game.lines)
    assertEquals(0, viewModel.game.board.cells.count { it != 0 })
    assertTrue(viewModel.uiState.value.canChangeBag) // mode freely selectable pre-game
    viewModel.newGame() // Start: plays normally and applies the preference
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(viewModel.bagEnabled, viewModel.uiState.value.bagEffective)
  }

  // R21: the render snapshot carries the cleared rows + event count for the flash animation.
  @Test
  fun uiStateCarriesClearEvent() = runTest {
    val game = Game(Random(seedFor(PieceType.I)))
    val viewModel = GameViewModel(scope = backgroundScope, initialGame = game).play()
    val states = mutableListOf<GameUiState>()
    backgroundScope.launch { viewModel.uiState.collect { states += it } }
    runCurrent()
    for (col in 0 until 9) game.board.cells[19 * 10 + col] = 1
    game.rotate()
    repeat(3) { game.move(1) }
    viewModel.hardDrop()
    runCurrent()
    val latest = states.last()
    assertEquals(listOf(19), latest.clearedRows)
    assertEquals(1, latest.clearFx)
  }

  // R15: the best score rides in the render snapshot (shown on the pause screen).
  @Test
  fun uiStateCarriesBestScore() = runTest {
    val store = FakePrefsStore(PrefsState(bestScore = 77))
    val viewModel = GameViewModel(scope = backgroundScope, prefs = store).play()
    runCurrent()
    assertEquals(77, viewModel.uiState.value.bestScore)
  }
}
