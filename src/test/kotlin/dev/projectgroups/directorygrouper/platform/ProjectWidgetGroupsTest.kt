package dev.projectgroups.directorygrouper.platform

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import dev.projectgroups.directorygrouper.actions.RecentProjectVisualSection
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class ProjectWidgetGroupsTest {
    @Test
    fun `visible rows draw top and bottom at the filtered group boundaries`() {
        val first = TestAction()
        val middle = TestAction()
        val last = TestAction()
        val neighbor = TestAction()
        val groups = ProjectWidgetGroups(
            listOf(
                RecentProjectVisualSection("/work/shop", "shop", listOf(first, middle, last)),
                RecentProjectVisualSection("/work/other", "other", listOf(neighbor)),
            ),
        )

        val unfilteredMiddle = assertNotNull(groups.frameFor(middle, first, last))
        assertFalse(unfilteredMiddle.startsGroup)
        assertFalse(unfilteredMiddle.endsGroup)
        assertEquals(
            unfilteredMiddle.copy(startsGroup = true, endsGroup = true),
            groups.frameFor(middle, null, neighbor),
        )
        assertEquals(unfilteredMiddle.copy(startsGroup = true), groups.frameFor(first, null, last))
        assertEquals(unfilteredMiddle.copy(endsGroup = true), groups.frameFor(last, first, neighbor))
        assertEquals("shop", unfilteredMiddle.title)
    }

    @Test
    fun `colors follow directory keys across reordering and keep other neutral`() {
        val shop = RecentProjectVisualSection("/work/shop", "shop", listOf(TestAction()))
        val tools = RecentProjectVisualSection("/work/tools", "tools", listOf(TestAction()))
        val other = RecentProjectVisualSection("recent-projects:other", "Other", listOf(TestAction()), useNeutralColor = true)
        val initial = ProjectWidgetGroups(listOf(shop, tools, other))
        val reordered = ProjectWidgetGroups(listOf(tools, shop.copy(title = "shop (work)"), other))

        fun colorOf(groups: ProjectWidgetGroups, section: RecentProjectVisualSection): Int =
            assertNotNull(groups.frameFor(section.actions.single(), null, null)).color.rgb

        for (section in listOf(shop, tools, other)) {
            assertEquals(colorOf(initial, section), colorOf(reordered, section))
        }
        assertNotEquals(colorOf(initial, shop), colorOf(initial, tools))
        assertContains(setOf(0x66707A, 0x9AA4AE), colorOf(initial, other) and 0xFFFFFF)
    }

    private class TestAction : AnAction() {
        override fun actionPerformed(event: AnActionEvent) = Unit
    }
}
