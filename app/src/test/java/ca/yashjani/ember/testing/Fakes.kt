package ca.yashjani.ember.testing

import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.FastDao
import ca.yashjani.ember.data.db.FastEntity
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeTimeSource(var now: Instant = Instant.parse("2026-06-01T12:00:00Z"), var zoneId: ZoneId = ZoneId.of("America/Toronto")) :
    TimeSource {
    override fun now(): Instant = now

    override fun zone(): ZoneId = zoneId

    fun advanceHours(hours: Long) {
        now = now.plusSeconds(hours * 3600)
    }
}

/** In-memory [FastDao] with the same query semantics as the Room implementation. */
class FakeFastDao : FastDao {
    private val rows = MutableStateFlow<List<FastEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun insert(fast: FastEntity): Long {
        val id = if (fast.id != 0L) fast.id else nextId++
        nextId = maxOf(nextId, id + 1)
        rows.value = rows.value + fast.copy(id = id)
        return id
    }

    override suspend fun update(fast: FastEntity) {
        rows.value = rows.value.map { if (it.id == fast.id) fast else it }
    }

    override suspend fun delete(fast: FastEntity) {
        rows.value = rows.value.filterNot { it.id == fast.id }
    }

    override fun observeAll(): Flow<List<FastEntity>> = rows.map { list -> list.sortedByDescending { it.startAt } }

    override suspend fun getAll(): List<FastEntity> = rows.value.sortedBy { it.startAt }

    override fun observeActive(): Flow<FastEntity?> = rows.map { list -> list.firstOrNull { it.endAt == null } }

    override suspend fun getActive(): FastEntity? = rows.value.firstOrNull { it.endAt == null }

    override suspend fun getById(id: Long): FastEntity? = rows.value.firstOrNull { it.id == id }

    override suspend fun findOverlapping(start: Instant, end: Instant, excludeId: Long): List<FastEntity> = rows.value.filter {
        it.id != excludeId && it.startAt < end &&
            (it.endAt == null || it.endAt > start)
    }

    override suspend fun deleteAll() {
        rows.value = emptyList()
    }
}

fun fast(start: String, end: String?, targetHours: Int = 16, id: Long = 0) = FastEntity(
    id = id,
    startAt = Instant.parse(start),
    endAt = end?.let(Instant::parse),
    targetMinutes = targetHours * 60,
    scheduleId = null,
    endedEarly = false,
    note = null
)
