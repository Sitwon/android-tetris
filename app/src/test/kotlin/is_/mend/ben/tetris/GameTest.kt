package is_.mend.ben.tetris

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
