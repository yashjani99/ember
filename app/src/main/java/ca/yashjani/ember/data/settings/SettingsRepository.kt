package ca.yashjani.ember.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import ca.yashjani.ember.domain.fasting.FastingPreset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class WeightUnit { KG, LB }

enum class GlucoseUnit { MMOL_L, MG_DL }

enum class Experience { NEW, SOME, EXPERIENCED }

/** Everything kept in DataStore (plan §4). Health values themselves live in the encrypted database. */
data class UserSettings(
    val name: String? = null,
    val experience: Experience? = null,
    val onboardingDone: Boolean = false,
    val onboardingStep: Int = 0,
    val tourDone: Boolean = false,
    val targetMinutes: Int = FastingPreset.DEFAULT.fastMinutes,
    val activeScheduleId: Long? = null,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val glucoseUnit: GlucoseUnit = GlucoseUnit.MMOL_L,
    val heightCm: Double? = null,
    val trackWeight: Boolean = false,
    val trackGlucose: Boolean = false,
    val trackBp: Boolean = false,
    val healthConnectEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val windowAlertsEnabled: Boolean = true,
    val checkInsEnabled: Boolean = true,
    val backupEnabled: Boolean = false,
    val lastBackupAt: Long? = null,
    val maxStageReached: Int = 0,
    val celebratedStageKey: String? = null,
    val safetyNoteShown: Boolean = false
) {
    val tracksAnyLog: Boolean get() = trackWeight || trackGlucose || trackBp
}

@Singleton
class SettingsRepository
@Inject
constructor(private val store: DataStore<Preferences>) {
    val settings: Flow<UserSettings> = store.data.map(::toSettings).distinctUntilChanged()

    suspend fun current(): UserSettings = settings.first()

    suspend fun update(transform: MutablePreferences.() -> Unit) {
        store.edit { it.transform() }
    }

    suspend fun setName(value: String?) = update {
        putOrRemove(Keys.NAME, value?.trim()?.takeIf(String::isNotEmpty))
    }

    suspend fun setExperience(value: Experience?) = update { putOrRemove(Keys.EXPERIENCE, value?.name) }

    suspend fun setOnboardingStep(step: Int) = update { this[Keys.ONBOARDING_STEP] = step }

    suspend fun setOnboardingDone(done: Boolean) = update { this[Keys.ONBOARDING_DONE] = done }

    suspend fun setTourDone(done: Boolean) = update { this[Keys.TOUR_DONE] = done }

    suspend fun setTargetMinutes(minutes: Int) = update { this[Keys.TARGET_MINUTES] = minutes }

    suspend fun setActiveSchedule(id: Long?, targetMinutes: Int) = update {
        putOrRemove(Keys.ACTIVE_SCHEDULE, id)
        this[Keys.TARGET_MINUTES] = targetMinutes
    }

    suspend fun setWeightUnit(unit: WeightUnit) = update { this[Keys.WEIGHT_UNIT] = unit.name }

    suspend fun setGlucoseUnit(unit: GlucoseUnit) = update { this[Keys.GLUCOSE_UNIT] = unit.name }

    suspend fun setHeightCm(cm: Double?) = update { putOrRemove(Keys.HEIGHT_CM, cm) }

    suspend fun setTracking(weight: Boolean? = null, glucose: Boolean? = null, bp: Boolean? = null) = update {
        weight?.let { this[Keys.TRACK_WEIGHT] = it }
        glucose?.let { this[Keys.TRACK_GLUCOSE] = it }
        bp?.let { this[Keys.TRACK_BP] = it }
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) = update { this[Keys.HC_ENABLED] = enabled }

    suspend fun setAppLock(enabled: Boolean) = update { this[Keys.APP_LOCK] = enabled }

    suspend fun setWindowAlerts(enabled: Boolean) = update { this[Keys.WINDOW_ALERTS] = enabled }

    suspend fun setCheckIns(enabled: Boolean) = update { this[Keys.CHECK_INS] = enabled }

    suspend fun setBackupEnabled(enabled: Boolean) = update { this[Keys.BACKUP_ENABLED] = enabled }

    suspend fun setLastBackupAt(epochMillis: Long?) = update { putOrRemove(Keys.LAST_BACKUP, epochMillis) }

    suspend fun recordStageReached(stage: Int) = update {
        if (stage > (this[Keys.MAX_STAGE] ?: 0)) this[Keys.MAX_STAGE] = stage
    }

    suspend fun setCelebratedStageKey(key: String) = update { this[Keys.CELEBRATED_STAGE] = key }

    suspend fun setSafetyNoteShown() = update { this[Keys.SAFETY_NOTE] = true }

    suspend fun healthConnectToken(type: String): String? = store.data.first()[stringPreferencesKey("hc_token_$type")]

    suspend fun setHealthConnectToken(type: String, token: String?) = update { putOrRemove(stringPreferencesKey("hc_token_$type"), token) }

    /** Raw snapshot for encrypted backups. */
    suspend fun exportRaw(): Map<String, String> = store.data
        .first()
        .asMap()
        .filterKeys { !it.name.startsWith("hc_token_") }
        .map { (k, v) -> k.name to "${typeTag(v)}:$v" }
        .toMap()

    suspend fun importRaw(values: Map<String, String>) = store.edit { prefs ->
        prefs.clear()
        values.forEach { (name, tagged) ->
            val tag = tagged.substringBefore(':')
            val raw = tagged.substringAfter(':')
            when (tag) {
                "b" -> prefs[booleanPreferencesKey(name)] = raw.toBoolean()
                "i" -> prefs[intPreferencesKey(name)] = raw.toInt()
                "l" -> prefs[longPreferencesKey(name)] = raw.toLong()
                "d" -> prefs[doublePreferencesKey(name)] = raw.toDouble()
                "s" -> prefs[stringPreferencesKey(name)] = raw
            }
        }
    }

    suspend fun clear() = store.edit { it.clear() }

    private fun typeTag(value: Any): String = when (value) {
        is Boolean -> "b"
        is Int -> "i"
        is Long -> "l"
        is Double -> "d"
        else -> "s"
    }

    private fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private fun toSettings(p: Preferences) = UserSettings(
        name = p[Keys.NAME],
        experience = p[Keys.EXPERIENCE]?.let { runCatching { Experience.valueOf(it) }.getOrNull() },
        onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
        onboardingStep = p[Keys.ONBOARDING_STEP] ?: 0,
        tourDone = p[Keys.TOUR_DONE] ?: false,
        targetMinutes = p[Keys.TARGET_MINUTES] ?: FastingPreset.DEFAULT.fastMinutes,
        activeScheduleId = p[Keys.ACTIVE_SCHEDULE],
        weightUnit =
            p[Keys.WEIGHT_UNIT]?.let { runCatching { WeightUnit.valueOf(it) }.getOrNull() } ?: WeightUnit.KG,
        glucoseUnit =
            p[Keys.GLUCOSE_UNIT]?.let { runCatching { GlucoseUnit.valueOf(it) }.getOrNull() }
                ?: GlucoseUnit.MMOL_L,
        heightCm = p[Keys.HEIGHT_CM],
        trackWeight = p[Keys.TRACK_WEIGHT] ?: false,
        trackGlucose = p[Keys.TRACK_GLUCOSE] ?: false,
        trackBp = p[Keys.TRACK_BP] ?: false,
        healthConnectEnabled = p[Keys.HC_ENABLED] ?: false,
        appLockEnabled = p[Keys.APP_LOCK] ?: false,
        windowAlertsEnabled = p[Keys.WINDOW_ALERTS] ?: true,
        checkInsEnabled = p[Keys.CHECK_INS] ?: true,
        backupEnabled = p[Keys.BACKUP_ENABLED] ?: false,
        lastBackupAt = p[Keys.LAST_BACKUP],
        maxStageReached = p[Keys.MAX_STAGE] ?: 0,
        celebratedStageKey = p[Keys.CELEBRATED_STAGE],
        safetyNoteShown = p[Keys.SAFETY_NOTE] ?: false
    )

    private object Keys {
        val NAME = stringPreferencesKey("name")
        val EXPERIENCE = stringPreferencesKey("experience")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val TOUR_DONE = booleanPreferencesKey("tour_done")
        val TARGET_MINUTES = intPreferencesKey("target_minutes")
        val ACTIVE_SCHEDULE = longPreferencesKey("active_schedule")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val GLUCOSE_UNIT = stringPreferencesKey("glucose_unit")
        val HEIGHT_CM = doublePreferencesKey("height_cm")
        val TRACK_WEIGHT = booleanPreferencesKey("track_weight")
        val TRACK_GLUCOSE = booleanPreferencesKey("track_glucose")
        val TRACK_BP = booleanPreferencesKey("track_bp")
        val HC_ENABLED = booleanPreferencesKey("health_connect")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val WINDOW_ALERTS = booleanPreferencesKey("window_alerts")
        val CHECK_INS = booleanPreferencesKey("check_ins")
        val BACKUP_ENABLED = booleanPreferencesKey("backup_enabled")
        val LAST_BACKUP = longPreferencesKey("last_backup")
        val MAX_STAGE = intPreferencesKey("max_stage")
        val CELEBRATED_STAGE = stringPreferencesKey("celebrated_stage")
        val SAFETY_NOTE = booleanPreferencesKey("safety_note")
    }
}
