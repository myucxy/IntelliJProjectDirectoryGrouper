package dev.projectgroups.directorygrouper.welcome

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import org.junit.jupiter.api.Test
import java.awt.Component
import java.awt.Container
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.nio.file.Path
import javax.swing.JButton
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import javax.swing.plaf.basic.BasicTreeUI
import javax.swing.tree.TreePath
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WelcomeProjectTreeTest {
    @Test
    fun `expanding a directory and releasing over a project does not open it`() = SwingUtilities.invokeAndWait {
        val project = TestAction()
        val opened = mutableListOf<AnAction>()
        val tree = WelcomeProjectTree { action, _, _ -> opened += action }
        tree.setUI(BasicTreeUI())
        // Keep the headless fixture's tree model and drive the expansion between mouse events.
        tree.mouseListeners.forEach(tree::removeMouseListener)
        tree.addMouseListener(object : MouseAdapter() {})
        tree.setSize(480, 360)
        tree.showProjects(listOf(GroupedEntry.Group("/shop", "shop", listOf(entry("api", project)))))
        val group = tree.getPathForRow(0)
        tree.mouse(MouseEvent.MOUSE_PRESSED, group, 1)
        tree.expandPath(group)
        val leaf = tree.getPathForRow(1)
        tree.mouse(MouseEvent.MOUSE_RELEASED, leaf, 1)
        tree.mouse(MouseEvent.MOUSE_PRESSED, leaf, 2)
        tree.mouse(MouseEvent.MOUSE_RELEASED, leaf, 2)
        assertTrue(opened.isEmpty())

        tree.mouse(MouseEvent.MOUSE_PRESSED, leaf, 1)
        tree.mouse(MouseEvent.MOUSE_RELEASED, leaf, 1)
        tree.mouse(MouseEvent.MOUSE_PRESSED, leaf, 2)
        tree.mouse(MouseEvent.MOUSE_RELEASED, leaf, 2)
        assertEquals(listOf<AnAction>(project), opened)
    }

    @Test
    fun `tree sorts directories leaves other last and activates selection with Enter`() = SwingUtilities.invokeAndWait {
        val project = TestAction()
        val opened = mutableListOf<AnAction>()
        val tree = WelcomeProjectTree { action, _, _ -> opened += action }
        tree.showProjects(
            listOf(
                GroupedEntry.Group("/zebra", "zebra", listOf(entry("ui", TestAction()))),
                GroupedEntry.Item(entry("standalone", TestAction())),
                GroupedEntry.Group("/atlas", "atlas", listOf(entry("api", project))),
            ),
        )
        val sectionNames = (0 until tree.rowCount).map { tree.getPathForRow(it).lastPathComponent.toString() }
        assertEquals(listOf("atlas", "zebra", "Other"), sectionNames)

        val group = tree.getPathForRow(0)
        tree.selectionPath = group
        val enter = tree.actionMap[tree.inputMap[KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)]]
        val event = ActionEvent(tree, ActionEvent.ACTION_PERFORMED, "")
        assertFalse(tree.isExpanded(group))
        enter.actionPerformed(event)
        assertTrue(tree.isExpanded(group))
        assertTrue(opened.isEmpty())
        tree.setSelectionRow(1)
        enter.actionPerformed(event)
        assertEquals(listOf<AnAction>(project), opened)
    }

    private fun entry(name: String, action: AnAction) = ProjectEntry(name, name, null, 0, payload = action)

    @Test
    fun `group and footer buttons open the exact selection without expanding or opening a row`() = SwingUtilities.invokeAndWait {
        val api = localEntry("atlas/api")
        val web = localEntry("atlas/web")
        val worker = localEntry("atlas/worker")
        val mobile = localEntry("zebra/mobile")
        val loose = localEntry("scratch")
        val groups = listOf(
            GroupedEntry.Group("/atlas", "atlas", listOf(api, web, worker)),
            GroupedEntry.Group("/zebra", "zebra", listOf(mobile)),
            GroupedEntry.Item(loose),
        )
        val batches = mutableListOf<List<Path>>()
        val tree = WelcomeProjectTree { _, _, _ -> error("Batch selection must not open a row") }
        tree.setUI(BasicTreeUI())
        tree.mouseListeners.forEach(tree::removeMouseListener)
        tree.addMouseListener(object : MouseAdapter() {})
        val panel = WelcomeProjectBatchPanel(tree) { batches += it }
        panel.setSize(700, 420)
        tree.showProjects(groups, listOf(checkNotNull(worker.localPath)))
        layout(panel)

        val atlas = tree.getPathForRow(0)
        val openAll = panel.buttons().single { it.text == "Open All (2)" }
        val hit = SwingUtilities.convertPoint(openAll, openAll.width / 2, openAll.height / 2, panel)
        assertSame(openAll, SwingUtilities.getDeepestComponentAt(panel, hit.x, hit.y))
        openAll.doClick(0)
        assertEquals(listOf(api.localPath, web.localPath), batches.last())
        assertFalse(tree.isExpanded(atlas))

        openAll.model.isArmed = true
        openAll.model.isPressed = true
        tree.showProjects(groups, listOf(checkNotNull(worker.localPath)))
        openAll.model.isPressed = false
        assertEquals(1, batches.size)

        val refreshedAtlas = tree.getPathForRow(0)
        val other = tree.getPathForRow(2)
        tree.expandPath(refreshedAtlas)
        tree.expandPath(other)
        layout(panel)
        tree.setSelectionRow(2)
        tree.toggleAt(1)
        tree.toggleAt(2)
        panel.buttons().single { it.text == "Open Selected (2)" }.doClick(0)
        assertEquals(listOf(api.localPath, web.localPath), batches.last())
        tree.toggleAt(1)
        tree.showProjects(groups, listOf(checkNotNull(worker.localPath)))
        layout(panel)
        panel.buttons().single { it.text == "Open Selected (1)" }.doClick(0)
        assertEquals(listOf(web.localPath), batches.last())

        val otherProject = tree.getPathForRow(tree.rowCount - 1)
        tree.mouse(MouseEvent.MOUSE_PRESSED, otherProject, 1, InputEvent.CTRL_DOWN_MASK)
        tree.mouse(MouseEvent.MOUSE_RELEASED, otherProject, 1)
        layout(panel)
        val selected = panel.buttons().single { it.text == "Open Selected (2)" }
        assertTrue(selected.parent.isVisible)
        assertFalse(panel.buttons().single { it.text == "Open All (1)" }.isEnabled)
        selected.doClick(0)
        assertEquals(listOf(web.localPath, loose.localPath), batches.last())
        assertFalse(tree.isExpanded(tree.getPathForRow(4)))
        assertEquals(4, batches.size)
    }

    private fun localEntry(name: String): ProjectEntry<AnAction> =
        entry(name, TestAction()).copy(localPath = Path.of(System.getProperty("java.io.tmpdir")).resolve(name))

    private fun layout(container: Container) {
        container.doLayout()
        container.components.filterIsInstance<Container>().forEach(::layout)
    }

    private fun Container.buttons(): List<JButton> = components.flatMap { component: Component ->
        when (component) {
            is JButton -> listOf(component)
            is Container -> component.buttons()
            else -> emptyList()
        }
    }

    private fun WelcomeProjectTree.toggleAt(row: Int) {
        val path = getPathForRow(row)
        mouse(MouseEvent.MOUSE_PRESSED, path, 1, InputEvent.CTRL_DOWN_MASK)
        mouse(MouseEvent.MOUSE_RELEASED, path, 1, InputEvent.CTRL_DOWN_MASK)
    }

    private fun WelcomeProjectTree.mouse(id: Int, path: TreePath, count: Int, modifiers: Int = 0) {
        val row = getPathBounds(path)
        dispatchEvent(MouseEvent(this, id, 0, modifiers, row.x + row.width / 2, row.y + row.height / 2, count, false, MouseEvent.BUTTON1))
    }

    private class TestAction : AnAction() {
        override fun actionPerformed(event: AnActionEvent) = Unit
    }
}
