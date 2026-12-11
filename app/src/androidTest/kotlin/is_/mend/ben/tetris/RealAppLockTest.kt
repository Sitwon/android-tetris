package is_.mend.ben.tetris

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Regression: the real app (with AndroidSoundSink + Vibrator) must survive a piece lock —
// Vibrator.vibrate needs android.permission.VIBRATE in the manifest.
@RunWith(AndroidJUnit4::class)
class RealAppLockTest {
  @get:Rule
  val rule = createAndroidComposeRule<MainActivity>()

  @Test
  fun appSurvivesPieceLock() {
    rule.waitForIdle()
    rule.onNodeWithContentDescription("Resume").performClick() // R20: launches paused
    rule.waitForIdle()
    rule.onNodeWithContentDescription("Hard drop").performClick()
    rule.waitForIdle()
    rule.waitForIdle()
    rule.onNodeWithContentDescription("Hard drop").assertExists() // app is still alive
  }
}
