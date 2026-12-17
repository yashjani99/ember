package ca.yashjani.ember.navigation

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import ca.yashjani.ember.MainActivity
import ca.yashjani.ember.testing.completeOnboardingForTests
import org.junit.Rule
import org.junit.Test

class BottomNavigationTest {
    init {
        completeOnboardingForTests()
    }

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun tappingEachTabSelectsIt() {
        for (tab in listOf(TopLevelDestination.HISTORY, TopLevelDestination.LOGS, TopLevelDestination.PROFILE, TopLevelDestination.HOME)) {
            compose.onNodeWithTag(tab.testTag).performClick()
            compose.onNodeWithTag(tab.testTag).assertIsSelected()
        }
    }
}
