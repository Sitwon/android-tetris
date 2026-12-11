package is_.mend.ben.tetris.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.composed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGestures
import is_.mend.ben.tetris.GameState
import is_.mend.ben.tetris.GameViewModel
import is_.mend.ben.tetris.PieceType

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

// R17: HUD with score / level / lines, plus the pause button. Reads `version` so it recomposes with the game.
@Composable
fun Hud(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  viewModel.version
  Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
    Text(text = "Score ${viewModel.game.score}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Level ${viewModel.game.level}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Lines ${viewModel.game.lines}", style = MaterialTheme.typography.titleMedium)
    ControlButton("⏸", "Pause") { viewModel.pause() }
  }
}

// N2: the whole board is one Canvas draw — grid, locked cells, ghost, falling piece.
@Composable
fun BoardCanvas(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  viewModel.version
  val game = viewModel.game
  Canvas(modifier) {
    val cellW = size.width / game.board.width
    val cellH = size.height / game.board.height
    val cell = minOf(cellW, cellH)
    val boardW = cell * game.board.width
    val boardH = cell * game.board.height
    val left = (size.width - boardW) / 2
    val top = (size.height - boardH) / 2

    drawRect(color = Color(0xFF101010), topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(boardW, boardH))

    // grid lines
    for (c in 0..game.board.width) {
      drawLine(Color(0xFF2A2A2A), Offset(left + c * cell, top), Offset(left + c * cell, top + boardH))
    }
    for (r in 0..game.board.height) {
      drawLine(Color(0xFF2A2A2A), Offset(left, top + r * cell), Offset(left + boardW, top + r * cell))
    }

    // locked cells
    for (i in game.board.cells.indices) {
      if (game.board.cells[i] == 0) continue
      val cx = i % game.board.width
      val cy = i / game.board.width
      drawRect(
        color = CELL_COLORS[game.board.cells[i]],
        topLeft = Offset(left + cx * cell + 1, top + cy * cell + 1),
        size = androidx.compose.ui.geometry.Size(cell - 2, cell - 2),
      )
    }

    val ghost = game.ghost()
    val piece = game.piece
    if (piece != null) {
      if (ghost != null && viewModel.ghostEnabled) { // R8: ghost shown only when enabled
        for ((gx, gy) in ghost.cells) {
          drawRect(
            color = CELL_COLORS[ghost.type.ordinal + 1].copy(alpha = 0.25f),
            topLeft = Offset(left + gx * cell + 2, top + gy * cell + 2),
            size = androidx.compose.ui.geometry.Size(cell - 4, cell - 4),
          )
        }
      }
      for ((px, py) in piece.cells) {
        drawRect(
          color = CELL_COLORS[piece.type.ordinal + 1],
          topLeft = Offset(left + px * cell + 1, top + py * cell + 1),
          size = androidx.compose.ui.geometry.Size(cell - 2, cell - 2),
        )
      }
    }
  }
}

@Composable
fun GameScreen(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.state.collectAsState()
  Column(modifier.fillMaxSize().padding(8.dp)) {
    Hud(viewModel, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    Box(
      Modifier
        .fillMaxWidth()
        .weight(1f)
        .aspectRatio(1f / 2f),
    ) {
      BoardCanvas(
        viewModel,
        Modifier
          .fillMaxSize()
          .testTag("board")
          .gestures(viewModel),
      )
      if (state == GameState.Paused) PausedOverlay(viewModel)
      if (state == GameState.GameOver) GameOverDialog(viewModel)
    }
    Controls(viewModel, Modifier.fillMaxWidth())
  }
}

// R11: paused board shows an overlay with resume + settings; R15: game over shows a dialog.
@Composable
private fun PausedOverlay(viewModel: GameViewModel) {
  Box(
    Modifier.fillMaxSize().background(Color(0x99000000)),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(text = "Paused", color = Color.White, style = MaterialTheme.typography.headlineMedium)
      Spacer(Modifier.height(16.dp))
      ControlButton("▶", "Resume") { viewModel.resume() }
      Spacer(Modifier.height(24.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MenuToggle("Ghost", viewModel.ghostEnabled) { viewModel.setGhostEnabled(it) }
        MenuToggle("SFX", viewModel.sfxEnabled) { viewModel.setSfxEnabled(it) }
      }
      Spacer(Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MenuToggle("Music", viewModel.musicEnabled) { viewModel.setMusicEnabled(it) }
        MenuToggle("7-bag", viewModel.bagEnabled) { viewModel.setBagEnabled(it) }
      }
    }
  }
}

@Composable
private fun MenuToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text = label, color = Color.White)
    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.semantics { contentDescription = label })
  }
}

// R15: the game-over dialog shows score + best; restart is explicit.
@Composable
private fun GameOverDialog(viewModel: GameViewModel) {
  AlertDialog(
    onDismissRequest = {},
    title = { Text(text = "Game over") },
    text = { Text(text = "Score ${viewModel.game.score} · Best ${viewModel.bestScore}") },
    confirmButton = {
      Button(onClick = { viewModel.newGame() }) { Text(text = "New game") }
    },
  )
}

// R10: gestures on the board area only — horizontal drag moves, slow downward drag soft-drops,
// fast downward fling hard-drops, tap rotates.
private fun Modifier.gestures(viewModel: GameViewModel): Modifier = composed {
  val game = viewModel.game
  val drag = pointerInput(Unit) {
    var startAt = 0L
    var accX = 0f
    var accY = 0f
    var softDropped = false
    detectDragGestures(
      onDragStart = {
        startAt = System.currentTimeMillis()
        accX = 0f
        accY = 0f
        softDropped = false
      },
      onDrag = { change, amount ->
        change.consume()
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
        if (System.currentTimeMillis() - startAt > 250) {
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
        if (!softDropped && accY >= cellPx && System.currentTimeMillis() - startAt <= 250) {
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

// R9: button row.
@Composable
fun Controls(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly) {
    ControlButton("←", "Move left") { viewModel.move(-1) }
    ControlButton("⟳", "Rotate") { viewModel.rotate() }
    ControlButton("→", "Move right") { viewModel.move(1) }
    ControlButton("↓", "Soft drop") { viewModel.softDrop() }
    ControlButton("⤓", "Hard drop") { viewModel.hardDrop() }
  }
}

@Composable
private fun ControlButton(label: String, description: String, onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.surfaceVariant)
      .clickable(onClick = onClick)
      .semantics { contentDescription = description }
      .padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.titleLarge)
  }
}
