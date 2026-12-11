package is_.mend.ben.tetris

import kotlin.random.Random

// R1: 10x20 board. R18: pure random by default; useBag=true deals 7-bag. N3: pure Kotlin — no Android imports.
class Game(private val random: Random = Random.Default, val useBag: Boolean = false) {
  val board = Board(width = 10, height = 20)

  private val bag = ArrayDeque<PieceType>()

  // R22: the piece dealt after the current one, for the HUD preview.
  private var upcoming: PieceType? = null

  val nextPiece: PieceType?
    get() = upcoming

  var piece: Piece? = null
    private set

  // R7: game over when a new piece spawns overlapping locked cells.
  var isOver = false
    private set

  // R5: score. Line clears 100/300/500/800 × level; soft drop 1/row; hard drop 2/row.
  var score = 0
    private set

  // R6: level = 1 + lines ÷ 10 (floor); R2: tick interval shrinks with level.
  var level = 1
    private set

  var lines = 0
    private set

  val tickIntervalMs: Int
    get() = tickInterval(level)

  fun spawn() {
    if (isOver) return
    val type = upcoming ?: deal()
    val width = type.spawnShape.maxOf { it.first } - type.spawnShape.minOf { it.first } + 1
    val candidate = Piece(type, x = (board.width - width) / 2, y = 0)
    if (!candidate.fits(board)) {
      isOver = true
      return
    }
    piece = candidate
    upcoming = deal()
  }

  private fun deal(): PieceType =
    if (useBag) {
      if (bag.isEmpty()) bag.addAll(PieceType.entries.shuffled(random))
      bag.removeFirst()
    } else {
      PieceType.entries[random.nextInt(PieceType.entries.size)]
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

  // R8: ghost = current piece at its lowest valid Y (toggle lives in the UI).
  fun ghost(): Piece? {
    val current = piece ?: return null
    var y = current.y
    while (current.copy(y = y + 1).fits(board)) y++
    return current.copy(y = y)
  }

  // R21: the most recent clear's row indices (pre-shift) and a monotonic event count, for the UI flash.
  var lastClearedRows: List<Int> = emptyList()
    private set

  var clearCount = 0
    private set

  private fun lock(p: Piece) {
    for ((cx, cy) in p.cells) board.cells[cy * board.width + cx] = p.type.ordinal + 1
    piece = null
    val cleared = clearLines()
    if (cleared.isNotEmpty()) {
      lastClearedRows = cleared
      clearCount++
    }
    // R5: pay with the level as it was at lock time, before this clear's lines raise it.
    score += lineScore(cleared.size, level)
    lines += cleared.size
    level = 1 + lines / 10
  }

  // R4: full rows clear; rows above shift down. Returns the cleared row indices (pre-shift).
  private fun clearLines(): List<Int> {
    val w = board.width
    val h = board.height
    var dst = h - 1
    val cleared = mutableListOf<Int>()
    for (src in h - 1 downTo 0) {
      val full = (0 until w).all { board.cells[src * w + it] != 0 }
      if (full) {
        cleared.add(src)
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

// R5: base points per simultaneous line count, multiplied by the current level.
internal fun lineScore(cleared: Int, level: Int): Int =
  when (cleared) { 1 -> 100; 2 -> 300; 3 -> 500; 4 -> 800; else -> 0 } * level

// R2: tick interval in ms: max(80, 600 − level×50).
internal fun tickInterval(level: Int): Int = (600 - level * 50).coerceAtLeast(80)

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
