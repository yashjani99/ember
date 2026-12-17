package ca.yashjani.ember.domain.stages

import java.io.File
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StageContentTest {
    private val content = StageContent.parse(File("src/main/assets/stages/stages_v1.json").readText())

    private fun stageAtMinutes(minutes: Long) = content.stageAt(Duration.ofMinutes(minutes)).number

    @Test
    fun `seven contiguous stages starting at zero`() {
        assertEquals(7, content.stages.size)
        assertEquals(listOf(0, 4, 8, 12, 16, 24, 36), content.stages.map { it.startHour })
    }

    @Test
    fun `correct stage at every boundary hour`() {
        val boundaries = mapOf(0 to 1, 4 to 2, 8 to 3, 12 to 4, 16 to 5, 24 to 6, 36 to 7)
        boundaries.forEach { (hour, stage) ->
            assertEquals("at ${hour}h", stage, stageAtMinutes(hour * 60L))
            if (hour > 0) assertEquals("just before ${hour}h", stage - 1, stageAtMinutes(hour * 60L - 1))
        }
        assertEquals(7, stageAtMinutes(100 * 60L))
    }

    @Test
    fun `every stage has full copy and sources`() {
        content.stages.forEach { stage ->
            assertTrue(stage.headline.isNotBlank() && stage.summary.isNotBlank())
            assertTrue("${stage.number} go deeper", stage.goDeeper.size >= 3)
            assertTrue("${stage.number} feelings", stage.mightFeel.isNotEmpty())
            assertTrue("${stage.number} sources", content.sourcesFor(stage).isNotEmpty())
        }
        assertTrue(content.footer.contains("not medical advice"))
    }

    @Test
    fun `copy avoids detox claims`() {
        val all = File("src/main/assets/stages/stages_v1.json").readText().lowercase()
        assertFalse(all.contains("detox"))
    }

    @Test
    fun `sources are DOIs or the textbook`() {
        content.sources.forEach { assertTrue(it.url, it.url.startsWith("https://doi.org/") || it.id == "lehninger") }
    }
}
