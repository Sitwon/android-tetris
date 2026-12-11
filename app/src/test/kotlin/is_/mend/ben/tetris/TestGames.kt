package is_.mend.ben.tetris

import kotlin.random.Random

// Shared test helpers for the unit test source set.

// Find a seed whose spawn sequence starts with the given types.
internal fun seedFor(vararg types: PieceType, limit: Int = 20000): Int {
  for (seed in 0 until limit) {
    val game = Game(Random(seed))
    var ok = true
    for (t in types) {
      game.spawn()
      if (game.piece!!.type != t) {
        ok = false
        break
      }
    }
    if (ok) return seed
  }
  error("no seed produced $types")
}

// Four-line clear: fill rows 16–19 except column 9, then drop a vertical I into column 9.
internal fun clearFourLinesWithI(game: Game) {
  for (row in 16..19) for (col in 0 until 9) game.board.cells[row * 10 + col] = 1
  game.rotate() // vertical I
  repeat(3) { game.move(1) } // column 9
  game.hardDrop()
}
