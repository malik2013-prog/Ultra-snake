package com.example.engine

import com.example.assets.BiomeId

object LevelLayouts {

    fun build(mode: GameMode, cols: Int, rows: Int): LevelData {
        val cx = cols / 2
        val cy = rows / 2
        val spawn = listOf(
            Cell(cx, cy),
            Cell(cx - 1, cy),
            Cell(cx - 2, cy),
            Cell(cx - 3, cy)
        )
        val safeZone = buildSet {
            for (dx in -4..4) {
                for (dy in -2..2) {
                    add(Cell(cx + dx, cy + dy))
                }
            }
        }

        return when (mode) {
            GameMode.CLASSIC -> buildClassic(cols, rows, spawn, safeZone)
            GameMode.TIME_ATTACK -> buildTimeAttack(cols, rows, spawn, safeZone)
            GameMode.MAZE -> buildMaze(cols, rows, spawn, safeZone)
            GameMode.BOOMERANG -> buildBoomerang(cols, rows, spawn, safeZone)
            GameMode.FORGE -> buildForge(cols, rows, spawn, safeZone)
            GameMode.NIGHT_HUNT -> buildNightHunt(cols, rows, spawn, safeZone)
            GameMode.CITADEL_ARENA -> buildCitadelArena(cols, rows, spawn, safeZone)
            GameMode.WAVE_RUSH -> buildWaveRush(cols, rows, spawn, safeZone)
            GameMode.NEW_YEAR -> buildNewYear(cols, rows, spawn, safeZone)
        }
    }

    private fun buildClassic(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cracked = buildSet {
            val lx = 3; val rx = cols - 4; val ty = 4; val by = rows - 5
            add(Cell(lx, ty)); add(Cell(lx + 1, ty))
            add(Cell(rx, ty)); add(Cell(rx - 1, ty))
            add(Cell(lx, by)); add(Cell(lx + 1, by))
            add(Cell(rx, by)); add(Cell(rx - 1, by))
        }.filterNot { it in safeZone }.toSet()

        val ice = buildSet {
            val midY = rows / 2
            if (midY - 5 >= 2) for (x in (cols / 2 - 2)..(cols / 2 + 2)) add(Cell(x, midY - 5))
            if (midY + 5 <= rows - 3) for (x in (cols / 2 - 2)..(cols / 2 + 2)) add(Cell(x, midY + 5))
        }

        val portals = listOf(
            PortalPair(Cell(2, rows / 2), Cell(cols - 3, rows / 2))
        ).filter { it.a !in safeZone && it.b !in safeZone }

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.GARDEN,
            solidWalls = emptySet(), crackedWalls = cracked, iceCells = ice,
            portals = portals, windLanes = emptyList(),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildTimeAttack(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cracked = buildSet {
            for (y in 4 until rows - 4 step 5) {
                add(Cell(cols / 2, y))
                if (cols / 2 - 1 > 2) add(Cell(3, y))
                if (cols - 4 > 3) add(Cell(cols - 4, y))
            }
        }.filterNot { it in safeZone }.toSet()

        val windTop = buildSet { val wy = 3.coerceAtMost(rows - 2); for (x in 2 until cols - 2) add(Cell(x, wy)) }
        val windBot = buildSet { val wy = (rows - 4).coerceAtLeast(1); for (x in 2 until cols - 2) add(Cell(x, wy)) }
        val portals = listOf(
            PortalPair(Cell(1, 5.coerceAtMost(rows - 6)), Cell(cols - 2, (rows - 6).coerceAtLeast(5))),
            PortalPair(Cell(cols - 2, 5.coerceAtMost(rows - 6)), Cell(1, (rows - 6).coerceAtLeast(5)))
        )

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.CANYON,
            solidWalls = emptySet(), crackedWalls = cracked, iceCells = emptySet(),
            portals = portals,
            windLanes = listOf(WindLane(windTop, Direction.RIGHT), WindLane(windBot, Direction.LEFT)),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildMaze(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val solid = mutableSetOf<Cell>()
        val cracked = mutableSetOf<Cell>()
        val leftCol = 3; val rightCol = cols - 4
        val topRow = 4; val botRow = rows - 5

        for (x in leftCol..leftCol + 3) { solid.add(Cell(x, topRow)); solid.add(Cell(x, botRow)) }
        for (x in rightCol - 3..rightCol) { solid.add(Cell(x, topRow)); solid.add(Cell(x, botRow)) }

        val midTop = rows / 2 - 4; val midBot = rows / 2 + 4
        if (midTop > topRow + 1 && midBot < botRow - 1) {
            for (y in midTop..midBot) {
                if (y == rows / 2) { cracked.add(Cell(2, y)); cracked.add(Cell(cols - 3, y)) }
                else { solid.add(Cell(2, y)); solid.add(Cell(cols - 3, y)) }
            }
        }
        val cx = cols / 2
        if (rows / 2 - 3 >= 2) {
            cracked.add(Cell(cx - 1, rows / 2 - 3)); cracked.add(Cell(cx, rows / 2 - 3)); cracked.add(Cell(cx + 1, rows / 2 - 3))
        }
        if (rows / 2 + 3 <= rows - 3) {
            cracked.add(Cell(cx - 1, rows / 2 + 3)); cracked.add(Cell(cx, rows / 2 + 3)); cracked.add(Cell(cx + 1, rows / 2 + 3))
        }
        val ice = buildSet {
            for (x in leftCol + 1..rightCol - 1) { add(Cell(x, 2)); add(Cell(x, rows - 3)) }
        }.filterNot { it in solid }.toSet()

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.GLACIER,
            solidWalls = solid.filterNot { it in safeZone }.toSet(),
            crackedWalls = cracked.filterNot { it in safeZone || it in solid }.toSet(),
            iceCells = ice,
            portals = listOf(PortalPair(Cell(1, 1), Cell(cols - 2, rows - 2))),
            windLanes = emptyList(),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildBoomerang(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val solid = buildSet {
            val ix = 3; val iy = 4
            add(Cell(ix, iy)); add(Cell(cols - 1 - ix, iy))
            add(Cell(ix, rows - 1 - iy)); add(Cell(cols - 1 - ix, rows - 1 - iy))
        }.filterNot { it in safeZone }.toSet()

        val cracked = buildSet {
            val my = rows / 2
            if (my - 5 >= 2) { add(Cell(cols / 2 - 2, my - 5)); add(Cell(cols / 2 + 2, my - 5)) }
            if (my + 5 <= rows - 3) { add(Cell(cols / 2 - 2, my + 5)); add(Cell(cols / 2 + 2, my + 5)) }
        }.filterNot { it in safeZone || it in solid }.toSet()

        val windCenter = buildSet {
            for (y in (rows / 2 - 4)..(rows / 2 + 4)) { add(Cell(1, y)); add(Cell(cols - 2, y)) }
        }.filterNot { it in solid }.toSet()

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.CANYON,
            solidWalls = solid, crackedWalls = cracked, iceCells = emptySet(),
            portals = listOf(PortalPair(Cell(cols / 2, 1), Cell(cols / 2, rows - 2))),
            windLanes = listOf(WindLane(windCenter, Direction.UP)),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildForge(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cx = cols / 2
        val cy = rows / 2
        val solid = buildSet {
            add(Cell(2, 3)); add(Cell(cols - 3, 3))
            add(Cell(2, rows - 4)); add(Cell(cols - 3, rows - 4))
        }.filterNot { it in safeZone }.toSet()

        val cracked = buildSet {
            for (x in 4..cols - 5 step 3) {
                if (cy - 6 >= 2) add(Cell(x, cy - 6))
                if (cy + 6 <= rows - 3) add(Cell(x, cy + 6))
            }
        }.filterNot { it in safeZone || it in solid }.toSet()

        val vents = listOf(
            LavaVent(Cell(cx - 4, 4.coerceAtMost(rows - 5)), cycleSec = 6.2f, phaseOffsetSec = 0f),
            LavaVent(Cell(cx + 4, 4.coerceAtMost(rows - 5)), cycleSec = 6.2f, phaseOffsetSec = 1.6f),
            LavaVent(Cell(cx - 4, (rows - 5).coerceAtLeast(4)), cycleSec = 6.2f, phaseOffsetSec = 3.1f),
            LavaVent(Cell(cx + 4, (rows - 5).coerceAtLeast(4)), cycleSec = 6.2f, phaseOffsetSec = 4.7f),
            LavaVent(Cell(2, cy), cycleSec = 5.4f, phaseOffsetSec = 2.0f),
            LavaVent(Cell(cols - 3, cy), cycleSec = 5.4f, phaseOffsetSec = 4.5f)
        ).filterNot { it.cell in safeZone || it.cell in solid }

        val portals = listOf(PortalPair(Cell(cx, 1), Cell(cx, rows - 2)))
        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.VOLCANO,
            solidWalls = solid, crackedWalls = cracked, iceCells = emptySet(),
            portals = portals, windLanes = emptyList(),
            lavaVents = vents,
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildNightHunt(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cracked = buildSet {
            add(Cell(4, 5)); add(Cell(cols - 5, 5))
            add(Cell(4, rows - 6)); add(Cell(cols - 5, rows - 6))
        }.filterNot { it in safeZone }.toSet()

        val orbs = listOf(
            PatrolOrb(
                id = 1,
                start = Cell(2, 3),
                end = Cell(cols - 3, 3),
                speedCellsPerSec = 2.2f
            ),
            PatrolOrb(
                id = 2,
                start = Cell(cols - 3, rows - 4),
                end = Cell(2, rows - 4),
                speedCellsPerSec = 2.2f
            ),
            PatrolOrb(
                id = 3,
                start = Cell(2, 6),
                end = Cell(2, rows - 7),
                speedCellsPerSec = 1.9f
            )
        )

        val portals = listOf(
            PortalPair(Cell(1, rows / 2), Cell(cols - 2, rows / 2))
        )
        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.LOTUS_NIGHT,
            solidWalls = emptySet(), crackedWalls = cracked, iceCells = emptySet(),
            portals = portals, windLanes = emptyList(),
            patrolOrbs = orbs,
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildCitadelArena(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cx = cols / 2
        val cy = rows / 2
        val solid = buildSet {
            // Royal corner obelisks
            add(Cell(1, 1)); add(Cell(cols - 2, 1))
            add(Cell(1, rows - 2)); add(Cell(cols - 2, rows - 2))
            if (cx - 5 >= 2 && cy - 5 >= 2) add(Cell(cx - 5, cy - 5))
            if (cx + 5 < cols - 2 && cy - 5 >= 2) add(Cell(cx + 5, cy - 5))
            if (cx - 5 >= 2 && cy + 5 < rows - 2) add(Cell(cx - 5, cy + 5))
            if (cx + 5 < cols - 2 && cy + 5 < rows - 2) add(Cell(cx + 5, cy + 5))
        }.filterNot { it in safeZone }.toSet()

        val traps = listOf(
            SpikeTrap(Cell(cx - 3, cy - 4), cycleSec = 4.6f, phaseOffsetSec = 0f),
            SpikeTrap(Cell(cx + 3, cy - 4), cycleSec = 4.6f, phaseOffsetSec = 2.3f),
            SpikeTrap(Cell(cx - 3, cy + 4), cycleSec = 4.6f, phaseOffsetSec = 2.3f),
            SpikeTrap(Cell(cx + 3, cy + 4), cycleSec = 4.6f, phaseOffsetSec = 0f),
            SpikeTrap(Cell(cx, cy - 7), cycleSec = 4.2f, phaseOffsetSec = 1.2f),
            SpikeTrap(Cell(cx, cy + 7), cycleSec = 4.2f, phaseOffsetSec = 3.2f)
        ).filterNot { it.cell in safeZone || it.cell.y !in 1 until rows - 1 }

        val ice = buildSet {
            for (x in 3 until cols - 3) {
                add(Cell(x, 2))
                add(Cell(x, rows - 3))
            }
        }

        val windLeft = buildSet {
            for (y in 4 until rows - 4) add(Cell(2, y))
        }
        val windRight = buildSet {
            for (y in 4 until rows - 4) add(Cell(cols - 3, y))
        }

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.CITADEL,
            solidWalls = solid, crackedWalls = emptySet(), iceCells = ice,
            portals = listOf(PortalPair(Cell(2, 2), Cell(cols - 3, rows - 3))),
            windLanes = listOf(
                WindLane(windLeft, Direction.DOWN),
                WindLane(windRight, Direction.UP)
            ),
            spikeTraps = traps,
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildWaveRush(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cracked = buildSet {
            add(Cell(3, 4)); add(Cell(cols - 4, 4))
            add(Cell(3, rows - 5)); add(Cell(cols - 4, rows - 5))
        }.filterNot { it in safeZone }.toSet()

        val orb = PatrolOrb(
            id = 1,
            start = Cell(2, 4),
            end = Cell(cols - 3, 4),
            speedCellsPerSec = 1.85f
        )

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.LOTUS_NIGHT,
            solidWalls = emptySet(), crackedWalls = cracked, iceCells = emptySet(),
            portals = listOf(PortalPair(Cell(cols / 2, 2), Cell(cols / 2, rows - 3))),
            windLanes = emptyList(),
            patrolOrbs = listOf(orb),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }

    private fun buildNewYear(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cx = cols / 2
        val cy = rows / 2
        // Stylized festive pine-tree silhouette ornaments in top & bottom courtyard (safe distance from spawn)
        val solid = buildSet {
            add(Cell(2, 2)); add(Cell(cols - 3, 2))
            add(Cell(2, rows - 3)); add(Cell(cols - 3, rows - 3))
            if (cy - 6 >= 2) {
                add(Cell(cx, cy - 6))
                add(Cell(cx - 1, cy - 5)); add(Cell(cx + 1, cy - 5))
            }
            if (cy + 6 <= rows - 3) {
                add(Cell(cx - 1, cy + 6)); add(Cell(cx + 1, cy + 6))
            }
        }.filterNot { it in safeZone }.toSet()

        // Breakable gift-box walls
        val cracked = buildSet {
            add(Cell(3, 5)); add(Cell(cols - 4, 5))
            add(Cell(3, rows - 6)); add(Cell(cols - 4, rows - 6))
            if (cy - 5 >= 2) add(Cell(cx, cy - 5))
            if (cy + 6 <= rows - 3) add(Cell(cx, cy + 6))
        }.filterNot { it in safeZone || it in solid }.toSet()

        // Sparkling ice skating rink frame around the center
        val ice = buildSet {
            val left = 2; val right = cols - 3
            val top = (cy - 4).coerceAtLeast(3)
            val bot = (cy + 4).coerceAtMost(rows - 4)
            for (x in left..right) {
                add(Cell(x, top))
                add(Cell(x, bot))
            }
            for (y in (top + 1) until bot) {
                add(Cell(left, y))
                add(Cell(right, y))
            }
        }.filterNot { it in solid }.toSet()

        val portals = listOf(
            PortalPair(Cell(1, cy), Cell(cols - 2, cy)),
            PortalPair(Cell(cx, 1), Cell(cx, rows - 2))
        ).filter { it.a !in solid && it.b !in solid }

        val windTop = buildSet {
            val wy = 2
            for (x in 4 until cols - 4) add(Cell(x, wy))
        }
        val windBot = buildSet {
            val wy = rows - 3
            for (x in 4 until cols - 4) add(Cell(x, wy))
        }

        return LevelData(
            cols = cols, rows = rows, biome = BiomeId.WINTER_EVE,
            solidWalls = solid, crackedWalls = cracked, iceCells = ice,
            portals = portals,
            windLanes = listOf(
                WindLane(windTop, Direction.RIGHT),
                WindLane(windBot, Direction.LEFT)
            ),
            spawnBody = spawn, spawnDir = Direction.RIGHT
        )
    }
}
