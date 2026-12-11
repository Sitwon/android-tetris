package is_.mend.ben.tetris

import kotlin.random.Random

// R1: 10x20 board. R18: pure random by default; useBag=true deals 7-bag. N3: pure Kotlin — no Android imports.
class Game(private val random: Random = Random.Default, useBag: Boolean = false) {
  val board = Board(width = 10, height = 20)

  private val useBag = useBag
  private val bag = ArrayDeque<PieceType>()

  var piece: Piece? = null
    private set

  fun spawn() {
    val type = if (useBag) {
      if (bag.isEmpty()) bag.addAll(PieceType.entries.shuffled(random))
      bag.removeFirst()
    } else {
      PieceType.entries[random.nextInt(PieceType.entries.size)]
    }
    val width = type.spawnShape.maxOf { it.first } - type.spawnShape.minOf { it.first } + 1
    piece = Piece(type, x = (board.width - width) / 2, y = 0)
  }

  // R2: gravity — one row per tick, stopped by collision.
  fun tick() {
    val current = piece ?: return
    val candidate = current.copy(y = current.y + 1)
    if (candidate.fits(board)) piece = candidate
  }
}

// A piece fits when all of its cells are inside the board.
private fun Piece.fits(board: Board): Boolean =
  cells.all { (cx, cy) -> cx >= 0 && cx < board.width && cy in 0 until board.height }

class Board(val width: Int, val height: Int)

enum class PieceType {
  I, O, T, S, Z, J, L;

  // R1: canonical spawn-state shapes, (col, row) offsets.
  val spawnShape: List<Pair<Int, Int>>
    get() = when (this) {
      I -> listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0)
      O -> listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
      T -> listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1)
      S -> listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1)
      Z -> listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1)
      J -> listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1)
      L -> listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1)
    }
}

data class Piece(val type: PieceType, val x: Int, val y: Int) {
  val cells: List<Pair<Int, Int>>
    get() = type.spawnShape.map { (x + it.first) to (y + it.second) }
}
