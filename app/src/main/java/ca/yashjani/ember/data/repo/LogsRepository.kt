package ca.yashjani.ember.data.repo

import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.WeightRecord
import ca.yashjani.ember.data.db.BpEntry
import ca.yashjani.ember.data.db.GlucoseContext
import ca.yashjani.ember.data.db.GlucoseEntry
import ca.yashjani.ember.data.db.LogDao
import ca.yashjani.ember.data.db.LogSource
import ca.yashjani.ember.data.db.WeightEntry
import ca.yashjani.ember.data.healthconnect.HealthConnectManager
import ca.yashjani.ember.data.settings.SettingsRepository
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Optional, quiet health logs (plan §12–15). Never interprets values — logs and charts only. */
@Singleton
class LogsRepository
@Inject
constructor(
    private val dao: LogDao,
    private val healthConnect: HealthConnectManager,
    private val settings: SettingsRepository,
    private val rewards: RewardsRepository
) {
    fun observeWeights(): Flow<List<WeightEntry>> = dao.observeWeights()

    fun observeGlucose(): Flow<List<GlucoseEntry>> = dao.observeGlucose()

    fun observeBp(): Flow<List<BpEntry>> = dao.observeBp()

    suspend fun addWeight(at: Instant, kg: Double) {
        val entry = WeightEntry(at = at, kg = kg, source = LogSource.MANUAL)
        val saved = entry.copy(id = dao.insertWeight(entry))
        healthConnect.writeWeight(saved)?.let { dao.updateWeight(saved.copy(hcRecordId = it)) }
        rewards.evaluate()
    }

    suspend fun addGlucose(at: Instant, mmolL: Double, context: GlucoseContext) {
        val entry = GlucoseEntry(at = at, mmolL = mmolL, context = context, source = LogSource.MANUAL)
        val saved = entry.copy(id = dao.insertGlucose(entry))
        healthConnect.writeGlucose(saved)?.let { dao.updateGlucose(saved.copy(hcRecordId = it)) }
    }

    suspend fun addBp(at: Instant, systolic: Int, diastolic: Int, pulse: Int?) {
        val entry = BpEntry(at = at, systolic = systolic, diastolic = diastolic, pulse = pulse, source = LogSource.MANUAL)
        val saved = entry.copy(id = dao.insertBp(entry))
        healthConnect.writeBp(saved)?.let { dao.updateBp(saved.copy(hcRecordId = it)) }
    }

    suspend fun delete(entry: WeightEntry) {
        dao.deleteWeight(entry)
        if (entry.source == LogSource.MANUAL) entry.hcRecordId?.let { healthConnect.delete(WeightRecord::class, it) }
    }

    suspend fun delete(entry: GlucoseEntry) {
        dao.deleteGlucose(entry)
        if (entry.source == LogSource.MANUAL) entry.hcRecordId?.let { healthConnect.delete(BloodGlucoseRecord::class, it) }
    }

    suspend fun delete(entry: BpEntry) {
        dao.deleteBp(entry)
        if (entry.source == LogSource.MANUAL) entry.hcRecordId?.let { healthConnect.delete(BloodPressureRecord::class, it) }
    }

    suspend fun setHeight(cm: Double) {
        settings.setHeightCm(cm)
        healthConnect.writeHeight(cm)
    }

    suspend fun sync() = healthConnect.sync()
}
