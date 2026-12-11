package is_.mend.ben.tetris

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import is_.mend.ben.tetris.ui.GameScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// R17: HUD shows score / level / lines at all times.
@RunWith(AndroidJUnit4::class)
class GameScreenTest {
  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun hudShowsScoreLevelLines() {
    composeRule.setContent { GameScreen(GameViewModel()) }
    composeRule.onNodeWithText("Score 0").assertExists()
    composeRule.onNodeWithText("Level 1").assertExists()
    composeRule.onNodeWithText("Lines 0").assertExists()
  }
}
