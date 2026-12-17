package ca.yashjani.ember.domain.stages

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Stage(
    val number: Int,
    val startHour: Int,
    val endHour: Int?,
    val title: String,
    val headline: String,
    val summary: String,
    val goDeeper: List<String>,
    val mightFeel: List<String>,
    val sourceIds: List<String>
) {
    val hourLabel: String get() = if (endHour == null) "$startHour h+" else "$startHour–$endHour h"
}

@Serializable
data class Source(val id: String, val citation: String, val url: String)

@Serializable
data class StageContent(val version: Int, val footer: String, val stages: List<Stage>, val sources: List<Source>) {
    /** The stage you're in after [elapsed] of fasting. Boundaries belong to the later stage (exactly 12h → stage 4). */
    fun stageAt(elapsed: Duration): Stage {
        val minutes = elapsed.toMinutes()
        return stages.last { it.startHour * 60L <= minutes }
    }

    fun sourcesFor(stage: Stage): List<Source> = stage.sourceIds.mapNotNull { id ->
        sources.firstOrNull { it.id == id }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): StageContent = json.decodeFromString(serializer(), text).also { content ->
            require(content.stages.isNotEmpty() && content.stages.first().startHour == 0) {
                "Stages must start at hour 0"
            }
            require(
                content.stages.zipWithNext().all { (a, b) ->
                    a.endHour == b.startHour
                }
            ) { "Stages must be contiguous" }
            require(content.stages.flatMap { it.sourceIds }.all { id -> content.sources.any { it.id == id } }) {
                "Every source id must exist"
            }
        }
    }
}

/** Loads versioned stage copy from `assets/stages/` (plan §5) so it can change without code changes. */
@Singleton
class StageRepository
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    val content: StageContent by lazy {
        StageContent.parse(context.assets.open(ASSET).bufferedReader().use { it.readText() })
    }

    fun stages(): List<Stage> = content.stages

    fun stageAt(elapsed: Duration): Stage = content.stageAt(elapsed)

    private companion object {
        const val ASSET = "stages/stages_v1.json"
    }
}
