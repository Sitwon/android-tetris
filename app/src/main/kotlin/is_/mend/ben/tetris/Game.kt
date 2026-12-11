package is_.mend.ben.tetris

// R1: 10x20 board. N3: pure Kotlin — no Android imports.
class Game {
  val board = Board(width = 10, height = 20)
}

class Board(val width: Int, val height: Int)
