package ca.yashjani.ember.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import ca.yashjani.ember.core.designsystem.theme.Spacing
import ca.yashjani.ember.domain.stages.StageRepository
import ca.yashjani.ember.feature.common.EmberTopBar
import ca.yashjani.ember.feature.stages.SourceRow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

private val PRIVACY: List<Pair<String, String>> =
    listOf(
        "The short version" to
            "Ember keeps your data on your phone. There are no accounts, no servers, no analytics, no ads and no tracking SDKs. " +
            "We can't see your data, and we never sell or share it.",
        "What Ember stores" to
            "Your fasts (start and end times, goals), your schedule, badges, goals and settings. If you turn them on: weight, " +
            "height, blood glucose and blood pressure readings. Everything is stored in an encrypted database whose key is " +
            "protected by your phone's secure hardware (Android Keystore). Android's automatic cloud backup is turned off for Ember.",
        "Health Connect" to
            "Only if you turn it on, and only for the logs you've enabled, Ember reads and writes weight, height, blood glucose " +
            "and blood pressure in Health Connect so other apps you trust can share them. You can revoke this at any time in " +
            "Health Connect. Ember uses Health Connect data only to show your logs and charts inside the app.",
        "Google Drive backup" to
            "Only if you turn it on, Ember encrypts a backup on your phone with a passphrase you choose, then saves it to a hidden " +
            "app folder in your own Google Drive that only Ember can read. Ember never sees your passphrase or your Google " +
            "password. Network requests go only to Google Drive, and only for backup and restore.",
        "Notifications" to
            "Eating-window alerts, long-fast check-ins, a weekly recap and backup-failure notices are created on your phone. " +
            "There are no reminders to log health data.",
        "Not medical advice" to
            "Ember is an educational and tracking tool. It doesn't diagnose, treat or interpret your readings. Talk to a doctor " +
            "before fasting if you're pregnant or breastfeeding, have diabetes or take blood-sugar medication, have a history " +
            "of disordered eating, or are under 18.",
        "Your control" to
            "Export everything as CSV at any time (Settings → Export). Delete everything at any time (Settings → Delete all " +
            "data), optionally including your Drive backup. Uninstalling Ember removes all data on the phone.",
        "Contact" to "Questions about privacy? Contact the app's developer through the project's GitHub page."
    )

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        EmberTopBar("Privacy policy", onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text("Plain-language privacy policy · draft for personal use", style = MaterialTheme.typography.labelMedium)
            PRIVACY.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@HiltViewModel
class SourcesViewModel
@Inject
constructor(val stages: StageRepository) : ViewModel()

@Composable
fun SourcesScreen(onBack: () -> Unit, viewModel: SourcesViewModel = hiltViewModel()) {
    val content = viewModel.stages.content
    Column(Modifier.fillMaxSize()) {
        EmberTopBar("About & sources", onBack = onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text("Ember", style = MaterialTheme.typography.headlineMedium)
            Text(content.footer, style = MaterialTheme.typography.bodyMedium)
            Text("Stage content version ${content.version}", style = MaterialTheme.typography.labelMedium)
            Text("Sources", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Spacing.md))
            content.sources.forEach { SourceRow(it) }
            Text("Fonts", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Spacing.md))
            Text("Fredoka and Inter, both under the SIL Open Font License 1.1.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
