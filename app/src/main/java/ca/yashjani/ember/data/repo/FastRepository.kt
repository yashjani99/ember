package ca.yashjani.ember.data.repo

import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.FastDao
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.domain.fasting.FastMath
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Something that reacts after fasts change (widget refresh, alarm rescheduling, badge checks). */
fun interface FastChangeListener {
    suspend fun onFastsChanged()
}

class FastValidationException(val reason: Reason) : IllegalArgumentException(reason.message) {
    enum class Reason(val message: String) {
        ALREADY_FASTING("A fast is already running."),
        NOT_FASTING("There's no fast running."),
        START_IN_FUTURE("A fast can't start in the future."),
        END_IN_FUTURE("A fast can't end in the future."),
        END_BEFORE_START("The end has to be after the start."),
        OVERLAPS("That time overlaps another fast."),
        NOT_FOUND("That fast no longer exists."),
        BAD_TARGET("Pick a fasting length first.")
    }
}

/**
 * The only writer of fasts. Enforces the rules from plan §4: one active fast at a time, no
 * overlapping fasts, nothing in the future. A [Mutex] serialises writes from the app, widget and
 * notification actions (all run in this process).
 */
@Singleton
class FastRepository
@Inject
constructor(
    private val dao: FastDao,
    private val time: TimeSource,
    private val listeners: Set<@JvmSuppressWildcards FastChangeListener>
) {
    private val mutex = Mutex()

    fun observeAll(): Flow<List<FastEntity>> = dao.observeAll()

    fun observeActive(): Flow<FastEntity?> = dao.observeActive()

    suspend fun getActive(): FastEntity? = dao.getActive()

    suspend fun getAll(): List<FastEntity> = dao.getAll()

    suspend fun start(targetMinutes: Int, scheduleId: Long? = null, startAt: Instant = time.now()): FastEntity = mutate {
        if (targetMinutes <= 0) fail(FastValidationException.Reason.BAD_TARGET)
        if (dao.getActive() != null) fail(FastValidationException.Reason.ALREADY_FASTING)
        if (startAt.isAfter(time.now())) fail(FastValidationException.Reason.START_IN_FUTURE)
        if (dao.findOverlapping(startAt, time.now(), excludeId = 0).isNotEmpty()) {
            fail(FastValidationException.Reason.OVERLAPS)
        }
        val fast =
            FastEntity(
                startAt = startAt,
                endAt = null,
                targetMinutes = targetMinutes,
                scheduleId = scheduleId,
                endedEarly = false,
                note = null
            )
        fast.copy(id = dao.insert(fast))
    }

    /** Ends the active fast. It keeps its real duration and counts toward totals even if short (plan §2.4). */
    suspend fun end(endAt: Instant = time.now()): FastEntity = mutate {
        val active = dao.getActive() ?: fail(FastValidationException.Reason.NOT_FASTING)
        if (endAt.isAfter(time.now())) fail(FastValidationException.Reason.END_IN_FUTURE)
        if (!endAt.isAfter(active.startAt)) fail(FastValidationException.Reason.END_BEFORE_START)
        val ended = active.copy(
            endAt = endAt,
            endedEarly = endedEarly(active.startAt, endAt, active.targetMinutes)
        )
        dao.update(ended)
        ended
    }

    /** Fix start/end times after the fact (plan §2.5). For an active fast pass `endAt = null`. */
    suspend fun edit(id: Long, startAt: Instant, endAt: Instant?, targetMinutes: Int? = null): FastEntity = mutate {
        val existing = dao.getById(id) ?: fail(FastValidationException.Reason.NOT_FOUND)
        val now = time.now()
        if (startAt.isAfter(now)) fail(FastValidationException.Reason.START_IN_FUTURE)
        if (endAt != null && endAt.isAfter(now)) fail(FastValidationException.Reason.END_IN_FUTURE)
        if (endAt != null && !endAt.isAfter(startAt)) fail(FastValidationException.Reason.END_BEFORE_START)
        // Re-opening a finished fast is only allowed when nothing else is running.
        if (existing.endAt != null && endAt == null && dao.getActive() != null) {
            fail(FastValidationException.Reason.ALREADY_FASTING)
        }
        if (dao.findOverlapping(startAt, endAt ?: now, excludeId = id).isNotEmpty()) {
            fail(FastValidationException.Reason.OVERLAPS)
        }
        val target = targetMinutes ?: existing.targetMinutes
        val updated =
            existing.copy(
                startAt = startAt,
                endAt = endAt,
                targetMinutes = target,
                endedEarly = endAt != null && endedEarly(startAt, endAt, target)
            )
        dao.update(updated)
        updated
    }

    /** Change the goal of the running fast (e.g. user switched rhythm mid-fast). */
    suspend fun changeActiveTarget(targetMinutes: Int): FastEntity = mutate {
        if (targetMinutes <= 0) fail(FastValidationException.Reason.BAD_TARGET)
        val active = dao.getActive() ?: fail(FastValidationException.Reason.NOT_FASTING)
        active.copy(targetMinutes = targetMinutes).also { dao.update(it) }
    }

    suspend fun delete(id: Long) {
        mutate { dao.getById(id)?.let { dao.delete(it) } }
    }

    /** Used by restore: replace everything. */
    suspend fun replaceAll(fasts: List<FastEntity>) {
        mutate {
            dao.deleteAll()
            fasts.forEach { dao.insert(it) }
        }
    }

    private fun endedEarly(start: Instant, end: Instant, targetMinutes: Int) =
        FastMath.progress(FastMath.elapsed(start, end), targetMinutes) < 1f

    private suspend fun <T> mutate(block: suspend () -> T): T {
        val result = mutex.withLock { block() }
        listeners.forEach { listener ->
            try {
                listener.onFastsChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failing side effect (e.g. widget refresh) must never undo or block a saved fast.
                android.util.Log.w("FastRepository", "Fast change listener failed", e)
            }
        }
        return result
    }

    private fun fail(reason: FastValidationException.Reason): Nothing = throw FastValidationException(reason)
}
