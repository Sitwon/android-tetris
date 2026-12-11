package is_.mend.ben.tetris

import org.junit.Assert.assertEquals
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
}
