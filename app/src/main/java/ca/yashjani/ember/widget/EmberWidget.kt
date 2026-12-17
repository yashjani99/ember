package ca.yashjani.ember.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import ca.yashjani.ember.MainActivity
import ca.yashjani.ember.R
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.core.time.minutesToHoursLabel
import ca.yashjani.ember.core.time.toSpokenString
import ca.yashjani.ember.data.db.FastEntity
import ca.yashjani.ember.data.repo.FastChangeListener
import ca.yashjani.ember.data.repo.FastRepository
import ca.yashjani.ember.data.repo.FastValidationException
import ca.yashjani.ember.data.repo.ScheduleChangeListener
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import ca.yashjani.ember.domain.fasting.FastMath
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun fasts(): FastRepository

    fun settings(): SettingsRepository

    fun time(): TimeSource
}

private fun Context.widgetDeps() = EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

private val Plum = Color(0xFF3B1F3A)
private val Cream = Color(0xFFF3E6DF)
private val Ember = Color(0xFFC2410C)
private val EmberLight = Color(0xFFFFB68F)

/**
 * Home-screen widget (plan §17): progress ring, live elapsed time and one-tap Start/End.
 * The time ticks via a RemoteViews Chronometer, so no per-second updates are needed; the ring is
 * refreshed on every fast change and every ~15 minutes by WorkManager.
 */
class EmberWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        provideContent {
            val active by deps.fasts().observeActive().collectAsState(initial = null)
            val settings by deps.settings().settings.collectAsState(initial = UserSettings())
            WidgetContent(context, active, settings.targetMinutes, deps.time())
        }
    }

    @Composable
    private fun WidgetContent(context: Context, active: FastEntity?, targetMinutes: Int, time: TimeSource) {
        val now = time.now()
        val elapsed = active?.let { FastMath.elapsed(it.startAt, now) }
        val progress = if (active != null && elapsed != null) FastMath.progress(elapsed, active.targetMinutes) else 0f
        val textColor = ColorProvider(day = Plum, night = Cream)
        val accent = ColorProvider(day = Ember, night = EmberLight)
        val description =
            if (active == null || elapsed == null) {
                "Ember. Not fasting. Tap Start to begin a ${minutesToHoursLabel(targetMinutes)} fast."
            } else {
                "Ember. Fasting ${elapsed.toSpokenString()} of ${minutesToHoursLabel(active.targetMinutes)}. Tap End to finish."
            }

        Box(
            modifier =
                GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_background))
                    .cornerRadius(28.dp)
                    .padding(10.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .semantics { contentDescription = description },
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(ringBitmap(context, progress)),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                if (active != null && elapsed != null) {
                    Text(
                        if (progress >= 1f) "GOAL!" else "FASTING",
                        style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                    AndroidRemoteViews(
                        RemoteViews(context.packageName, R.layout.widget_chronometer).apply {
                            setChronometer(R.id.widget_chronometer, SystemClock.elapsedRealtime() - elapsed.toMillis(), null, true)
                        },
                        modifier = GlanceModifier.fillMaxWidth()
                    )
                } else {
                    Text("READY", style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold))
                    Text(
                        minutesToHoursLabel(targetMinutes),
                        style = TextStyle(color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(GlanceModifier.height(4.dp))
                Box(
                    modifier =
                        GlanceModifier
                            .background(ImageProvider(R.drawable.widget_button))
                            .cornerRadius(20.dp)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clickable(actionRunCallback<ToggleFastAction>())
                ) {
                    Text(
                        if (active == null) "Start" else "End",
                        style = TextStyle(
                            color = ColorProvider(day = Color.White, night = Color.White),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }

    private fun ringBitmap(context: Context, progress: Float): Bitmap {
        val size = (context.resources.displayMetrics.density * 140).toInt().coerceAtLeast(200)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = size * 0.085f
        val rect = RectF(stroke, stroke, size - stroke, size - stroke)
        val night =
            (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        val track =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = if (night) 0xFF3A302C.toInt() else 0xFFF6E1D4.toInt()
            }
        canvas.drawArc(rect, 0f, 360f, false, track)
        val sweep = 360f * progress.coerceIn(0f, 1f)
        if (sweep > 0f) {
            val gradient =
                SweepGradient(
                    size / 2f,
                    size / 2f,
                    intArrayOf(0xFFFFC23D.toInt(), 0xFFFF6B2C.toInt(), 0xFFF2475B.toInt(), 0xFFFFC23D.toInt()),
                    null
                ).apply { setLocalMatrix(Matrix().apply { setRotate(-90f, size / 2f, size / 2f) }) }
            val arc =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.ROUND
                    shader = gradient
                }
            canvas.drawArc(rect, -90f, sweep, false, arc)
        }
        return bitmap
    }

    companion object {
        /** Ask the launcher to add the widget (Android's pin-widget request, plan §8 tour). */
        fun requestPin(context: Context): Boolean {
            val manager = context.getSystemService(AppWidgetManager::class.java)
            if (!manager.isRequestPinAppWidgetSupported) return false
            return manager.requestPinAppWidget(ComponentName(context, EmberWidgetReceiver::class.java), null, null)
        }

        suspend fun isPlaced(context: Context): Boolean = GlanceAppWidgetManager(context).getGlanceIds(EmberWidget::class.java).isNotEmpty()
    }
}

class EmberWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EmberWidget()
}

/** One-tap Start/End straight from the widget, without opening the app. */
class ToggleFastAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val deps = context.widgetDeps()
        val fasts = deps.fasts()
        try {
            if (fasts.getActive() == null) {
                val s = deps.settings().current()
                fasts.start(s.targetMinutes, s.activeScheduleId)
            } else {
                fasts.end()
            }
        } catch (_: FastValidationException) {
            // State changed underneath us; the refresh below shows the truth.
        }
        EmberWidget().updateAll(context)
    }
}

/** Keeps the widget in sync whenever fasts or the rhythm change. */
@Singleton
class WidgetUpdater
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    FastChangeListener,
    ScheduleChangeListener {
    override suspend fun onFastsChanged() = EmberWidget().updateAll(context)

    override suspend fun onScheduleChanged() = EmberWidget().updateAll(context)
}
