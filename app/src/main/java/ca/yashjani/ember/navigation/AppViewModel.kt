package ca.yashjani.ember.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ca.yashjani.ember.core.security.AppLockManager
import ca.yashjani.ember.data.repo.RewardsRepository
import ca.yashjani.ember.data.settings.SettingsRepository
import ca.yashjani.ember.data.settings.UserSettings
import ca.yashjani.ember.domain.rewards.BadgeCatalog
import ca.yashjani.ember.domain.rewards.BadgeDef
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide UI state: onboarding/tour gates, app lock and pending badge celebrations. */
@HiltViewModel
class AppViewModel
@Inject
constructor(
    private val rewards: RewardsRepository,
    private val settings: SettingsRepository,
    private val lock: AppLockManager
) : ViewModel() {
    val settingsState: StateFlow<UserSettings?> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val locked: StateFlow<Boolean> = lock.locked

    val pendingBadge: StateFlow<BadgeDef?> =
        rewards
            .observeUncelebrated()
            .map { list -> list.firstNotNullOfOrNull { BadgeCatalog.byId(it.badgeId) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { rewards.evaluate() }
    }

    fun dismissBadge(id: String) = viewModelScope.launch { rewards.markCelebrated(id) }

    fun finishTour() = viewModelScope.launch { settings.setTourDone(true) }

    fun unlocked() = lock.unlock()
}
