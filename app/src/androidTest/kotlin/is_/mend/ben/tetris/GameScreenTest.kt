package is_.mend.ben.tetris

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import is_.mend.ben.tetris.ui.GameScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

// R17: HUD shows score / level / lines at all times.
@RunWith(AndroidJUnit4::class)
class GameScreenTest {
  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var viewModel: GameViewModel

  private fun setScreen(game: Game = Game(Random(seedFor(PieceType.T)))) {
    // R20: the app launches paused; gameplay tests resume first.
    viewModel = GameViewModel(initialGame = game).also { it.resume() }
    composeRule.setContent { GameScreen(viewModel) }
  }

  // shortcut: duplicate of GameTest.seedFor (unit and androidTest source sets can't share code), fine to keep in sync
  private fun seedFor(type: PieceType): Int {
    for (seed in 0 until 1000) {
      val game = Game(Random(seed))
      game.spawn()
      if (game.piece!!.type == type) return seed
    }
    error("no seed produced $type")
  }

  @Test
  fun hudShowsScoreLevelLines() {
    composeRule.setContent { GameScreen(GameViewModel()) }
    composeRule.onNodeWithText("Score 0").assertExists()
    composeRule.onNodeWithText("Level 1").assertExists()
    composeRule.onNodeWithText("Lines 0").assertExists()
  }

  // R22: the HUD previews the upcoming piece beside the stats.
  @Test
  fun hudShowsNextPiecePreview() {
    composeRule.setContent { GameScreen(GameViewModel()) }
    composeRule.onNodeWithText("Next").assertExists()
  }

  // R9: buttons route input while playing.
  @Test
  fun leftRightButtonsMovePiece() {
    setScreen()
    val x0 = viewModel.game.piece!!.x
    composeRule.onNodeWithContentDescription("Move left").performClick()
    assertEquals(x0 - 1, viewModel.game.piece!!.x)
    composeRule.onNodeWithContentDescription("Move right").performClick()
    assertEquals(x0, viewModel.game.piece!!.x)
  }

  // R9: hard-drop button locks the piece; a new one spawns.
  @Test
  fun hardDropButtonLocksAndSpawns() {
    setScreen()
    composeRule.onNodeWithContentDescription("Hard drop").performClick()
    composeRule.waitForIdle()
    assertTrue(viewModel.game.board.cells.any { it != 0 })
    assertEquals(false, viewModel.game.piece == null)
    assertTrue(viewModel.game.score > 0)
  }

  // R10: horizontal drag moves the piece (a full-width swipe moves several cells).
  @Test
  fun horizontalDragMovesPiece() {
    setScreen()
    val x0 = viewModel.game.piece!!.x
    composeRule.onNodeWithTag("board").performTouchInput { swipeRight() }
    composeRule.waitForIdle()
    assertTrue(viewModel.game.piece!!.x > x0)
  }

  // R10: tap rotates.
  @Test
  fun tapRotatesPiece() {
    setScreen() // seeded T piece
    composeRule.onNodeWithTag("board").performClick()
    composeRule.waitForIdle()
    assertEquals(1, viewModel.game.piece!!.rotation)
  }

  // R10: fast downward fling = hard drop (deliberate flick: ≤150 ms and ≥2 cells).
  @Test
  fun fastFlingHardDrops() {
    setScreen()
    composeRule.onNodeWithTag("board").performTouchInput { swipeDown(durationMillis = 100) }
    composeRule.waitForIdle()
    assertTrue(viewModel.game.board.cells.any { it != 0 })
    assertTrue(viewModel.game.score >= 2)
  }

  // R10: a slow (≥300 ms) downward drag must NOT hard drop (desensitivity guard).
  @Test
  fun mediumSwipeDoesNotHardDrop() {
    setScreen()
    composeRule.onNodeWithTag("board").performTouchInput {
      down(center)
      advanceEventTime(150)
      moveTo(center + Offset(0f, visibleSize.height / 4f))
      advanceEventTime(150)
      moveTo(center + Offset(0f, visibleSize.height / 2f))
      up()
    }
    composeRule.waitForIdle()
    assertEquals(0, viewModel.game.board.cells.count { it != 0 }) // nothing locked
    assertEquals(false, viewModel.game.piece == null)
  }

  // R10: slow downward drag = soft drop.
  @Test
  fun slowDragSoftDrops() {
    setScreen()
    composeRule.onNodeWithTag("board").performTouchInput { swipeDown(durationMillis = 2000) }
    composeRule.waitForIdle()
    assertTrue(viewModel.game.score >= 5)
    assertEquals(false, viewModel.game.piece == null) // still falling, not hard-dropped
  }

  // R11: pause via button shows the overlay; resume restores the exact prior state.
  @Test
  fun pauseButtonAndResumeRestoreState() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Paused").assertExists()
    assertEquals(GameState.Paused, viewModel.state.value)
    val cells = viewModel.game.piece!!.cells
    composeRule.onNodeWithContentDescription("Resume").performClick()
    composeRule.waitForIdle()
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(cells, viewModel.game.piece!!.cells)
  }

  // R8 + R16: the ghost toggle in the pause menu flips the setting.
  @Test
  fun pauseMenuGhostToggleRoutes() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("Ghost").performClick()
    composeRule.waitForIdle()
    assertEquals(false, viewModel.ghostEnabled)
  }

  // R15: game over shows the dialog with score + best; New game goes to the
  // settings screen (R18), where Start begins the new game.
  @Test
  fun gameOverDialogShowsAndRestarts() {
    setScreen(game = Game(Random(seedFor(PieceType.O))))
    for (row in 0..1) for (col in 3..6) viewModel.game.board.cells[row * 10 + col] = 1
    viewModel.game.spawn()
    composeRule.waitUntil(5000) { viewModel.state.value == GameState.GameOver }
    composeRule.onNodeWithText("Game over").assertExists()
    composeRule.onNodeWithText("New game").performClick()
    composeRule.waitForIdle()
    assertEquals(GameState.Paused, viewModel.state.value)
    composeRule.onNodeWithContentDescription("Start").performClick()
    composeRule.waitForIdle()
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(false, viewModel.game.piece == null)
  }

  // R18: mid-run the 7-bag toggle is locked to the running game's mode.
  @Test
  fun pauseMenuBagToggleLockedMidRun() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("7-bag").assertIsNotEnabled()
  }

  // R18: the pause menu offers New game → settings screen with an unlocked
  // mode toggle and a Start button.
  @Test
  fun pauseMenuNewGameGoesToSettings() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("New game").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("7-bag").assertIsEnabled()
    composeRule.onNodeWithContentDescription("Start").performClick()
    composeRule.waitForIdle()
    assertEquals(GameState.Playing, viewModel.state.value)
    assertEquals(false, viewModel.game.piece == null)
  }

  // R18: on the new-game screen the 7-bag toggle visually reflects taps — it shows
  // the preference that Start will use.
  @Test
  fun configureScreenBagToggleReflectsTap() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("New game").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("7-bag").assertIsOn() // 7-bag is the default
    composeRule.onNodeWithContentDescription("7-bag").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithContentDescription("7-bag").assertIsOff()
  }

  // R23: the pause menu cycles the speed setting Normal → Easy → Cozy → Normal.
  @Test
  fun pauseMenuSpeedChipCycles() {
    setScreen()
    composeRule.onNodeWithContentDescription("Pause").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Speed: Normal").assertExists()
    composeRule.onNodeWithContentDescription("Speed").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Speed: Easy").assertExists()
    composeRule.onNodeWithContentDescription("Speed").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Speed: Cozy").assertExists()
    composeRule.onNodeWithContentDescription("Speed").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Speed: Normal").assertExists()
  }
}
