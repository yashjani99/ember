package ca.yashjani.ember.navigation

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import ca.yashjani.ember.core.designsystem.component.PLACEHOLDER_TITLE_TAG
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import org.junit.Rule
import org.junit.Test

class BottomNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tappingEachTabShowsItsScreen() {
        compose.setContent { EmberTheme { EmberApp() } }

        compose.onNodeWithTag(PLACEHOLDER_TITLE_TAG).assertTextEquals("Home")

        val expectedTitles =
            mapOf(
                TopLevelDestination.HISTORY to "History",
                TopLevelDestination.LOGS to "Logs",
                TopLevelDestination.PROFILE to "Profile",
                TopLevelDestination.HOME to "Home"
            )
        for ((tab, title) in expectedTitles) {
            compose.onNodeWithTag(tab.testTag).performClick()
            compose.onNodeWithTag(tab.testTag).assertIsSelected()
            compose.onNodeWithTag(PLACEHOLDER_TITLE_TAG).assertTextEquals(title)
        }
    }
}
