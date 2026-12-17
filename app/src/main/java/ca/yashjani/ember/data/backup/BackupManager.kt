package ca.yashjani.ember.data.backup

import androidx.room.withTransaction
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.EmberDatabase
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.work.AlarmScheduler
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface BackupResult {
    data object Done : BackupResult

    data object NoBackupFound : BackupResult

    data object WrongPassphrase : BackupResult

    data object NoPassphrase : BackupResult

    data class NeedsConsent(val auth: DriveAuth.NeedsConsent) : BackupResult

    data class Failed(val message: String) : BackupResult
}

/** Encrypted Google Drive backup and restore (plan §19, §10). Only runs when the user turned it on. */
@Singleton
class BackupManager
@Inject
constructor(
    private val db: EmberDatabase,
    private val settings: SettingsRepository,
    private val keys: BackupKeyStore,
    private val drive: DriveClient,
    private val time: TimeSource,
    private val alarms: AlarmScheduler
) {
    val hasPassphrase: Boolean get() = keys.hasKey

    /** Sets (or changes) the backup passphrase on this device. */
    suspend fun setPassphrase(passphrase: CharArray) = withContext(Dispatchers.Default) {
        val salt = BackupCrypto.newSalt()
        keys.save(salt, BackupCrypto.deriveKey(passphrase, salt))
    }

    suspend fun backupNow(): BackupResult = guarded {
        val (salt, key) = keys.load() ?: return@guarded BackupResult.NoPassphrase
        when (val auth = drive.authorize()) {
            is DriveAuth.NeedsConsent -> BackupResult.NeedsConsent(auth)

            is DriveAuth.Token -> {
                val blob = withContext(Dispatchers.Default) { BackupCrypto.encrypt(snapshot().encode(), key, salt) }
                drive.upload(auth.accessToken, blob)
                settings.setLastBackupAt(time.now().toEpochMilli())
                BackupResult.Done
            }
        }
    }

    suspend fun restore(passphrase: CharArray): BackupResult = guarded {
        when (val auth = drive.authorize()) {
            is DriveAuth.NeedsConsent -> BackupResult.NeedsConsent(auth)

            is DriveAuth.Token -> {
                val blob = drive.download(auth.accessToken) ?: return@guarded BackupResult.NoBackupFound
                val salt = BackupCrypto.saltOf(blob)
                val key = withContext(Dispatchers.Default) { BackupCrypto.deriveKey(passphrase, salt) }
                val plain =
                    try {
                        BackupCrypto.decrypt(blob, key)
                    } catch (_: AEADBadTagException) {
                        return@guarded BackupResult.WrongPassphrase
                    }
                apply(Snapshot.decode(plain))
                keys.save(salt, key)
                settings.setBackupEnabled(true)
                alarms.rescheduleAll()
                BackupResult.Done
            }
        }
    }

    suspend fun backupExists(): Boolean? = runCatching {
        when (val auth = drive.authorize()) {
            is DriveAuth.Token -> drive.findBackupId(auth.accessToken) != null
            is DriveAuth.NeedsConsent -> null
        }
    }.getOrNull()

    suspend fun deleteRemote(): BackupResult = guarded {
        when (val auth = drive.authorize()) {
            is DriveAuth.NeedsConsent -> BackupResult.NeedsConsent(auth)

            is DriveAuth.Token -> {
                drive.deleteBackup(auth.accessToken)
                BackupResult.Done
            }
        }
    }

    suspend fun snapshot(): Snapshot = Snapshot(
        createdAt = time.now().toEpochMilli(),
        fasts = db.fastDao().getAll().map { it.toDto() },
        schedules = db.scheduleDao().getAll().map { it.toDto() },
        weights = db.logDao().getWeights().map { it.toDto() },
        glucose = db.logDao().getGlucose().map { it.toDto() },
        bp = db.logDao().getBp().map { it.toDto() },
        badges = db.badgeDao().getAll().map { it.toDto() },
        goals = db.goalDao().getAll().map { it.toDto() },
        settings = settings.exportRaw()
    )

    private suspend fun apply(s: Snapshot) {
        db.withTransaction {
            db.fastDao().deleteAll()
            db.scheduleDao().deleteAll()
            db.logDao().deleteAllWeights()
            db.logDao().deleteAllGlucose()
            db.logDao().deleteAllBp()
            db.badgeDao().deleteAll()
            db.goalDao().deleteAll()
            s.fasts.forEach { db.fastDao().insert(it.toEntity()) }
            db.scheduleDao().insertAll(s.schedules.map { it.toEntity() })
            s.weights.forEach { db.logDao().insertWeight(it.toEntity()) }
            s.glucose.forEach { db.logDao().insertGlucose(it.toEntity()) }
            s.bp.forEach { db.logDao().insertBp(it.toEntity()) }
            db.badgeDao().insertAll(s.badges.map { it.toEntity() })
            db.goalDao().insertAll(s.goals.map { it.toEntity() })
        }
        settings.importRaw(s.settings)
    }

    private suspend fun guarded(block: suspend () -> BackupResult): BackupResult = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        BackupResult.Failed(
            when (e) {
                is java.net.UnknownHostException, is java.net.SocketTimeoutException -> "No internet connection."
                is IllegalArgumentException -> "That file isn't an Ember backup."
                else -> e.message ?: "Something went wrong."
            }
        )
    }
}
