package is_.mend.ben.tetris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

// R1: board is 10x20. N3: engine is pure Kotlin, JVM-testable.
class GameTest {
  @Test
  fun boardIsTenWide() {
    assertEquals(10, Game().board.width)
  }

  @Test
  fun boardIsTwentyHigh() {
    assertEquals(20, Game().board.height)
  }

  // R1: spawn produces one of the 7 tetrominoes.
  @Test
  fun spawnCreatesOneOfSevenTetrominoes() {
    val game = Game()
    game.spawn()
    val piece = game.piece
    assertNotNull(piece)
    assertTrue(piece!!.type in PieceType.entries)
  }

  // R1: canonical spawn shapes per tetromino.
  @Test
  fun spawnShapesAreCanonical() {
    assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0), PieceType.I.spawnShape)
    assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), PieceType.O.spawnShape)
    assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1), PieceType.T.spawnShape)
    assertEquals(listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1), PieceType.S.spawnShape)
    assertEquals(listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1), PieceType.Z.spawnShape)
    assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1), PieceType.J.spawnShape)
    assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1), PieceType.L.spawnShape)
  }

  // R1: pieces spawn centered horizontally, fully inside the board, at the top.
  @Test
  fun spawnedPieceIsCenteredAtTop() {
    repeat(20) {
      val game = Game()
      game.spawn()
      val cells = game.piece!!.cells
      val minX = cells.minOf { it.first }
      val maxX = cells.maxOf { it.first }
      val width = maxX - minX + 1
      assertEquals((10 - width) / 2, minX)
      assertEquals(0, cells.minOf { it.second })
      assertTrue(cells.maxOf { it.first } < 10 && cells.maxOf { it.second } < 20)
    }
  }

  // R18: piece order is driven by an injectable seed; pure random still reaches all 7.
  @Test
  fun seededSpawningIsDeterministic() {
    val a = Game(Random(42))
    a.spawn()
    val b = Game(Random(42))
    b.spawn()
    assertEquals(a.piece, b.piece)
  }

  @Test
  fun allSevenTypesAppearAcrossSeeds() {
    val seen = mutableSetOf<PieceType>()
    for (seed in 0 until 50) {
      val game = Game(Random(seed))
      game.spawn()
      seen += game.piece!!.type
    }
    assertEquals(PieceType.entries.toSet(), seen)
  }

  // R18: 7-bag mode — each batch of 7 spawns is a permutation of all seven pieces.
  @Test
  fun sevenBagYieldsPermutationOfSeven() {
    val game = Game(Random(7), useBag = true)
    val seen = mutableSetOf<PieceType>()
    repeat(7) {
      game.spawn()
      seen += game.piece!!.type
    }
    assertEquals(PieceType.entries.toSet(), seen)
  }

  @Test
  fun sevenBagIsDeterministic() {
    fun firstThree() = Game(Random(7), useBag = true).also { g -> repeat(3) { g.spawn() } }.piece
    assertEquals(firstThree(), firstThree())
  }

  // R22: after a spawn, the upcoming piece is already known (null before the first spawn).
  @Test
  fun nextPieceIsDealtOneSpawnAhead() {
    val game = Game(Random(42))
    assertEquals(null, game.nextPiece)
    game.spawn()
    assertNotNull(game.nextPiece)
    assertTrue(game.nextPiece!! in PieceType.entries)
  }

  // R22: the previewed piece is exactly the one that spawns next.
  @Test
  fun nextPieceIsTheOneThatSpawnsNext() {
    val game = Game(Random(9))
    game.spawn()
    repeat(20) {
      val previewed = game.nextPiece!!
      repeat(50) { game.tick() } // let the current piece lock at the floor
      game.board.cells.fill(0) // keep the board clear: the stack must not block the spawn area
      game.spawn()
      assertEquals(previewed, game.piece!!.type)
    }
  }

  // R22: 7-bag mode — the preview respects the bag (the first 7 dealt pieces stay distinct).
  @Test
  fun sevenBagPreviewStaysInBag() {
    val game = Game(Random(7), useBag = true)
    val seen = mutableSetOf<PieceType>()
    game.spawn()
    seen += game.piece!!.type
    repeat(6) {
      seen += game.nextPiece!!
      repeat(50) { game.tick() } // lock the current piece
      game.board.cells.fill(0) // keep the spawn area clear
      game.spawn()
    }
    assertEquals(PieceType.entries.toSet(), seen)
  }

  // R18: under 7-bag the engine never deals three identical pieces in a row (max run is 2,
  // at a bag boundary). Characterization test over many seeds — pins the documented invariant.
  @Test
  fun sevenBagNeverDealsThreeIdenticalInARow() {
    for (seed in 0 until 100) {
      val game = Game(Random(seed), useBag = true)
      game.spawn()
      var run = 1
      var last = game.piece!!.type
      repeat(300) {
        repeat(50) { game.tick() } // lock the current piece
        game.board.cells.fill(0) // keep the spawn area clear
        game.spawn()
        val type = game.piece!!.type
        run = if (type == last) run + 1 else 1
        assertTrue("seed $seed: $type dealt $run times in a row", run <= 2)
        last = type
      }
    }
  }

  // R2: tick() drops the piece one row.
  @Test
  fun tickDropsPieceOneRow() {
    val game = Game()
    game.spawn()
    val before = game.piece!!.y
    game.tick()
    assertEquals(before + 1, game.piece!!.y)
  }

  // R2 + R4: a blocked piece locks into the board grid on the next tick.
  @Test
  fun blockedTickLocksPieceIntoBoard() {
    val game = seededGameWith(PieceType.O)
    repeat(50) { game.tick() }
    assertEquals(null, game.piece)
    val filled = game.board.cells.withIndex().filter { it.value != 0 }.map { it.index }
    assertEquals(setOf(18 * 10 + 4, 18 * 10 + 5, 19 * 10 + 4, 19 * 10 + 5), filled.toSet())
    assertEquals(PieceType.O.ordinal + 1, game.board.cells[19 * 10 + 4])
  }

  // R2: a falling piece stops on top of locked cells — the stack below stays intact.
  @Test
  fun pieceStopsOnStack() {
    val game = seededGameWith(PieceType.O)
    repeat(50) { game.tick() } // O locks at the floor
    game.spawn()
    repeat(50) { game.tick() } // next piece falls until it locks on the stack
    val filled = game.board.cells.withIndex().filter { it.value != 0 }
    assertEquals(8, filled.size) // 4 stack cells + 4 piece cells, no overlap
    val lower = filled.filter { it.index / 10 >= 18 }.map { it.index }
    assertEquals(listOf(18 * 10 + 4, 18 * 10 + 5, 19 * 10 + 4, 19 * 10 + 5), lower.sorted())
    assertEquals(4, filled.count { it.index / 10 < 18 }) // piece rests entirely above row 18
  }

  // R3: rotation nudged ±1 cell around locked cells.
  @Test
  fun rotationNudgesAroundLockedCells() {
    val game = Game(Random(seedFor(PieceType.O, PieceType.T)))
    game.spawn() // O
    repeat(50) { game.tick() } // O locks at the floor
    game.spawn() // T
    repeat(16) { game.tick() } // T rests at y=16, bottom row just above the stack
    game.rotate() // direct rotation hits the O at (5,18); nudged one cell right
    val piece = game.piece!!
    assertEquals(4, piece.x)
    assertEquals(setOf(6 to 16, 6 to 17, 6 to 18, 5 to 17), piece.cells.toSet())
  }

  // R4: completing a row clears it; rows above shift down.
  @Test
  fun completingRowClearsIt() {    val game = seededGameWith(PieceType.I)
    // fill row 19 except column 9
    for (col in 0 until 9) game.board.cells[19 * 10 + col] = 1
    game.rotate() // I becomes vertical (col 6 relative to x=3)
    repeat(3) { game.move(1) } // move to col 9
    repeat(50) { game.tick() } // falls, fills (9,19), row 19 completes and clears
    val filled = game.board.cells.withIndex().filter { it.value != 0 }.map { it.index }
    assertEquals(listOf(17 * 10 + 9, 18 * 10 + 9, 19 * 10 + 9), filled) // I cells shifted down 1
  }

  // R5: hard drop falls to rest and locks immediately.
  @Test
  fun hardDropFallsAndLocks() {
    val game = seededGameWith(PieceType.I)
    game.hardDrop()
    assertEquals(null, game.piece)
    val filled = game.board.cells.withIndex().filter { it.value != 0 }.map { it.index }
    assertEquals(listOf(19 * 10 + 3, 19 * 10 + 4, 19 * 10 + 5, 19 * 10 + 6), filled)
  }

  // R5: hard drop scores 2 per cell dropped.
  @Test
  fun hardDropScoresTwoPerCell() {
    val game = seededGameWith(PieceType.I) // horizontal I: 19 rows to the floor
    game.hardDrop()
    assertEquals(38, game.score)
  }

  // R5: soft drop scores 1 per cell.
  @Test
  fun softDropScoresOnePerCell() {
    val game = seededGameWith(PieceType.T)
    repeat(5) { game.softDrop() }
    assertEquals(5, game.score)
  }

  // R5: one cleared line scores 100 (level 1).
  @Test
  fun singleLineClearScores100() {
    val game = seededGameWith(PieceType.I)
    for (col in 0 until 9) game.board.cells[19 * 10 + col] = 1
    game.rotate() // vertical I in column 9
    repeat(3) { game.move(1) }
    game.hardDrop() // 16 rows down (+32) and clears one line (+100)
    assertEquals(132, game.score)
  }

  // R6: level = 1 + cleared lines ÷ 10.
  @Test
  fun levelStartsAtOne() {
    assertEquals(1, Game().level)
    assertEquals(0, Game().lines)
  }

  // R6 + R5(×level): reach level 2 after 10 lines; clears pay the level multiplier.
  @Test
  fun tenLinesRaiseLevelToTwo() {
    val game = Game(Random(seedFor(PieceType.I, PieceType.I, PieceType.O)))
    game.spawn() // I
    clearFourLinesWithI(game)
    assertEquals(4, game.lines)
    assertEquals(1, game.level)
    assertEquals(832, game.score) // 32 drop + 800 clear

    game.spawn() // I
    clearFourLinesWithI(game)
    assertEquals(8, game.lines)
    assertEquals(1, game.level)
    assertEquals(1664, game.score)

    game.spawn() // O falls through the column-4/5 gap to the floor
    for (row in 16..19) for (col in 0 until 10) if (col < 4 || col > 5) game.board.cells[row * 10 + col] = 1
    game.hardDrop() // 18 rows (+36), 2 lines paid at level 1 (+300)
    assertEquals(10, game.lines)
    assertEquals(2, game.level)
    assertEquals(2000, game.score)
  }

  // R5(×level): a clear at level 2 pays double.
  @Test
  fun clearAtLevelTwoPaysDouble() {
    val game = Game(Random(seedFor(PieceType.I, PieceType.I, PieceType.O, PieceType.T, limit = 20000)))
    game.spawn() // I
    clearFourLinesWithI(game)
    game.spawn() // I
    clearFourLinesWithI(game)
    assertEquals(8, game.lines)
    game.spawn() // O falls through the column-4/5 gap to the floor, clears rows 18–19
    for (row in 16..19) for (col in 0 until 10) if (col < 4 || col > 5) game.board.cells[row * 10 + col] = 1
    game.hardDrop() // 18 rows (+36), 2 lines paid at level 1 (+300)
    assertEquals(10, game.lines)
    assertEquals(2, game.level)
    assertEquals(2000, game.score)
    game.spawn() // T rests on rows 17–18 (the O's clear shifted prior prefills down 2)
    for (col in 0 until 10) if (col < 3 || col > 5) game.board.cells[17 * 10 + col] = 1 // gaps 3,4,5
    game.board.cells[18 * 10 + 5] = 1 // shifted stack covers 0–3, 6–9; T's nub fills 4
    game.hardDrop() // 17 rows (+34), 2 lines paid at level 2 (+600)
    assertEquals(2634, game.score)
  }

  // R2: tick interval shrinks with level, floored at 80 ms.
  @Test
  fun tickIntervalFollowsFormula() {
    assertEquals(550, tickInterval(1))
    assertEquals(500, tickInterval(2))
    assertEquals(80, tickInterval(12)) // floor
    assertEquals(tickInterval(1), Game().tickIntervalMs)
  }

  // R21: a clear reports which rows cleared (pre-shift) + an event count, for the flash animation.
  @Test
  fun clearReportsClearedRowsAndCount() {
    val game = seededGameWith(PieceType.I)
    for (col in 0 until 9) game.board.cells[19 * 10 + col] = 1
    game.rotate()
    repeat(3) { game.move(1) }
    game.hardDrop()
    assertEquals(listOf(19), game.lastClearedRows)
    assertEquals(1, game.clearCount)
    // a second clear bumps the counter and replaces the rows
    for (col in 0 until 10) game.board.cells[19 * 10 + col] = 1 // full row again
    game.spawn() // any piece; its lock triggers the clear check
    game.hardDrop()
    assertEquals(listOf(19), game.lastClearedRows)
    assertEquals(2, game.clearCount)
  }

  // R5: line score = base × level (pure function pinned here).
  @Test
  fun lineScoreIsBaseTimesLevel() {
    assertEquals(100, lineScore(1, 1))
    assertEquals(800, lineScore(4, 1))
    assertEquals(200, lineScore(1, 2))
  }

  // R7: spawning into locked cells ends the game.
  @Test
  fun spawnOverlapEndsGame() {
    val game = Game(Random(seedFor(PieceType.O))) // first spawn will be an O
    for (row in 0..1) for (col in 4..5) game.board.cells[row * 10 + col] = 1 // O's spawn area
    game.spawn()
    assertTrue(game.isOver)
    assertEquals(null, game.piece)
  }

  // R7: after game over nothing moves.
  @Test
  fun nothingMovesAfterGameOver() {
    val game = Game(Random(seedFor(PieceType.O)))
    for (row in 0..1) for (col in 4..5) game.board.cells[row * 10 + col] = 1
    game.spawn()
    val before = game.board.cells.toList()
    game.tick()
    game.move(-1)
    game.rotate()
    game.softDrop()
    game.hardDrop()
    assertEquals(before, game.board.cells.toList())
  }

  // R8: ghost = current piece at its lowest valid Y.
  @Test
  fun ghostSitsAtLowestValidPosition() {
    val game = seededGameWith(PieceType.O)
    assertEquals(0, game.piece!!.y)
    assertEquals(18, game.ghost()!!.y) // bottom row rests on row 19
    assertEquals(game.piece!!.type, game.ghost()!!.type)
  }

  @Test
  fun ghostIsNullWithoutPiece() {
    val game = seededGameWith(PieceType.O)
    game.hardDrop() // locks, no piece
    assertEquals(null, game.ghost())
  }

  private fun seededGameWith(type: PieceType): Game = Game(Random(seedFor(type))).also { it.spawn() }

  @Test
  fun rotateTurnsPieceClockwise() {
    val game = seededGameWith(PieceType.T)
    game.rotate()
    assertEquals(setOf(5 to 0, 5 to 1, 5 to 2, 4 to 1), game.piece!!.cells.toSet())
  }

  @Test
  fun oPieceDoesNotRotate() {
    val game = seededGameWith(PieceType.O)
    val before = game.piece!!.cells
    game.rotate()
    assertEquals(before.toSet(), game.piece!!.cells.toSet())
  }

  @Test
  fun blockedRotationLeavesPieceUnchanged() {
    val game = seededGameWith(PieceType.T)
    repeat(18) { game.tick() } // piece rests on the floor (y=18), not yet locked
    val before = game.piece!!.cells
    game.rotate()
    assertEquals(before.toSet(), game.piece!!.cells.toSet())
  }
}
