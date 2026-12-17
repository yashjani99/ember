package ca.yashjani.ember.data.healthconnect

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.BloodGlucose
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Pressure
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.BpEntry
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.GlucoseEntry
import ca.yashjani.ember.data.db.LogDao
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.db.WeightEntry
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException

/**
 * Health Connect read/write (plan §15). Permissions are requested per data type, only for the logs
 * the user turned on. Sync is incremental via change tokens; records this app wrote are recognised
 * by their Health Connect id (stored locally) and data origin, so nothing is duplicated.
 */
@Singleton
class HealthConnectManager
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val logDao: LogDao,
    private val settings: SettingsRepository,
    private val time: TimeSource
) {
    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val client: HealthConnectClient? get() = if (isAvailable) HealthConnectClient.getOrCreate(context) else null

    /** Read + write permissions for the logs that are switched on (height comes with weight, for BMI). */
    fun permissionsFor(s: UserSettings): Set<String> {
        val types = mutableListOf<KClass<out Record>>()
        if (s.trackWeight) types += listOf(WeightRecord::class, HeightRecord::class)
        if (s.trackGlucose) types += BloodGlucoseRecord::class
        if (s.trackBp) types += BloodPressureRecord::class
        return types.flatMap { listOf(HealthPermission.getReadPermission(it), HealthPermission.getWritePermission(it)) }.toSet()
    }

    suspend fun grantedPermissions(): Set<String> = client?.permissionController?.getGrantedPermissions() ?: emptySet()

    private suspend fun canWrite(type: KClass<out Record>): Boolean {
        val s = settings.current()
        return s.healthConnectEnabled && HealthPermission.getWritePermission(type) in grantedPermissions()
    }

    private suspend fun canRead(type: KClass<out Record>): Boolean {
        val s = settings.current()
        return s.healthConnectEnabled && HealthPermission.getReadPermission(type) in grantedPermissions()
    }

    // ---- Writes (manual entries are mirrored into Health Connect) ----

    suspend fun writeWeight(entry: WeightEntry): String? = insert(WeightRecord::class) {
        WeightRecord(entry.at, offset(entry.at), Mass.kilograms(entry.kg), Metadata.manualEntry("ember-weight-${entry.id}"))
    }

    suspend fun writeHeight(cm: Double): String? = insert(HeightRecord::class) {
        val now = time.now()
        HeightRecord(now, offset(now), Length.meters(cm / 100), Metadata.manualEntry())
    }

    suspend fun writeGlucose(entry: GlucoseEntry): String? = insert(BloodGlucoseRecord::class) {
        BloodGlucoseRecord(
            entry.at,
            offset(entry.at),
            Metadata.manualEntry("ember-glucose-${entry.id}"),
            BloodGlucose.millimolesPerLiter(entry.mmolL),
            BloodGlucoseRecord.SPECIMEN_SOURCE_UNKNOWN,
            MealType.MEAL_TYPE_UNKNOWN,
            entry.context.toRelationToMeal()
        )
    }

    suspend fun writeBp(entry: BpEntry): String? = insert(BloodPressureRecord::class) {
        BloodPressureRecord(
            entry.at,
            offset(entry.at),
            Metadata.manualEntry("ember-bp-${entry.id}"),
            Pressure.millimetersOfMercury(entry.systolic.toDouble()),
            Pressure.millimetersOfMercury(entry.diastolic.toDouble()),
            BloodPressureRecord.BODY_POSITION_UNKNOWN,
            BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN
        )
    }

    /** Deletes a record this app wrote (Health Connect only lets apps delete their own records). */
    suspend fun delete(type: KClass<out Record>, hcId: String) {
        if (!canWrite(type)) return
        safely { client?.deleteRecords(type, listOf(hcId), emptyList()) }
    }

    // ---- Reads / sync ----

    /** Incremental sync for every enabled type. Safe to call often. */
    suspend fun sync() {
        val s = settings.current()
        if (!s.healthConnectEnabled || !isAvailable) return
        if (s.trackWeight) syncType(WeightRecord::class, "weight")
        if (s.trackGlucose) syncType(BloodGlucoseRecord::class, "glucose")
        if (s.trackBp) syncType(BloodPressureRecord::class, "bp")
        if (s.trackWeight && s.heightCm == null) latestHeightCm()?.let { settings.setHeightCm(it) }
    }

    private suspend fun latestHeightCm(): Double? {
        if (!canRead(HeightRecord::class)) return null
        return safely {
            client
                ?.readRecords(ReadRecordsRequest(HeightRecord::class, TimeRangeFilter.after(time.now().minus(Duration.ofDays(3650)))))
                ?.records
                ?.maxByOrNull { it.time }
                ?.height
                ?.inMeters
                ?.times(100)
        }
    }

    private suspend fun <T : Record> syncType(type: KClass<T>, key: String) {
        if (!canRead(type)) return
        val c = client ?: return
        safely {
            var token = settings.healthConnectToken(key)
            if (token == null) {
                // First sync: import the last year, then start following changes.
                var pageToken: String? = null
                do {
                    val response =
                        c.readRecords(
                            ReadRecordsRequest(
                                recordType = type,
                                timeRangeFilter = TimeRangeFilter.after(time.now().minus(Duration.ofDays(365))),
                                pageSize = 1000,
                                pageToken = pageToken
                            )
                        )
                    response.records.forEach { upsert(it) }
                    pageToken = response.pageToken
                } while (pageToken != null)
                settings.setHealthConnectToken(key, c.getChangesToken(ChangesTokenRequest(setOf(type))))
                return@safely
            }
            do {
                val changes = c.getChanges(token!!)
                if (changes.changesTokenExpired) {
                    settings.setHealthConnectToken(key, null)
                    syncType(type, key)
                    return@safely
                }
                changes.changes.forEach { change ->
                    when (change) {
                        is UpsertionChange -> upsert(change.record)
                        is DeletionChange -> deleteLocal(change.recordId)
                    }
                }
                token = changes.nextChangesToken
                settings.setHealthConnectToken(key, token)
            } while (changes.hasMore)
        }
    }

    /** Insert or update a record from Health Connect, skipping our own writes (de-duplication). */
    private suspend fun upsert(record: Record) {
        val id = record.metadata.id
        val ours = record.metadata.dataOrigin.packageName == context.packageName
        when (record) {
            is WeightRecord -> {
                val existing = logDao.weightByHcId(id)
                if (existing != null) {
                    logDao.updateWeight(existing.copy(at = record.time, kg = record.weight.inKilograms))
                } else if (!ours) {
                    logDao.insertWeight(
                        WeightEntry(
                            at = record.time,
                            kg = record.weight.inKilograms,
                            source = LogSource.HEALTH_CONNECT,
                            hcRecordId = id
                        )
                    )
                }
            }

            is BloodGlucoseRecord -> {
                val existing = logDao.glucoseByHcId(id)
                val ctx = record.relationToMeal.toGlucoseContext()
                if (existing != null) {
                    logDao.updateGlucose(existing.copy(at = record.time, mmolL = record.level.inMillimolesPerLiter, context = ctx))
                } else if (!ours) {
                    logDao.insertGlucose(
                        GlucoseEntry(
                            at = record.time,
                            mmolL = record.level.inMillimolesPerLiter,
                            context = ctx,
                            source = LogSource.HEALTH_CONNECT,
                            hcRecordId = id
                        )
                    )
                }
            }

            is BloodPressureRecord -> {
                val existing = logDao.bpByHcId(id)
                val sys = record.systolic.inMillimetersOfMercury.toInt()
                val dia = record.diastolic.inMillimetersOfMercury.toInt()
                if (existing != null) {
                    logDao.updateBp(existing.copy(at = record.time, systolic = sys, diastolic = dia))
                } else if (!ours) {
                    logDao.insertBp(
                        BpEntry(
                            at = record.time,
                            systolic = sys,
                            diastolic = dia,
                            pulse = null,
                            source = LogSource.HEALTH_CONNECT,
                            hcRecordId = id
                        )
                    )
                }
            }

            else -> Unit
        }
    }

    private suspend fun deleteLocal(hcId: String) {
        logDao.deleteWeightByHcId(hcId)
        logDao.deleteGlucoseByHcId(hcId)
        logDao.deleteBpByHcId(hcId)
    }

    private suspend fun insert(type: KClass<out Record>, build: () -> Record): String? {
        if (!canWrite(type)) return null
        return safely { client?.insertRecords(listOf(build()))?.recordIdsList?.firstOrNull() }
    }

    private fun offset(at: Instant) = time.zone().rules.getOffset(at)

    /** Health Connect calls can fail (permission revoked, service updating). Logs stay usable either way. */
    private suspend fun <T> safely(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // No health values are ever logged — only the failure type.
        Log.w("HealthConnect", "Health Connect call failed: ${e.javaClass.simpleName}")
        null
    }
}

fun GlucoseContext.toRelationToMeal(): Int = when (this) {
    GlucoseContext.FASTING -> BloodGlucoseRecord.RELATION_TO_MEAL_FASTING
    GlucoseContext.BEFORE_MEAL -> BloodGlucoseRecord.RELATION_TO_MEAL_BEFORE_MEAL
    GlucoseContext.AFTER_MEAL -> BloodGlucoseRecord.RELATION_TO_MEAL_AFTER_MEAL
    GlucoseContext.OTHER -> BloodGlucoseRecord.RELATION_TO_MEAL_GENERAL
}

fun Int.toGlucoseContext(): GlucoseContext = when (this) {
    BloodGlucoseRecord.RELATION_TO_MEAL_FASTING -> GlucoseContext.FASTING
    BloodGlucoseRecord.RELATION_TO_MEAL_BEFORE_MEAL -> GlucoseContext.BEFORE_MEAL
    BloodGlucoseRecord.RELATION_TO_MEAL_AFTER_MEAL -> GlucoseContext.AFTER_MEAL
    else -> GlucoseContext.OTHER
}
