package is_.mend.ben.tetris

import android.app.Activity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

// R19: losing foreground visibility auto-pauses; there is no auto-resume.
@RunWith(AndroidJUnit4::class)
class LifecycleAutoPauseTest {
  @get:Rule
  val rule = createAndroidComposeRule<MainActivity>()

  @Test
  fun onStopAutoPausesAndStaysPaused() {
    rule.waitForIdle()
    rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED) // triggers ON_STOP
    rule.onNodeWithText("Paused").assertExists()
    rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED) // returning to the app
    rule.onNodeWithText("Paused").assertExists() // still paused — resume is explicit
  }
}
