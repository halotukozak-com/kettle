package dev.kettle.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PingTest {
    @Test
    fun `scala main is callable from a kotlin test`() = assertEquals("pong", Ping.pong())
}
