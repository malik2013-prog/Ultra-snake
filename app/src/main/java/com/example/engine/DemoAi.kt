package com.example.engine

/**
 * Lightweight greedy + BFS flood-fill AI pilot that steers the live demo snake
 * behind the Title screen so the background feels genuinely alive and smart.
 */
object DemoAi {
    fun chooseDirection(snapshot: GameSnapshot): Direction {
        val head = snapshot.body.firstOrNull() ?: return snapshot.direction
        val target = snapshot.foods
            .sortedByDescending { if (it.type == FoodType.GOLD) 2 else 1 }
            .minByOrNull { wrappedDistance(head, it.cell, snapshot.cols, snapshot.rows, snapshot.mode.wrapsBorders) }
            ?.cell

        val bodySet = snapshot.body.dropLast(1).toSet()
        val blocked = buildSet {
            addAll(snapshot.solidWalls)
            if (snapshot.crusherTimerSec <= 0f) addAll(snapshot.crackedWalls)
            if (snapshot.phaseTimerSec <= 0f) addAll(bodySet)
            snapshot.lavaVents.filter { it.state == HazardState.ACTIVE || it.state == HazardState.WARN }.forEach { add(it.cell) }
            snapshot.spikeTraps.filter { it.state == HazardState.ACTIVE || it.state == HazardState.WARN }.forEach { add(it.cell) }
            snapshot.patrolOrbs.forEach { add(it.cell) }
        }

        val candidates = Direction.entries.filter { dir ->
            !dir.isOpposite(snapshot.direction)
        }

        var bestDir = snapshot.direction
        var bestScore = Int.MIN_VALUE

        for (dir in candidates) {
            val next = stepCell(head, dir, snapshot.cols, snapshot.rows, snapshot.mode.wrapsBorders)
                ?: continue
            if (next in blocked) continue

            val reachable = countReachable(next, blocked, snapshot.cols, snapshot.rows, snapshot.mode.wrapsBorders, limit = 60)
            val dist = if (target != null) {
                wrappedDistance(next, target, snapshot.cols, snapshot.rows, snapshot.mode.wrapsBorders)
            } else {
                0
            }
            // Prefer open space first (survival), then shortest distance to food
            val survivalBonus = if (reachable >= snapshot.body.size + 4) 500 else reachable * 12
            val headingBonus = if (dir == snapshot.direction) 3 else 0
            val score = survivalBonus - dist * 10 + headingBonus
            if (score > bestScore) {
                bestScore = score
                bestDir = dir
            }
        }
        return bestDir
    }

    private fun stepCell(cell: Cell, dir: Direction, cols: Int, rows: Int, wraps: Boolean): Cell? {
        var nx = cell.x + dir.dx
        var ny = cell.y + dir.dy
        if (wraps) {
            nx = (nx + cols) % cols
            ny = (ny + rows) % rows
            return Cell(nx, ny)
        }
        return if (nx in 0 until cols && ny in 0 until rows) Cell(nx, ny) else null
    }

    private fun wrappedDistance(a: Cell, b: Cell, cols: Int, rows: Int, wraps: Boolean): Int {
        val rawX = kotlin.math.abs(a.x - b.x)
        val rawY = kotlin.math.abs(a.y - b.y)
        return if (wraps) {
            minOf(rawX, cols - rawX) + minOf(rawY, rows - rawY)
        } else {
            rawX + rawY
        }
    }

    private fun countReachable(
        start: Cell,
        blocked: Set<Cell>,
        cols: Int,
        rows: Int,
        wraps: Boolean,
        limit: Int
    ): Int {
        val visited = HashSet<Cell>(limit * 2)
        val queue = ArrayDeque<Cell>()
        visited.add(start)
        queue.add(start)
        while (queue.isNotEmpty() && visited.size < limit) {
            val cur = queue.removeFirst()
            for (d in Direction.entries) {
                val n = stepCell(cur, d, cols, rows, wraps) ?: continue
                if (n !in blocked && visited.add(n)) {
                    queue.add(n)
                }
            }
        }
        return visited.size
    }
}
