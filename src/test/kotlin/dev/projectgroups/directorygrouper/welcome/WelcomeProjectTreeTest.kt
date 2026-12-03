package dev.projectgroups.directorygrouper.welcome

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import org.junit.jupiter.api.Test
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import javax.swing.plaf.basic.BasicTreeUI
import javax.swing.tree.TreePath
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    private fun WelcomeProjectTree.mouse(id: Int, path: TreePath, count: Int) {
        val row = getPathBounds(path)
        dispatchEvent(MouseEvent(this, id, 0, 0, row.x + row.width / 2, row.y + row.height / 2, count, false, MouseEvent.BUTTON1))
    }

    private class TestAction : AnAction() {
        override fun actionPerformed(event: AnActionEvent) = Unit
    }
}
