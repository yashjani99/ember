package ca.yashjani.ember.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun `bottom bar tabs are Home, History, Logs, Profile in order`() {
        assertEquals(
            listOf(HomeRoute, HistoryRoute, LogsRoute, ProfileRoute),
            TopLevelDestination.entries.map { it.route }
        )
    }

    @Test
    fun `every tab has a distinct route type`() {
        val routeTypes = TopLevelDestination.entries.map { it.route::class }
        assertEquals(routeTypes.size, routeTypes.toSet().size)
    }
}
