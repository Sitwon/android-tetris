package is_.mend.ben.tetris.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

// R17: HUD with score / level / lines. Reads `version` so it recomposes with the game.
@Composable
fun Hud(viewModel: GameViewModel, modifier: Modifier = Modifier) {
  viewModel.version
  Row(modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly) {
    Text(text = "Score ${viewModel.game.score}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Level ${viewModel.game.level}", style = MaterialTheme.typography.titleMedium)
    Text(text = "Lines ${viewModel.game.lines}", style = MaterialTheme.typography.titleMedium)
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
      if (ghost != null) { // R8: ghost = dim copy at the lowest valid Y (toggle lands with item 17)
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
  Column(modifier.fillMaxSize().padding(8.dp)) {
    Hud(viewModel, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    BoardCanvas(viewModel, Modifier.fillMaxWidth().weight(1f).aspectRatio(1f / 2f))
  }
}
