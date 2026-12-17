package is_.mend.ben.tetris.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import is_.mend.ben.tetris.GameState
import is_.mend.ben.tetris.GameUiState
import is_.mend.ben.tetris.GameViewModel

// Classic NES-ish palette, one color per piece (index = type ordinal + 1).
private val CELL_COLORS =
  listOf(
    Color(0xFF202020), // 0 = empty cell background
    Color(0xFF00EEEE), // I — cyan
    Color(0xFFEEEE00), // O — yellow
    Color(0xFFBB66FF), // T — purple
    Color(0xFF33CC33), // S — green
    Color(0xFFEE3333), // Z — red
    Color(0xFF3366EE), // J — blue
    Color(0xFFEE9922), // L — orange
  )

// R17: HUD with score / level / lines, plus the pause button. Renders from the uiState snapshot.
@Composable
fun Hud(viewModel: GameViewModel, ui: GameUiState, modifier: Modifier = Modifier) {
  Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
    Text(text = "Score ${ui.score}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Level ${ui.level}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Lines ${ui.lines}", style = MaterialTheme.typography.titleMedium)
    // R22: next-piece preview — spawn shape, centered in a fixed 4×2-cell window.
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(text = "Next", style = MaterialTheme.typography.labelSmall)
      Canvas(modifier = Modifier.size(32.dp)) {
        val type = ui.nextPiece ?: return@Canvas
        val shape = type.spawnShape
        val color = CELL_COLORS[type.ordinal + 1]
        val cols = shape.maxOf { it.first } - shape.minOf { it.first } + 1
        val rows = shape.maxOf { it.second } - shape.minOf { it.second } + 1
        val cell = minOf(size.width / 4, size.height / 2)
        val left = (size.width - cols * cell) / 2
        val top = (size.height - rows * cell) / 2
        for ((cx, cy) in shape) {
          drawRect(
            color = color,
            topLeft = Offset(left + (cx - shape.minOf { it.first }) * cell + 1, top + (cy - shape.minOf { it.second }) * cell + 1),
            size = Size(cell - 2, cell - 2),
          )
        }
      }
    }
    ControlButton("⏸", "Pause") { viewModel.pause() }
  }
}

// N2: the whole board is one Canvas draw — grid, locked cells, ghost, falling piece.
// Reads only the immutable snapshot; every uiState emission invalidates the draw.
@Composable
fun BoardCanvas(ui: GameUiState, modifier: Modifier = Modifier) {
  // R21: flash + fade the cleared rows on each clear event.
  val flash = remember(ui.clearFx) { Animatable(if (ui.clearedRows.isEmpty()) 0f else 1f) }
  LaunchedEffect(ui.clearFx) {
    if (ui.clearedRows.isNotEmpty()) flash.animateTo(0f, tween(durationMillis = 180))
  }
  Canvas(modifier) {
    val cell = minOf(size.width / 10, size.height / 20)
    val boardW = cell * 10
    val boardH = cell * 20
    val left = (size.width - boardW) / 2
    val top = (size.height - boardH) / 2

    drawRect(color = Color(0xFF101010), topLeft = Offset(left, top), size = Size(boardW, boardH))

    for (c in 0..10) {
      drawLine(Color(0xFF2A2A2A), Offset(left + c * cell, top), Offset(left + c * cell, top + boardH))
    }
    for (r in 0..20) {
      drawLine(Color(0xFF2A2A2A), Offset(left, top + r * cell), Offset(left + boardW, top + r * cell))
    }

    for (i in ui.board.indices) {
      if (ui.board[i] == 0) continue
      drawRect(
        color = CELL_COLORS[ui.board[i]],
        topLeft = Offset(left + (i % 10) * cell + 1, top + (i / 10) * cell + 1),
        size = Size(cell - 2, cell - 2),
      )
    }

    // R21: white flash over the rows that just cleared, fading out
    if (flash.value > 0f) {
      for (row in ui.clearedRows) {
        drawRect(
          color = Color.White.copy(alpha = 0.85f * flash.value),
          topLeft = Offset(left, top + row * cell),
          size = Size(boardW, cell),
        )
      }
    }

    // R8: ghost = dim copy at the lowest valid Y (null in the snapshot when disabled)
    val pieceColor = ui.pieceType?.let { CELL_COLORS[it.ordinal + 1] }
    if (pieceColor != null && ui.ghostCells != null) {
      for ((gx, gy) in ui.ghostCells) {
        drawRect(
          color = pieceColor.copy(alpha = 0.25f),
          topLeft = Offset(left + gx * cell + 2, top + gy * cell + 2),
          size = Size(cell - 4, cell - 4),
        )
      }
    }

    if (pieceColor != null && ui.pieceCells != null) {
      for ((px, py) in ui.pieceCells) {
        drawRect(
          color = pieceColor,
          topLeft = Offset(left + px * cell + 1, top + py * cell + 1),
          size = Size(cell - 2, cell - 2),
        )
      }
    }
  }
}

// R10: gestures on the board area only — horizontal drag moves, slow downward drag soft-drops,
// fast downward fling hard-drops, tap rotates.
private fun Modifier.gestures(viewModel: GameViewModel): Modifier = composed {
  val game = viewModel.game
  val drag = pointerInput(Unit) {
    var startAt = 0L
    var lastEventAt = 0L
    var accX = 0f
    var accY = 0f
    var softDropped = false
    detectDragGestures(
      onDragStart = {
        startAt = 0L
        accX = 0f
        accY = 0f
        softDropped = false
      },
      onDrag = { change, amount ->
        change.consume()
        if (startAt == 0L) startAt = change.uptimeMillis // event time — faithful for real fingers and tests
        lastEventAt = change.uptimeMillis
        accX += amount.x
        accY += amount.y
        val cellPx = size.width / game.board.width
        while (accX >= cellPx) {
          viewModel.move(1)
          accX -= cellPx
        }
        while (accX <= -cellPx) {
          viewModel.move(-1)
          accX += cellPx
        }
        // slow drags soft-drop; fast ones stay pending for the fling check on release
        if (lastEventAt - startAt > 250) {
          while (accY >= cellPx) {
            viewModel.softDrop()
            accY -= cellPx
            softDropped = true
          }
        }
        if (accY <= -cellPx) accY = 0f
      },
      onDragEnd = {
        val cellPx = size.width / game.board.width
        // R10: hard drop only on a deliberate flick — fast AND far, not a casual swipe
        if (!softDropped && accY >= 2 * cellPx && lastEventAt - startAt <= 150) {
          viewModel.hardDrop()
        }
        accX = 0f
        accY = 0f
      },
    )
  }
  drag.pointerInput(Unit) {
    detectTapGestures { viewModel.rotate() }
  }
}

// R9: button row (soft drop lives on the slow downward drag gesture).
@Composable
fun Controls(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly) {
    ControlButton("←", "Move left") { viewModel.move(-1) }
    ControlButton("⟳", "Rotate") { viewModel.rotate() }
    ControlButton("→", "Move right") { viewModel.move(1) }
    ControlButton("⤓", "Hard drop") { viewModel.hardDrop() }
  }
}

@Composable
private fun ControlButton(label: String, description: String, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .sizeIn(minWidth = 56.dp, minHeight = 56.dp)
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .semantics { contentDescription = description }
      .padding(horizontal = 20.dp, vertical = 14.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.titleLarge)
  }
}

@Composable
fun GameScreen(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  val ui by viewModel.uiState.collectAsState()
  Column(
    modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.safeDrawing) // keep OS bars/cutouts off functional areas
      .padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Hud(viewModel, ui, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    Spacer(Modifier.height(8.dp))
    Box(
      Modifier
        .weight(1f, fill = false) // shrink to the 10:20 board aspect; never overlap the controls
        .aspectRatio(1f / 2f),
    ) {
      BoardCanvas(
        ui,
        Modifier
          .fillMaxSize()
          .testTag("board")
          .gestures(viewModel),
      )
      if (ui.state == GameState.Paused) PausedOverlay(viewModel, ui)
      if (ui.state == GameState.GameOver) GameOverDialog(viewModel, ui)
    }
    Spacer(Modifier.height(8.dp))
    Controls(viewModel, Modifier.fillMaxWidth())
  }
}

// R11: paused board shows an overlay with resume + settings; R15: game over shows a dialog.
@Composable
private fun PausedOverlay(viewModel: GameViewModel, ui: GameUiState) {
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000)),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = if (ui.canChangeBag) "New game" else "Paused",
        color = Color.White,
        style = MaterialTheme.typography.headlineMedium,
      )
      Spacer(Modifier.height(8.dp))
      Text(text = "Best ${ui.bestScore}", color = Color.White, style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(16.dp))
      // R18: pre-game screen starts the new game; otherwise resume the exact prior state.
      if (ui.canChangeBag) ControlButton("▶", "Start") { viewModel.newGame() }
      else ControlButton("▶", "Resume") { viewModel.resume() }
      Spacer(Modifier.height(24.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MenuToggle("Ghost", ui.ghostEnabled) { viewModel.setGhostEnabled(it) }
        MenuToggle("SFX", ui.sfxEnabled) { viewModel.setSfxEnabled(it) }
      }
      Spacer(Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MenuToggle("Music", ui.musicEnabled) { viewModel.setMusicEnabled(it) }
        // R18: shows the preference (== the running game's mode while locked); editable
        // only pre-game, where the pref is exactly what Start will use.
        MenuToggle("7-bag", ui.bagEnabled, enabled = ui.canChangeBag) { viewModel.setBagEnabled(it) }
      }
      // R23: speed cycles Normal → Easy → Cozy → Normal; applies to the running game.
      Spacer(Modifier.height(12.dp))
      ControlButton(speedLabel(ui.speedPct), "Speed") {
        viewModel.setSpeed(nextSpeed(ui.speedPct))
      }
      if (!ui.canChangeBag) { // R18: state the lock so the toggle's inertness is not a mystery
        Spacer(Modifier.height(8.dp))
        Text(
          text = "7-bag applies to new games",
          color = Color.White.copy(alpha = 0.7f),
          style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(16.dp))
        ControlButton("↻", "New game") { viewModel.configureNewGame() }
      }
    }
  }
}

@Composable
private fun MenuToggle(
  label: String,
  checked: Boolean,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text = label, color = Color.White)
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      modifier = Modifier.semantics { contentDescription = label },
    )
  }
}

// R15: the game-over dialog shows score + best; restart is explicit.
@Composable
private fun GameOverDialog(viewModel: GameViewModel, ui: GameUiState) {
  AlertDialog(
    onDismissRequest = {},
    title = { Text(text = "Game over") },
    text = { Text(text = "Score ${ui.score} · Best ${ui.bestScore}") },
    confirmButton = {
      Button(onClick = { viewModel.configureNewGame() }) { Text(text = "New game") } // R18: settings first
    },
  )
}

// R23: speed setting label and cycle order (100 → 75 → 50 → 100).
internal fun speedLabel(pct: Int): String = when (pct) {
  75 -> "Speed: Easy"
  50 -> "Speed: Cozy"
  else -> "Speed: Normal"
}

internal fun nextSpeed(pct: Int): Int = when (pct) {
  100 -> 75
  75 -> 50
  else -> 100
}
