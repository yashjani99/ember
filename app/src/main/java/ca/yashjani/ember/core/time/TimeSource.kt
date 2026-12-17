package ca.yashjani.ember.core.time

import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of "now". Everything is stored as UTC [Instant]s and only rendered in [zone], so a
 * fast that crosses a DST change or a time-zone change still shows its true elapsed time (plan §4).
 */
interface TimeSource {
    fun now(): Instant

    fun zone(): ZoneId
}

@Singleton
class SystemTimeSource
@Inject
constructor() : TimeSource {
    override fun now(): Instant = Instant.now()

    override fun zone(): ZoneId = ZoneId.systemDefault()
}
