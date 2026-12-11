package is_.mend.ben.tetris

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import is_.mend.ben.tetris.ui.GameScreen
import is_.mend.ben.tetris.ui.theme.TetrisTheme

class MainActivity : ComponentActivity() {
  val gameViewModel: GameViewModel by viewModels {
    viewModelFactory {
      initializer {
        GameViewModel(
          sound = AndroidSoundSink(applicationContext),
          music = AndroidMusic(),
          prefs = SharedPrefsStore(applicationContext),
        )
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      TetrisTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          GameScreen(viewModel = gameViewModel)
        }
      }
    }
  }

  // R19: losing foreground visibility auto-pauses; resume stays explicit.
  override fun onStop() {
    super.onStop()
    gameViewModel.pause()
  }
}
