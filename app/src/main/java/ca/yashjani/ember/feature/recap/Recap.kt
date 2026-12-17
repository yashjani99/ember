package ca.yashjani.ember.feature.recap

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.hilt.work.HiltWorker
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ca.yashjani.ember.core.designsystem.component.BadgeTile
import ca.yashjani.ember.core.designsystem.component.PrimaryButton
import ca.yashjani.ember.core.designsystem.component.StatChip
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.BadgeDao
import ca.yashjani.ember.data.db.FastDao
import ca.yashjani.ember.data.db.LogDao
import ca.yashjani.ember.data.repo.GoalProgress
import ca.yashjani.ember.data.repo.GoalsRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.domain.logs.Units
import ca.yashjani.ember.domain.rewards.BadgeCatalog
import ca.yashjani.ember.domain.rewards.BadgeDef
import ca.yashjani.ember.domain.rewards.StreakCalculator
import ca.yashjani.ember.domain.rewards.Weeks
import ca.yashjani.ember.domain.rewards.completed
import ca.yashjani.ember.domain.rewards.hours
import ca.yashjani.ember.feature.common.EmberTopBar
import ca.yashjani.ember.work.BackgroundScheduler
import ca.yashjani.ember.work.Notifications
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WeeklyRecap(
    val rangeLabel: String,
    val hours: Double,
    val fasts: Int,
    val longestHours: Double,
    val streak: Int,
    val badges: List<BadgeDef>,
    val goals: List<GoalProgress>,
    val weightChange: String?
)

/** Builds the Sunday recap (plan §11) for the week (Mon–now) containing "now". */
@Singleton
class RecapRepository
@Inject
constructor(
    private val fastDao: FastDao,
    private val logDao: LogDao,
    private val badgeDao: BadgeDao,
    private val goals: GoalsRepository,
    private val settings: SettingsRepository,
    private val time: TimeSource
) {
    suspend fun build(): WeeklyRecap {
        val zone = time.zone()
        val now = time.now()
        val today = now.atZone(zone).toLocalDate()
        val week = Weeks.startOf(today)
        val from = week.atStartOfDay(zone).toInstant()
        val fasts = fastDao.getAll()
        val weekFasts = fasts.completed().filter { !it.endAt!!.isBefore(from) }
        val s = settings.current()
        val weights = logDao.getWeights().filter { !it.at.isBefore(from) }.sortedBy { it.at }
        val change =
            if (s.trackWeight && weights.size >= 2) {
                val d = Units.weightFromKg(weights.last().kg, s.weightUnit) - Units.weightFromKg(weights.first().kg, s.weightUnit)
                String.format(Locale.getDefault(), "%+.1f %s", d, if (s.weightUnit.name == "KG") "kg" else "lb")
            } else {
                null
            }
        val fmt = DateTimeFormatter.ofPattern("MMM d")
        return WeeklyRecap(
            rangeLabel = "${fmt.format(week)} – ${fmt.format(today)}",
            hours = Weeks.fastedHours(fasts, from, now, now),
            fasts = weekFasts.size,
            longestHours = weekFasts.maxOfOrNull { it.hours() } ?: 0.0,
            streak = StreakCalculator.compute(fasts, today, zone, now).current,
            badges = badgeDao.getAll().filter { !it.unlockedAt.isBefore(from) }.mapNotNull { BadgeCatalog.byId(it.badgeId) },
            goals = goals.observeProgress().first().filter { it.goal?.active == true },
            weightChange = change
        )
    }
}

/** Sunday ~6 pm: post the recap notification, then schedule next week's. */
@HiltWorker
class RecapWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val recap: RecapRepository,
    private val background: BackgroundScheduler
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val r = recap.build()
        if (r.fasts > 0 || r.hours > 0) {
            Notifications.post(
                applicationContext,
                Notifications.ID_RECAP,
                Notifications
                    .builder(
                        applicationContext,
                        Notifications.CHANNEL_RECAP,
                        "Your week in fasting",
                        "${r.hours.roundToInt()} hours fasted across ${r.fasts} fasts. Tap to see your recap."
                    ).setContentIntent(Notifications.openAppIntent(applicationContext, Notifications.OPEN_RECAP))
            )
        }
        background.scheduleRecap(replace = true)
        return Result.success()
    }
}

@HiltViewModel
class RecapViewModel
@Inject
constructor(private val recap: RecapRepository) : ViewModel() {
    private val _state = MutableStateFlow<WeeklyRecap?>(null)
    val state: StateFlow<WeeklyRecap?> = _state

    init {
        viewModelScope.launch { _state.value = recap.build() }
    }
}

@Composable
fun RecapScreen(onBack: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val recap by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Weekly recap", onBack = onBack)
        val r = recap ?: return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }.clip(MaterialTheme.shapes.extraLarge)
                    .background(Brush.linearGradient(EmberTheme.colors.ringGradient))
                    .padding(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                val onCard = EmberTheme.colors.onButtonGradient
                Text("EMBER · ${r.rangeLabel}", style = MaterialTheme.typography.labelMedium, color = onCard)
                Text("${r.hours.roundToInt()} hours fasted", style = MaterialTheme.typography.displaySmall, color = onCard)
                Text(
                    "${r.fasts} fasts · longest ${r.longestHours.roundToInt()}h · ${r.streak}-day streak",
                    style = MaterialTheme.typography.titleMedium,
                    color = onCard
                )
                r.weightChange?.let { Text("Weight this week: $it", style = MaterialTheme.typography.bodyLarge, color = onCard) }
                r.goals.forEach { g ->
                    Text(
                        "${if (g.fraction >= 1f) "✓" else "•"} ${g.currentLabel} of ${g.targetLabel}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = onCard
                    )
                }
            }
            if (r.badges.isNotEmpty()) {
                Text("Badges this week", style = MaterialTheme.typography.titleLarge)
                Row { r.badges.take(3).forEach { BadgeTile(it.symbol, it.title, it.description, unlocked = true) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                StatChip("${r.fasts}", "fasts")
                StatChip("${r.longestHours.roundToInt()}h", "longest")
                StatChip("${r.streak}", "day streak", accent = true)
            }
            PrimaryButton(
                "Share recap",
                {
                    scope.launch {
                        val bitmap = layer.toImageBitmap().asAndroidBitmap()
                        context.startActivity(Intent.createChooser(shareImage(context, bitmap), "Share your week"))
                    }
                },
                Modifier.fillMaxWidth()
            )
        }
    }
}

private suspend fun shareImage(context: Context, bitmap: Bitmap): Intent = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "ember-week.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Ember recap", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
