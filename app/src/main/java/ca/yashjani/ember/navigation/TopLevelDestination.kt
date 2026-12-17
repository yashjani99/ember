package ca.yashjani.ember.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ca.yashjani.ember.R
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data object HistoryRoute

@Serializable data object LogsRoute

@Serializable data object ProfileRoute

@Serializable data object DesignSystemRoute

@Serializable data class StagesRoute(val stage: Int? = null)

@Serializable data object SchedulesRoute

@Serializable data object BadgesRoute

@Serializable data object GoalsRoute

@Serializable data object SettingsRoute

@Serializable data object PrivacyRoute

@Serializable data object SourcesRoute

@Serializable data object RecapRoute

/** Bottom bar tabs, in display order (plan §7): Home · History · Logs · Profile. */
enum class TopLevelDestination(val route: Any, @param:StringRes val labelRes: Int, @param:DrawableRes val iconRes: Int) {
    HOME(HomeRoute, R.string.tab_home, R.drawable.ic_tab_home),
    HISTORY(HistoryRoute, R.string.tab_history, R.drawable.ic_tab_history),
    LOGS(LogsRoute, R.string.tab_logs, R.drawable.ic_tab_logs),
    PROFILE(ProfileRoute, R.string.tab_profile, R.drawable.ic_tab_profile)
    ;

    val testTag: String get() = "tab_${name.lowercase()}"
}
