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
        }
    }

    private fun buildClassic(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val cracked = buildSet {
            // Subtle symmetric destructible pillars inviting Crusher gameplay
            val lx = 3
            val rx = cols - 4
            val ty = 4
            val by = rows - 5
            add(Cell(lx, ty))
            add(Cell(lx + 1, ty))
            add(Cell(rx, ty))
            add(Cell(rx - 1, ty))
            add(Cell(lx, by))
            add(Cell(lx + 1, by))
            add(Cell(rx, by))
            add(Cell(rx - 1, by))
        }.filterNot { it in safeZone }.toSet()

        val ice = buildSet {
            val midY = rows / 2
            if (midY - 5 >= 2) {
                for (x in (cols / 2 - 2)..(cols / 2 + 2)) {
                    add(Cell(x, midY - 5))
                }
            }
            if (midY + 5 <= rows - 3) {
                for (x in (cols / 2 - 2)..(cols / 2 + 2)) {
                    add(Cell(x, midY + 5))
                }
            }
        }

        val portals = listOf(
            PortalPair(Cell(2, rows / 2), Cell(cols - 3, rows / 2))
        ).filter { it.a !in safeZone && it.b !in safeZone }

        return LevelData(
            cols = cols,
            rows = rows,
            biome = BiomeId.GARDEN,
            solidWalls = emptySet(),
            crackedWalls = cracked,
            iceCells = ice,
            portals = portals,
            windLanes = emptyList(),
            spawnBody = spawn,
            spawnDir = Direction.RIGHT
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

        val windTopCells = buildSet {
            val wy = 3.coerceAtMost(rows - 2)
            for (x in 2 until cols - 2) add(Cell(x, wy))
        }
        val windBottomCells = buildSet {
            val wy = (rows - 4).coerceAtLeast(1)
            for (x in 2 until cols - 2) add(Cell(x, wy))
        }

        val portals = listOf(
            PortalPair(Cell(1, 5.coerceAtMost(rows - 6)), Cell(cols - 2, (rows - 6).coerceAtLeast(5))),
            PortalPair(Cell(cols - 2, 5.coerceAtMost(rows - 6)), Cell(1, (rows - 6).coerceAtLeast(5)))
        )

        return LevelData(
            cols = cols,
            rows = rows,
            biome = BiomeId.CANYON,
            solidWalls = emptySet(),
            crackedWalls = cracked,
            iceCells = emptySet(),
            portals = portals,
            windLanes = listOf(
                WindLane(windTopCells, Direction.RIGHT),
                WindLane(windBottomCells, Direction.LEFT)
            ),
            spawnBody = spawn,
            spawnDir = Direction.RIGHT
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

        // Symmetrical carved stone temple walls with wide breathable corridors
        val leftCol = 3
        val rightCol = cols - 4
        val topRow = 4
        val botRow = rows - 5

        for (x in leftCol..leftCol + 3) {
            solid.add(Cell(x, topRow))
            solid.add(Cell(x, botRow))
        }
        for (x in rightCol - 3..rightCol) {
            solid.add(Cell(x, topRow))
            solid.add(Cell(x, botRow))
        }

        val midTop = rows / 2 - 4
        val midBot = rows / 2 + 4
        if (midTop > topRow + 1 && midBot < botRow - 1) {
            for (y in midTop..midBot) {
                if (y == rows / 2) {
                    cracked.add(Cell(2, y))
                    cracked.add(Cell(cols - 3, y))
                } else {
                    solid.add(Cell(2, y))
                    solid.add(Cell(cols - 3, y))
                }
            }
        }

        // Central cracked gate pairs flanking the spawn hall
        val cx = cols / 2
        if (rows / 2 - 3 >= 2) {
            cracked.add(Cell(cx - 1, rows / 2 - 3))
            cracked.add(Cell(cx, rows / 2 - 3))
            cracked.add(Cell(cx + 1, rows / 2 - 3))
        }
        if (rows / 2 + 3 <= rows - 3) {
            cracked.add(Cell(cx - 1, rows / 2 + 3))
            cracked.add(Cell(cx, rows / 2 + 3))
            cracked.add(Cell(cx + 1, rows / 2 + 3))
        }

        val ice = buildSet {
            for (x in leftCol + 1..rightCol - 1) {
                add(Cell(x, 2))
                add(Cell(x, rows - 3))
            }
        }.filterNot { it in solid }.toSet()

        val portals = listOf(
            PortalPair(Cell(1, 1), Cell(cols - 2, rows - 2))
        )

        return LevelData(
            cols = cols,
            rows = rows,
            biome = BiomeId.GLACIER,
            solidWalls = solid.filterNot { it in safeZone }.toSet(),
            crackedWalls = cracked.filterNot { it in safeZone || it in solid }.toSet(),
            iceCells = ice,
            portals = portals,
            windLanes = emptyList(),
            spawnBody = spawn,
            spawnDir = Direction.RIGHT
        )
    }

    private fun buildBoomerang(
        cols: Int,
        rows: Int,
        spawn: List<Cell>,
        safeZone: Set<Cell>
    ): LevelData {
        val solid = buildSet {
            // Corner monoliths leaving wide center for clean boomerang flips
            val insetX = 3
            val insetY = 4
            add(Cell(insetX, insetY))
            add(Cell(cols - 1 - insetX, insetY))
            add(Cell(insetX, rows - 1 - insetY))
            add(Cell(cols - 1 - insetX, rows - 1 - insetY))
        }.filterNot { it in safeZone }.toSet()

        val cracked = buildSet {
            val midY = rows / 2
            if (midY - 5 >= 2) {
                add(Cell(cols / 2 - 2, midY - 5))
                add(Cell(cols / 2 + 2, midY - 5))
            }
            if (midY + 5 <= rows - 3) {
                add(Cell(cols / 2 - 2, midY + 5))
                add(Cell(cols / 2 + 2, midY + 5))
            }
        }.filterNot { it in safeZone || it in solid }.toSet()

        val windCenter = buildSet {
            for (y in (rows / 2 - 4)..(rows / 2 + 4)) {
                add(Cell(1, y))
                add(Cell(cols - 2, y))
            }
        }.filterNot { it in solid }.toSet()

        return LevelData(
            cols = cols,
            rows = rows,
            biome = BiomeId.CANYON,
            solidWalls = solid,
            crackedWalls = cracked,
            iceCells = emptySet(),
            portals = listOf(
                PortalPair(Cell(cols / 2, 1), Cell(cols / 2, rows - 2))
            ),
            windLanes = listOf(
                WindLane(windCenter, Direction.UP)
            ),
            spawnBody = spawn,
            spawnDir = Direction.RIGHT
        )
    }
}
