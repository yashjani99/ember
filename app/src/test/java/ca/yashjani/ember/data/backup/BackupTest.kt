package ca.yashjani.ember.data.backup

import ca.yashjani.ember.data.db.BadgeUnlock
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.GlucoseEntry
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.db.ScheduleEntity
import ca.yashjani.ember.data.export.DataExporter
import ca.yashjani.ember.domain.logs.Units
import ca.yashjani.ember.testing.fast
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class BackupTest {
    @Test
    fun `backup round-trips with the right passphrase`() {
        val salt = BackupCrypto.newSalt()
        val key = BackupCrypto.deriveKey("correct horse".toCharArray(), salt)
        val plain = "hello ember".toByteArray()
        val blob = BackupCrypto.encrypt(plain, key, salt)
        assertFalse(blob.decodeToString().contains("hello"))
        assertArrayEquals(salt, BackupCrypto.saltOf(blob))
        val again = BackupCrypto.deriveKey("correct horse".toCharArray(), BackupCrypto.saltOf(blob))
        assertArrayEquals(plain, BackupCrypto.decrypt(blob, again))
    }

    @Test
    fun `wrong passphrase or tampering is rejected`() {
        val salt = BackupCrypto.newSalt()
        val blob = BackupCrypto.encrypt("data".toByteArray(), BackupCrypto.deriveKey("right".toCharArray(), salt), salt)
        try {
            BackupCrypto.decrypt(blob, BackupCrypto.deriveKey("wrong".toCharArray(), salt))
            fail("wrong passphrase accepted")
        } catch (_: AEADBadTagException) {
        }
        val tampered = blob.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        try {
            BackupCrypto.decrypt(tampered, BackupCrypto.deriveKey("right".toCharArray(), salt))
            fail("tampered file accepted")
        } catch (_: AEADBadTagException) {
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `non-backup files are rejected`() {
        BackupCrypto.saltOf("not a backup at all, definitely not".toByteArray())
    }

    @Test
    fun `snapshot survives encode and decode`() {
        val snapshot =
            Snapshot(
                createdAt = 1L,
                fasts = listOf(fast("2026-06-01T00:00:00Z", "2026-06-01T16:00:00Z", id = 7).toDto()),
                schedules = listOf(ScheduleEntity(1, "16:8", 960, true, mapOf(DayOfWeek.MONDAY to LocalTime.of(20, 0))).toDto()),
                weights = emptyList(),
                glucose = listOf(
                    GlucoseEntry(at = Instant.EPOCH, mmolL = 5.4, context = GlucoseContext.FASTING, source = LogSource.MANUAL).toDto()
                ),
                bp = emptyList(),
                badges = listOf(BadgeUnlock("first_fast", Instant.EPOCH).toDto()),
                goals = emptyList(),
                settings = mapOf("name" to "s:Ash")
            )
        val back = Snapshot.decode(snapshot.encode())
        assertEquals(snapshot, back)
        assertEquals(7L, back.fasts.first().toEntity().id)
        assertEquals(LocalTime.of(20, 0), back.schedules.first().toEntity().startTimes[DayOfWeek.MONDAY])
    }

    @Test
    fun `csv quoting follows RFC 4180`() {
        assertEquals("plain", DataExporter.csv("plain"))
        assertEquals("\"a,b\"", DataExporter.csv("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", DataExporter.csv("say \"hi\""))
    }

    @Test
    fun `glucose and weight unit conversions`() {
        assertEquals(5.55, Units.mgdlToMmol(100.0), 0.01)
        assertEquals(100.0, Units.mmolToMgdl(Units.mgdlToMmol(100.0)), 1e-9)
        assertEquals(220.46, Units.kgToLb(100.0), 0.01)
        assertEquals(24.69, Units.bmi(80.0, 180.0), 0.01)
    }
}
