package ca.yashjani.ember.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies the database is SQLCipher-encrypted on disk (plan §12 "DB unreadable without key"). */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "encryption-test.db"
    private lateinit var db: EmberDatabase

    @Before
    fun setUp() {
        System.loadLibrary("sqlcipher")
        context.deleteDatabase(dbName)
        val passphrase = DatabaseKeyProvider(context).getOrCreatePassphrase()
        db =
            Room
                .databaseBuilder(context, EmberDatabase::class.java, dbName)
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun writesReadBackAndFileIsNotPlainSqlite() = runTest {
        val fast =
            FastEntity(
                startAt = Instant.parse("2026-12-01T20:00:00Z"),
                endAt = null,
                targetMinutes = 16 * 60,
                scheduleId = null,
                endedEarly = false,
                note = null
            )
        val id = db.fastDao().insert(fast)
        assertEquals(fast.copy(id = id), db.fastDao().getById(id))

        db.close()
        val header = ByteArray(16)
        context.getDatabasePath(dbName).inputStream().use { it.read(header) }
        assertFalse(
            "Database file has a plaintext SQLite header",
            header.decodeToString().startsWith("SQLite format 3")
        )
    }
}
