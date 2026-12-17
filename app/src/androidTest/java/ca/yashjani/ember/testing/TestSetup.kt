package ca.yashjani.ember.testing

import androidx.test.platform.app.InstrumentationRegistry
import ca.yashjani.ember.data.settings.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TestEntryPoint {
    fun settings(): SettingsRepository
}

/** Marks onboarding and the tour as done so UI tests start on Home. */
fun completeOnboardingForTests() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val settings = EntryPointAccessors.fromApplication(context, TestEntryPoint::class.java).settings()
    runBlocking {
        settings.setOnboardingDone(true)
        settings.setTourDone(true)
    }
}
