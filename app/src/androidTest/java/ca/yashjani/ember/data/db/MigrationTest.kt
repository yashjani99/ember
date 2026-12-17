package ca.yashjani.ember.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every schema version must upgrade cleanly with data intact (plan §12, restore onto newer versions). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), EmberDatabase::class.java)

    @Test
    fun migrate1To2KeepsFasts() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                "INSERT INTO fasts (id, startAt, endAt, targetMinutes, scheduleId, endedEarly, note) " +
                    "VALUES (1, 1780000000000, 1780057600000, 960, NULL, 0, NULL)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 2, true)
        db.query("SELECT targetMinutes FROM fasts WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(960, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM weight_entries").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    private companion object {
        const val DB = "migration-test"
    }
}
