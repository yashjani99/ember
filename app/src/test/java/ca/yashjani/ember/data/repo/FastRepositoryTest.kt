package ca.yashjani.ember.data.repo

import ca.yashjani.ember.data.repo.FastValidationException.Reason
import ca.yashjani.ember.testing.FakeFastDao
import ca.yashjani.ember.testing.FakeTimeSource
import ca.yashjani.ember.testing.fast
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FastRepositoryTest {
    private val time = FakeTimeSource()
    private val dao = FakeFastDao()
    private var changes = 0
    private val repo = FastRepository(dao, time, setOf(FastChangeListener { changes++ }))

    private suspend fun expectFailure(reason: Reason, block: suspend () -> Unit) {
        try {
            block()
            fail("Expected $reason")
        } catch (e: FastValidationException) {
            assertEquals(reason, e.reason)
        }
    }

    @Test
    fun `idle to fasting to ended`() = runTest {
        assertNull(repo.getActive())
        val started = repo.start(targetMinutes = 16 * 60)
        assertEquals(started, repo.getActive())
        time.advanceHours(16)
        val ended = repo.end()
        assertNull(repo.getActive())
        assertEquals(time.now, ended.endAt)
        assertFalse(ended.endedEarly)
        assertEquals(2, changes)
    }

    @Test
    fun `only one active fast at a time`() = runTest {
        repo.start(16 * 60)
        expectFailure(Reason.ALREADY_FASTING) { repo.start(16 * 60) }
    }

    @Test
    fun `ending early keeps the real duration and flags it`() = runTest {
        val started = repo.start(16 * 60)
        time.advanceHours(10)
        val ended = repo.end()
        assertTrue(ended.endedEarly)
        assertEquals(started.startAt.plusSeconds(10 * 3600), ended.endAt)
    }

    @Test
    fun `cannot end when idle`() = runTest { expectFailure(Reason.NOT_FASTING) { repo.end() } }

    @Test
    fun `cannot start in the future`() = runTest {
        expectFailure(Reason.START_IN_FUTURE) { repo.start(16 * 60, startAt = time.now.plusSeconds(60)) }
    }

    @Test
    fun `backdated start is allowed`() = runTest {
        val earlier = time.now.minusSeconds(3 * 3600)
        assertEquals(earlier, repo.start(16 * 60, startAt = earlier).startAt)
    }

    @Test
    fun `backdated start may not overlap a finished fast`() = runTest {
        dao.insert(fast("2026-06-01T00:00:00Z", "2026-06-01T10:00:00Z"))
        expectFailure(Reason.OVERLAPS) { repo.start(16 * 60, startAt = Instant.parse("2026-06-01T09:00:00Z")) }
    }

    @Test
    fun `edit fixes start and end and recomputes the early flag`() = runTest {
        val id = dao.insert(fast("2026-05-30T20:00:00Z", "2026-05-31T06:00:00Z"))
        val edited = repo.edit(id, Instant.parse("2026-05-30T14:00:00Z"), Instant.parse("2026-05-31T06:00:00Z"))
        assertFalse(edited.endedEarly)
    }

    @Test
    fun `edit rejects end before start, future times and overlaps`() = runTest {
        val a = dao.insert(fast("2026-05-29T20:00:00Z", "2026-05-30T12:00:00Z"))
        val b = dao.insert(fast("2026-05-30T20:00:00Z", "2026-05-31T12:00:00Z"))
        expectFailure(Reason.END_BEFORE_START) {
            repo.edit(b, Instant.parse("2026-05-31T12:00:00Z"), Instant.parse("2026-05-31T11:00:00Z"))
        }
        expectFailure(Reason.END_IN_FUTURE) {
            repo.edit(b, Instant.parse("2026-05-30T20:00:00Z"), time.now.plusSeconds(1))
        }
        expectFailure(Reason.OVERLAPS) {
            repo.edit(b, Instant.parse("2026-05-30T10:00:00Z"), Instant.parse("2026-05-31T12:00:00Z"))
        }
        // Editing a fast without moving it never conflicts with itself.
        repo.edit(a, Instant.parse("2026-05-29T20:00:00Z"), Instant.parse("2026-05-30T12:00:00Z"))
    }

    @Test
    fun `editing the active fast start time`() = runTest {
        val active = repo.start(16 * 60)
        val moved = repo.edit(active.id, time.now.minusSeconds(2 * 3600), null)
        assertNull(moved.endAt)
        assertEquals(time.now.minusSeconds(2 * 3600), moved.startAt)
    }

    @Test
    fun `changing the active target`() = runTest {
        repo.start(16 * 60)
        assertEquals(18 * 60, repo.changeActiveTarget(18 * 60).targetMinutes)
    }

    @Test
    fun `delete removes the fast`() = runTest {
        val id = dao.insert(fast("2026-05-29T20:00:00Z", "2026-05-30T12:00:00Z"))
        repo.delete(id)
        assertTrue(repo.getAll().isEmpty())
    }
}
