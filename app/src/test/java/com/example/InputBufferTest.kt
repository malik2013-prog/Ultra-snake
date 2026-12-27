package com.example

import com.example.engine.Direction
import com.example.engine.InputBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputBufferTest {

    @Test
    fun `rejects direct 180 degree reversal and duplicates`() {
        val buffer = InputBuffer(maxCapacity = 3)
        assertFalse(buffer.enqueue(Direction.LEFT, currentHeading = Direction.RIGHT))
        assertFalse(buffer.enqueue(Direction.RIGHT, currentHeading = Direction.RIGHT))
        assertEquals(0, buffer.size)
        assertEquals(Direction.RIGHT, buffer.consume(Direction.RIGHT))
    }

    @Test
    fun `buffers rapid L-turn without allowing instant self reversal`() {
        val buffer = InputBuffer(maxCapacity = 3)
        // Going RIGHT, player quickly swipes UP then LEFT
        assertTrue(buffer.enqueue(Direction.UP, Direction.RIGHT))
        assertTrue(buffer.enqueue(Direction.LEFT, Direction.RIGHT))
        // Reversing LEFT -> RIGHT inside queue must be blocked
        assertFalse(buffer.enqueue(Direction.RIGHT, Direction.RIGHT))
        assertEquals(2, buffer.size)

        val first = buffer.consume(Direction.RIGHT)
        assertEquals(Direction.UP, first)
        val second = buffer.consume(first)
        assertEquals(Direction.LEFT, second)
        assertEquals(0, buffer.size)
    }

    @Test
    fun `respects maximum capacity of queue`() {
        val buffer = InputBuffer(maxCapacity = 2)
        assertTrue(buffer.enqueue(Direction.UP, Direction.RIGHT))
        assertTrue(buffer.enqueue(Direction.LEFT, Direction.RIGHT))
        assertFalse(buffer.enqueue(Direction.DOWN, Direction.RIGHT))
        assertEquals(2, buffer.size)
        buffer.clear()
        assertEquals(0, buffer.size)
    }
}
