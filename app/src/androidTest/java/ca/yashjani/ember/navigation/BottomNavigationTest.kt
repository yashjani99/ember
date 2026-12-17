package ca.yashjani.ember.navigation

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import ca.yashjani.ember.core.designsystem.theme.EmberTheme
import org.junit.Rule
import org.junit.Test

class BottomNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tappingEachTabSelectsIt() {
        compose.setContent { EmberTheme { EmberApp() } }
        for (tab in listOf(
            TopLevelDestination.HISTORY,
            TopLevelDestination.LOGS,
            TopLevelDestination.PROFILE,
            TopLevelDestination.HOME
        )) {
            compose.onNodeWithTag(tab.testTag).performClick()
            compose.onNodeWithTag(tab.testTag).assertIsSelected()
        }
    }
}
