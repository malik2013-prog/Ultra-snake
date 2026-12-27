package com.example

import com.example.engine.Cell
import com.example.engine.DeathReason
import com.example.engine.Direction
import com.example.engine.FoodItem
import com.example.engine.FoodType
import com.example.engine.GameEngine
import com.example.engine.GameMode
import com.example.engine.PortalPair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineCollisionTest {

    @Test
    fun `solid wall kills snake immediately`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(1))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testSolidWalls = setOf(Cell(6, 5))
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertTrue(snap.isGameOver)
        assertEquals(DeathReason.WALL, snap.deathReason)
    }

    @Test
    fun `cracked wall breaks safely with crusher buff and awards score`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(2))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testCrackedWalls = setOf(Cell(6, 5)),
            crusherSec = 5.0f
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertFalse(snap.isGameOver)
        assertTrue(Cell(6, 5) !in snap.crackedWalls)
        assertEquals(1, snap.wallsSmashed)
        assertTrue(snap.score > 0)
    }

    @Test
    fun `cracked wall kills snake without crusher buff`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(3))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testCrackedWalls = setOf(Cell(6, 5)),
            crusherSec = 0f
        )
        engine.forceStepForTest()
        assertTrue(engine.currentSnapshot.isGameOver)
        assertEquals(DeathReason.WALL, engine.currentSnapshot.deathReason)
    }

    @Test
    fun `self collision is fatal unless phase mutation is active`() {
        // Loop shape where stepping UP hits segment (5, 4)
        val snakeLoop = listOf(
            Cell(5, 5), Cell(6, 5), Cell(6, 4), Cell(5, 4), Cell(4, 4), Cell(4, 5)
        )
        val engineFatal = GameEngine(cols = 16, rows = 20, random = Random(4))
        engineFatal.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = snakeLoop,
            testDir = Direction.UP,
            phaseSec = 0f
        )
        engineFatal.forceStepForTest()
        assertTrue(engineFatal.currentSnapshot.isGameOver)
        assertEquals(DeathReason.SELF, engineFatal.currentSnapshot.deathReason)

        val enginePhase = GameEngine(cols = 16, rows = 20, random = Random(4))
        enginePhase.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = snakeLoop,
            testDir = Direction.UP,
            phaseSec = 4f
        )
        enginePhase.forceStepForTest()
        assertFalse(enginePhase.currentSnapshot.isGameOver)
    }

    @Test
    fun `rot food shortens tail and boosts multiplier`() {
        val longSnake = listOf(
            Cell(5, 5), Cell(4, 5), Cell(3, 5), Cell(2, 5), Cell(1, 5), Cell(0, 5)
        )
        val engine = GameEngine(cols = 16, rows = 20, random = Random(5))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = longSnake,
            testDir = Direction.RIGHT,
            testFoods = listOf(FoodItem(Cell(6, 5), FoodType.ROT))
        )
        val multBefore = engine.currentSnapshot.multiplier
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertEquals(3, snap.body.size)
        assertEquals(1, snap.rotPickups)
        assertTrue(snap.multiplier > multBefore)
    }

    @Test
    fun `portal teleports head to paired exit cell`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(6))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(4, 5), Cell(3, 5), Cell(2, 5)),
            testDir = Direction.RIGHT,
            testPortals = listOf(PortalPair(Cell(5, 5), Cell(12, 14)))
        )
        engine.forceStepForTest()
        assertEquals(Cell(12, 14), engine.currentSnapshot.body.first())
    }

    @Test
    fun `maze border collision is fatal`() {
        val engine = GameEngine(cols = 12, rows = 14, random = Random(7))
        engine.setupCustomStateForTest(
            testMode = GameMode.MAZE,
            testBody = listOf(Cell(11, 5), Cell(10, 5), Cell(9, 5)),
            testDir = Direction.RIGHT
        )
        engine.forceStepForTest()
        assertTrue(engine.currentSnapshot.isGameOver)
        assertEquals(DeathReason.BORDER, engine.currentSnapshot.deathReason)
    }

    @Test
    fun `classic wraps across screen borders`() {
        val engine = GameEngine(cols = 12, rows = 14, random = Random(8))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(11, 5), Cell(10, 5), Cell(9, 5)),
            testDir = Direction.RIGHT
        )
        engine.forceStepForTest()
        assertFalse(engine.currentSnapshot.isGameOver)
        assertEquals(Cell(0, 5), engine.currentSnapshot.body.first())
    }
}
