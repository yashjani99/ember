package ca.yashjani.ember.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        FastEntity::class,
        ScheduleEntity::class,
        WeightEntry::class,
        GlucoseEntry::class,
        BpEntry::class,
        BadgeUnlock::class,
        GoalEntity::class
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@TypeConverters(Converters::class)
abstract class EmberDatabase : RoomDatabase() {
    abstract fun fastDao(): FastDao

    abstract fun scheduleDao(): ScheduleDao

    abstract fun logDao(): LogDao

    abstract fun badgeDao(): BadgeDao

    abstract fun goalDao(): GoalDao

    companion object {
        const val NAME = "ember.db"
    }
}
