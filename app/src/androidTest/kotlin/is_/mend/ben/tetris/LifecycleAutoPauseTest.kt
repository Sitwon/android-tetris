package is_.mend.ben.tetris

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

// R19: losing foreground visibility auto-pauses; there is no auto-resume.
@RunWith(AndroidJUnit4::class)
class LifecycleAutoPauseTest {
  @Test
  fun onStopAutoPausesAndStaysPaused() {
    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.moveToState(Lifecycle.State.CREATED) // triggers ON_STOP (home-button-like)
      scenario.onActivity { assertEquals(GameState.Paused, it.gameViewModel.state.value) }
      scenario.moveToState(Lifecycle.State.RESUMED) // returning to the app
      scenario.onActivity { assertEquals(GameState.Paused, it.gameViewModel.state.value) } // no auto-resume
    }
  }
}
