package is_.mend.ben.tetris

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
    val viewModel = GameViewModel(scope = backgroundScope)
    val y0 = viewModel.game.piece!!.y
    advanceTimeBy(600) // level 1 interval is 550 ms
    runCurrent()
    assertEquals(y0 + 1, viewModel.game.piece!!.y)
  }

  // R11: pause stops the loop; resume continues with the exact prior state.
  @Test
  fun pauseStopsAndResumeContinues() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope)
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
    val viewModel = GameViewModel(scope = backgroundScope)
    val x0 = viewModel.game.piece!!.x
    viewModel.move(-1)
    assertEquals(x0 - 1, viewModel.game.piece!!.x)
  }

  // R7 + R11: the loop notices game over and flips the state.
  @Test
  fun gameOverFlipsState() = runTest {
    val viewModel = GameViewModel(scope = backgroundScope)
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
    val viewModel = GameViewModel(scope = backgroundScope)
    viewModel.hardDrop()
    assertTrue(viewModel.game.board.cells.any { it != 0 })
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(false, viewModel.game.isOver)
    assertEquals(false, viewModel.game.piece == null) // a new piece must be falling
  }

  // shortcut: duplicate of GameTest.seedFor — private to that class, fine to keep in sync
  private fun seedFor(vararg types: PieceType, limit: Int = 20000): Int {
    for (seed in 0 until limit) {
      val game = Game(Random(seed))
      var ok = true
      for (t in types) {
        game.spawn()
        if (game.piece!!.type != t) {
          ok = false
          break
        }
      }
      if (ok) return seed
    }
    error("no seed produced $types")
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
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound)
    viewModel.move(-1)
    viewModel.rotate()
    assertTrue("move" in sound.played)
    assertTrue("rotate" in sound.played)
  }

  // R12 + R14: a piece lock plays the lock sound and buzzes.
  @Test
  fun lockRoutesSoundAndBuzz() = runTest {
    val sound = FakeSoundSink()
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound)
    viewModel.hardDrop()
    assertTrue("lock" in sound.played)
    assertTrue("buzz" in sound.played)
  }

  // R12 + R14: a line clear plays the clear sound (not the lock sound) and buzzes.
  @Test
  fun clearRoutesSoundAndBuzz() = runTest {
    val sound = FakeSoundSink()
    val game = Game(Random(seedFor(PieceType.I)))
    val viewModel = GameViewModel(scope = backgroundScope, game = game, sound = sound)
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
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound)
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
    val viewModel = GameViewModel(scope = backgroundScope, sound = sound)
    viewModel.setSfxEnabled(false)
    viewModel.move(-1)
    assertEquals(emptyList<String>(), sound.played)
  }
}
