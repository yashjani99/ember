package ca.yashjani.ember.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import ca.yashjani.ember.data.db.DatabaseKeyProvider
import ca.yashjani.ember.data.db.EmberDatabase
import ca.yashjani.ember.data.db.FastDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context, keyProvider: DatabaseKeyProvider): EmberDatabase {
        System.loadLibrary("sqlcipher")
        return Room
            .databaseBuilder(context, EmberDatabase::class.java, EmberDatabase.NAME)
            .openHelperFactory(SupportOpenHelperFactory(keyProvider.getOrCreatePassphrase()))
            .build()
    }

    @Provides
    fun provideFastDao(db: EmberDatabase): FastDao = db.fastDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("ember_settings") }
        )
}
