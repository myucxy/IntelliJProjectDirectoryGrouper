package dev.projectgroups.directorygrouper.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.Separator
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import dev.projectgroups.directorygrouper.platform.ProjectWidgetContent
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ProjectWidgetActionLayoutTest {
    @Test
    fun `layout prioritizes a directory even when its open project is shown separately`() {
        val update = NamedAction("update")
        val command = NamedAction("settings")
        val open = NamedAction("open")
        val api = NamedAction("api")
        val solo = NamedAction("solo")
        val lib = NamedAction("lib")
        val tools = NamedAction("tools")
        val layout = ProjectWidgetActionLayout(
            openProjectsLabel = { "Open Projects" },
            otherProjectsLabel = { "Other" },
        ).createLayout(
            ProjectWidgetContent(
                updateActions = listOf(update),
                widgetActions = listOf(command),
                openProjectEntries = listOf(entry("work/shop/web", 0, open)),
                recentProjectEntries = listOf(
                    entry("work/alpha/lib", 0, lib),
                    entry("work/solo/only", 1, solo),
                    entry("work/alpha/tools", 2, tools),
                    entry("work/shop/api", 3, api),
                ),
                openProjectPaths = listOf(projectPath("work/shop/web")),
            ),
        )
        val actions = layout.actions

        assertSame(update, actions[0])
        assertIs<Separator>(actions[1])
        assertSame(command, actions[2])
        assertEquals("Open Projects", assertIs<Separator>(actions[3]).text)
        assertSame(open, actions[4])
        assertEquals("shop", assertIs<Separator>(actions[5]).text)
        assertSame(api, actions[6])
        assertEquals("alpha", assertIs<Separator>(actions[7]).text)
        assertSame(lib, actions[8])
        assertSame(tools, actions[9])
        assertEquals("Other", assertIs<Separator>(actions[10]).text)
        assertSame(solo, actions[11])

        assertEquals(listOf("Open Projects", "shop", "alpha", "Other"), layout.visualSections.map { it.title })
        assertEquals(listOf(api), layout.visualSections[1].actions)
        assertFalse(layout.visualSections[1].useNeutralColor)
        assertEquals(listOf(solo), layout.visualSections.last().actions)
        assertTrue(layout.visualSections.last().useNeutralColor)
    }

    @Test
    fun `open projects with the same parent sit together inside one neutral section`() {
        val api = NamedAction("api")
        val docs = NamedAction("docs")
        val web = NamedAction("web")
        val tools = NamedAction("tools")
        val expectedOrder = listOf(api, web, docs, tools)
        val layout = ProjectWidgetActionLayout(openProjectsLabel = { "Open Projects" }).createLayout(
            ProjectWidgetContent(
                updateActions = emptyList(),
                widgetActions = emptyList(),
                openProjectEntries = listOf(
                    entry("work/atlas/api", 0, api),
                    entry("work/tools/docs", 1, docs),
                    entry("work/atlas/temp/../web", 2, web),
                    entry("work/tools/cli", 3, tools),
                ),
                recentProjectEntries = emptyList(),
            ),
        )

        val section = layout.visualSections.single()
        assertEquals("Open Projects", section.title)
        assertEquals(expectedOrder, section.actions)
        assertTrue(section.useNeutralColor)
        assertEquals("Open Projects", assertIs<Separator>(layout.actions.first()).text)
        assertEquals(expectedOrder, layout.actions.drop(1))
    }

    private fun entry(relativePath: String, index: Int, action: AnAction): ProjectEntry<AnAction> {
        val path = projectPath(relativePath)
        return ProjectEntry(
            stableId = path.toString(),
            displayName = action.templatePresentation.text.orEmpty(),
            localPath = path,
            sourceIndex = index,
            payload = action,
        )
    }

    private fun projectPath(relativePath: String): Path = Path.of(System.getProperty("java.io.tmpdir"))
        .toAbsolutePath()
        .normalize()
        .resolve(relativePath)

    private class NamedAction(name: String) : AnAction(name) {
        override fun actionPerformed(event: AnActionEvent) = Unit
    }
}
