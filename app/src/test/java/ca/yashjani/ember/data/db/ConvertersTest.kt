package ca.yashjani.ember.data.db

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `instant round-trips through epoch millis`() {
        val instant = Instant.parse("2026-03-08T06:59:59.123Z")
        val stored = converters.instantToEpochMillis(instant)
        assertEquals(instant, converters.epochMillisToInstant(stored))
    }

    @Test
    fun `null stays null`() {
        assertNull(converters.instantToEpochMillis(null))
        assertNull(converters.epochMillisToInstant(null))
    }
}
