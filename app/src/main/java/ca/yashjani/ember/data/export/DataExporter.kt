package ca.yashjani.ember.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.db.EmberDatabase
import ca.yashjani.ember.domain.logs.Units
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** CSV export (plan §20): fasts, weight, glucose and blood pressure, shared through the system share sheet. */
@Singleton
class DataExporter
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val db: EmberDatabase,
    private val time: TimeSource
) {
    private val dir get() = File(context.cacheDir, "exports")

    suspend fun exportCsv(): Intent = withContext(Dispatchers.IO) {
        dir.deleteRecursively()
        dir.mkdirs()
        val zone = time.zone()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone)
        val files = mutableListOf<File>()

        files +=
            write(
                "ember-fasts.csv",
                listOf("start", "end", "duration_hours", "goal_hours", "ended_early"),
                db.fastDao().getAll().map { f ->
                    listOf(
                        fmt.format(f.startAt),
                        f.endAt?.let(fmt::format) ?: "",
                        f.endAt?.let { "%.2f".format(Locale.ROOT, Duration.between(f.startAt, it).toMinutes() / 60.0) } ?: "",
                        "%.1f".format(Locale.ROOT, f.targetMinutes / 60.0),
                        f.endedEarly.toString()
                    )
                }
            )
        files +=
            write(
                "ember-weight.csv",
                listOf("time", "kg", "lb", "source"),
                db.logDao().getWeights().map {
                    listOf(
                        fmt.format(it.at),
                        "%.2f".format(Locale.ROOT, it.kg),
                        "%.1f".format(Locale.ROOT, Units.kgToLb(it.kg)),
                        it.source.name
                    )
                }
            )
        files +=
            write(
                "ember-glucose.csv",
                listOf("time", "mmol_per_l", "mg_per_dl", "context", "source"),
                db.logDao().getGlucose().map {
                    listOf(
                        fmt.format(it.at),
                        "%.2f".format(Locale.ROOT, it.mmolL),
                        "%.0f".format(Locale.ROOT, Units.mmolToMgdl(it.mmolL)),
                        it.context.label,
                        it.source.name
                    )
                }
            )
        files +=
            write(
                "ember-blood-pressure.csv",
                listOf("time", "systolic", "diastolic", "pulse", "source"),
                db.logDao().getBp().map {
                    listOf(fmt.format(it.at), "${it.systolic}", "${it.diastolic}", it.pulse?.toString() ?: "", it.source.name)
                }
            )

        val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/csv"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData =
                ClipData.newRawUri("Ember export", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun clearExports() {
        dir.deleteRecursively()
    }

    private fun write(name: String, header: List<String>, rows: List<List<String>>): File {
        val file = File(dir, name)
        file.bufferedWriter().use { out ->
            out.write(header.joinToString(",") { csv(it) })
            out.write("\r\n")
            rows.forEach { row ->
                out.write(row.joinToString(",") { csv(it) })
                out.write("\r\n")
            }
        }
        return file
    }

    companion object {
        /** RFC 4180 quoting. */
        fun csv(value: String): String =
            if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }
}
