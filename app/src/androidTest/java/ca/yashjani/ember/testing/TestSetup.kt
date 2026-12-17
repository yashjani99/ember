package ca.yashjani.ember.testing

import androidx.test.platform.app.InstrumentationRegistry
import ca.yashjani.ember.widget.WidgetEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking

/**
 * Marks onboarding and the tour as done so UI tests start on Home. Uses an entry point from the
 * app's own component: test-only entry points aren't part of the production Hilt graph.
 */
fun completeOnboardingForTests() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
    val settings = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).settings()
    runBlocking {
        settings.setOnboardingDone(true)
        settings.setTourDone(true)
    }
}
