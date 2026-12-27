package com.example.engine

/**
 * Pure turn queue holding up to [maxCapacity] buffered direction inputs.
 * Prevents accidental 180-degree self-collisions during rapid double-swipes
 * by validating each queued turn against the LAST queued heading rather than
 * only the current tick's heading.
 */
class InputBuffer(private val maxCapacity: Int = 3) {
    private val queue = ArrayDeque<Direction>(maxCapacity)

    val size: Int get() = queue.size

    fun snapshot(): List<Direction> = queue.toList()

    /**
     * Enqueue a desired direction change relative to the latest pending heading.
     * Returns true if the turn was accepted into the buffer.
     */
    fun enqueue(desired: Direction, currentHeading: Direction): Boolean {
        val referenceHeading = queue.lastOrNull() ?: currentHeading
        // Ignore exact duplicate or dangerous 180° reversal
        if (desired == referenceHeading || desired.isOpposite(referenceHeading)) {
            return false
        }
        if (queue.size >= maxCapacity) {
            return false
        }
        queue.addLast(desired)
        return true
    }

    /**
     * Pop the next valid direction for the current simulation tick.
     * Falls back to [currentHeading] when the buffer is empty.
     */
    fun consume(currentHeading: Direction): Direction {
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            if (next != currentHeading && !next.isOpposite(currentHeading)) {
                return next
            }
        }
        return currentHeading
    }

    fun clear() {
        queue.clear()
    }
}
