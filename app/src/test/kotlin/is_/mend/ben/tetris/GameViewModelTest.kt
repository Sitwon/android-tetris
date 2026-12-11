package is_.mend.ben.tetris

import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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
}
