package is_.mend.ben.tetris

import kotlin.random.Random

// R1: 10x20 board. R18: pure random by default; useBag=true deals 7-bag. N3: pure Kotlin — no Android imports.
class Game(private val random: Random = Random.Default, useBag: Boolean = false) {
  val board = Board(width = 10, height = 20)

  private val useBag = useBag
  private val bag = ArrayDeque<PieceType>()

  var piece: Piece? = null
    private set

  // R5: score. Line clears 100/300/500/800 (× level, added in item 8); soft drop 1/row; hard drop 2/row.
  var score = 0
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

  // R2: gravity — one row per tick, stopped by collision. R4: blocked piece locks into the grid.
  fun tick() {
    val current = piece ?: return
    val candidate = current.copy(y = current.y + 1)
    if (candidate.fits(board)) {
      piece = candidate
      return
    }
    lock(current)
  }

  // R9 (engine half): move horizontally when the destination fits.
  fun move(dx: Int) {
    val current = piece ?: return
    val candidate = current.copy(x = current.x + dx)
    if (candidate.fits(board)) piece = candidate
  }

  // R5: soft drop — one row down, +1 point.
  fun softDrop() {
    val current = piece ?: return
    val candidate = current.copy(y = current.y + 1)
    if (candidate.fits(board)) {
      piece = candidate
      score += 1
    }
  }

  // R5: hard drop — fall to rest, +2 per row, lock immediately.
  fun hardDrop() {
    val current = piece ?: return
    var resting = current
    var rows = 0
    while (true) {
      val next = resting.copy(y = resting.y + 1)
      if (!next.fits(board)) break
      resting = next
      rows++
    }
    score += rows * 2
    lock(resting)
  }

  private fun lock(p: Piece) {
    for ((cx, cy) in p.cells) board.cells[cy * board.width + cx] = p.type.ordinal + 1
    piece = null
    score += LINE_SCORES[clearLines()] ?: 0
  }

  // R4: full rows clear; rows above shift down. Returns the number of cleared rows.
  private fun clearLines(): Int {
    val w = board.width
    val h = board.height
    var dst = h - 1
    var cleared = 0
    for (src in h - 1 downTo 0) {
      val full = (0 until w).all { board.cells[src * w + it] != 0 }
      if (full) {
        cleared++
        continue
      }
      if (dst != src) System.arraycopy(board.cells, src * w, board.cells, dst * w, w)
      dst--
    }
    for (i in 0 until (dst + 1) * w) board.cells[i] = 0
    return cleared
  }

  // R3: rotate CW; try the rotated piece, then nudged ±1 cell, else keep the current piece.
  fun rotate() {
    val current = piece ?: return
    if (current.type == PieceType.O) return
    val rotated = current.copy(rotation = (current.rotation + 1) % current.type.rotations.size)
    piece = when {
      rotated.fits(board) -> rotated
      rotated.copy(x = rotated.x + 1).fits(board) -> rotated.copy(x = rotated.x + 1)
      rotated.copy(x = rotated.x - 1).fits(board) -> rotated.copy(x = rotated.x - 1)
      else -> current
    }
  }
}

// A piece fits when all of its cells are inside the board and on empty cells.
private fun Piece.fits(board: Board): Boolean =
  cells.all { (cx, cy) ->
    cx in 0 until board.width && cy in 0 until board.height && board.cells[cy * board.width + cx] == 0
  }

class Board(val width: Int, val height: Int) {
  // 0 = empty, otherwise piece type ordinal + 1.
  val cells = IntArray(width * height)
}

// R5: base points per simultaneous line count (× level multiplier).
private val LINE_SCORES = mapOf(1 to 100, 2 to 300, 3 to 500, 4 to 800)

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

data class Piece(val type: PieceType, val x: Int, val y: Int, val rotation: Int = 0) {
  val cells: List<Pair<Int, Int>>
    get() = type.rotations[rotation].map { (x + it.first) to (y + it.second) }
}

// One clockwise turn within the piece's bounding box.
private fun List<Pair<Int, Int>>.rotateCW(size: Int): List<Pair<Int, Int>> =
  map { (x, y) -> (size - 1 - y) to x }

// R3: precomputed 4 rotation states per piece, derived from the spawn shape.
val PieceType.rotations: List<List<Pair<Int, Int>>>
  get() = buildList {
    val box = when (this@rotations) { PieceType.I -> 4; PieceType.O -> 2; else -> 3 }
    var shape = spawnShape
    repeat(4) { add(shape); shape = shape.rotateCW(box) }
  }
