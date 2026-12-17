package ca.yashjani.ember.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [FastEntity::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class EmberDatabase : RoomDatabase() {
    abstract fun fastDao(): FastDao

    companion object {
        const val NAME = "ember.db"
    }
}
