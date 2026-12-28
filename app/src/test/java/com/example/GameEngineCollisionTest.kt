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

    @Test
    fun `shield saves snake from fatal lava vent eruption`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(9))
        engine.setupCustomStateForTest(
            testMode = GameMode.FORGE,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testLavaVents = listOf(
                com.example.engine.LavaVent(
                    cell = Cell(6, 5),
                    state = com.example.engine.HazardState.ACTIVE
                )
            ),
            shield = true
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertFalse(snap.isGameOver)
        assertFalse(snap.hasShield)
        assertEquals(1, snap.shieldsUsed)
        assertTrue(snap.invulnTimerSec > 0f)
    }

    @Test
    fun `magnet pulls nearby food into score and records beam`() {
        val engine = GameEngine(cols = 16, rows = 20, random = Random(10))
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testFoods = listOf(FoodItem(Cell(8, 5), FoodType.GOLD)),
            magnetSec = 5f
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertTrue(snap.score > 0)
        assertEquals(1, snap.applesEaten)
        assertTrue(snap.magnetBeams.isNotEmpty())
    }

    @Test
    fun `patrol orb is fatal without crusher and smashable with crusher`() {
        val orb = com.example.engine.PatrolOrb(id = 1, start = Cell(6, 5), end = Cell(6, 5), progress = 0f)
        val fatalEngine = GameEngine(cols = 16, rows = 20, random = Random(11))
        fatalEngine.setupCustomStateForTest(
            testMode = GameMode.NIGHT_HUNT,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testOrbs = listOf(orb)
        )
        fatalEngine.forceStepForTest()
        assertTrue(fatalEngine.currentSnapshot.isGameOver)
        assertEquals(DeathReason.ORB, fatalEngine.currentSnapshot.deathReason)

        val smashEngine = GameEngine(cols = 16, rows = 20, random = Random(11))
        smashEngine.setupCustomStateForTest(
            testMode = GameMode.NIGHT_HUNT,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testOrbs = listOf(orb),
            crusherSec = 5f
        )
        smashEngine.forceStepForTest()
        assertFalse(smashEngine.currentSnapshot.isGameOver)
        assertEquals(1, smashEngine.currentSnapshot.orbsSmashed)
        assertTrue(smashEngine.currentSnapshot.patrolOrbs.isEmpty())
    }

    @Test
    fun `all 8 map layouts spawn cleanly without immediate collisions`() {
        for (mode in GameMode.entries) {
            val layout = com.example.engine.LevelLayouts.build(mode, cols = 16, rows = 24)
            assertTrue("Spawn body missing for $mode", layout.spawnBody.isNotEmpty())
            val head = layout.spawnBody.first()
            assertFalse("Spawn intersects solid wall in $mode", head in layout.solidWalls)
            assertFalse("Spawn intersects cracked wall in $mode", head in layout.crackedWalls)
        }
    }

    @Test
    fun `four consecutive clockwise turns trigger ouroboros bonus`() {
        val events = mutableListOf<com.example.engine.GameEvent>()
        val engine = GameEngine(cols = 16, rows = 20, random = Random(12)) { events.add(it) }
        val longSnake = listOf(
            Cell(8, 8), Cell(7, 8), Cell(6, 8), Cell(5, 8), Cell(4, 8), Cell(3, 8)
        )
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = longSnake,
            testDir = Direction.RIGHT
        )
        // Turn 1: RIGHT -> DOWN (head moves to 8,9 then 8,10)
        assertTrue(engine.queueDirection(Direction.DOWN))
        engine.forceStepForTest()
        engine.forceStepForTest()
        // Turn 2: DOWN -> LEFT (head moves to 7,10 then 6,10)
        assertTrue(engine.queueDirection(Direction.LEFT))
        engine.forceStepForTest()
        engine.forceStepForTest()
        // Turn 3: LEFT -> UP (head moves to 6,9 then 6,8)
        assertTrue(engine.queueDirection(Direction.UP))
        engine.forceStepForTest()
        engine.forceStepForTest()
        // Turn 4: UP -> RIGHT (head moves to 7,8)
        assertTrue(engine.queueDirection(Direction.RIGHT))
        engine.forceStepForTest()

        val snap = engine.currentSnapshot
        assertFalse(snap.isGameOver)
        assertEquals(1, snap.ouroborosCount)
        assertTrue(snap.ouroborosTimerSec > 0f)
        assertTrue(snap.score >= 300)
        assertTrue(events.contains(com.example.engine.GameEvent.Ouroboros))
    }

    @Test
    fun `biting tail tip while phase is active triggers ouroboros safely`() {
        val events = mutableListOf<com.example.engine.GameEvent>()
        val engine = GameEngine(cols = 16, rows = 20, random = Random(13)) { events.add(it) }
        // Next step RIGHT from (5,5) hits exact tail tip at (6,5)
        val snakeLoop = listOf(
            Cell(5, 5), Cell(5, 4), Cell(6, 4), Cell(7, 4), Cell(7, 5), Cell(6, 5)
        )
        engine.setupCustomStateForTest(
            testMode = GameMode.CLASSIC,
            testBody = snakeLoop,
            testDir = Direction.RIGHT,
            phaseSec = 4f
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertFalse(snap.isGameOver)
        assertEquals(1, snap.ouroborosCount)
        assertTrue(snap.ouroborosTimerSec > 0f)
        assertTrue(snap.score >= 300)
        assertTrue(events.contains(com.example.engine.GameEvent.Ouroboros))
    }

    @Test
    fun `eating new year gift awards score spawns fireworks and emits event`() {
        val events = mutableListOf<com.example.engine.GameEvent>()
        val engine = GameEngine(cols = 16, rows = 20, random = Random(14)) { events.add(it) }
        engine.setupCustomStateForTest(
            testMode = GameMode.NEW_YEAR,
            testBody = listOf(Cell(5, 5), Cell(4, 5), Cell(3, 5)),
            testDir = Direction.RIGHT,
            testFoods = listOf(FoodItem(Cell(6, 5), FoodType.GIFT))
        )
        engine.forceStepForTest()
        val snap = engine.currentSnapshot
        assertFalse(snap.isGameOver)
        assertTrue(snap.score >= 60)
        assertTrue(events.contains(com.example.engine.GameEvent.EatGift))
        assertTrue(snap.particles.any { it.kind == com.example.engine.ParticleKind.FIREWORK })
    }
}
