package dev.projectgroups.directorygrouper.welcome

import com.intellij.ide.ProjectGroup
import org.junit.jupiter.api.Test
import java.awt.BorderLayout
import java.awt.Point
import java.awt.event.MouseEvent
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTree
import javax.swing.SwingUtilities
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.TreePath
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeWelcomeGroupClickGuardTest {
    @Test
    fun `scrolling a project under a pressed group swallows only that release`() = SwingUtilities.invokeAndWait {
        val group = ProjectGroup("Workspace")
        val projects = (1..24).map { index ->
            createRecentProjectItem("/workspace/project-$index", "project-$index", "project-$index", group)
        }
        val groupItem = Class.forName(ITEM_PACKAGE + "ProjectsGroupItem")
            .getConstructor(ProjectGroup::class.java, List::class.java).newInstance(group, projects)
        val groupNode = DefaultMutableTreeNode(groupItem).apply {
            projects.forEach { add(DefaultMutableTreeNode(it, false)) }
        }
        val root = DefaultMutableTreeNode().apply { add(groupNode) }
        val tree = JTree(root).apply {
            isRootVisible = false
            rowHeight = 20
            collapsePath(TreePath(groupNode.path))
        }
        val scroll = JScrollPane(tree)
        val panel = JPanel(BorderLayout()).apply {
            add(scroll, BorderLayout.CENTER)
            setSize(320, 160)
            doLayout()
        }
        scroll.doLayout()
        scroll.viewport.doLayout()
        val position = SwingUtilities.convertPoint(tree, Point(40, 10), panel)
        val guard = NativeWelcomeGroupClickGuard(panel)

        fun mouse(id: Int, button: Int = MouseEvent.BUTTON1): MouseEvent =
            MouseEvent(panel, id, 0, 0, position.x, position.y, 1, button == MouseEvent.BUTTON3, button)

        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_PRESSED)))
        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_RELEASED)))
        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_PRESSED)))
        tree.expandPath(TreePath(groupNode.path))
        scroll.doLayout()
        scroll.viewport.doLayout()
        scroll.viewport.viewPosition = Point(0, 20)
        assertTrue(guard.dispatch(mouse(MouseEvent.MOUSE_RELEASED)))
        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_PRESSED)))
        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_RELEASED)))
        assertFalse(guard.dispatch(mouse(MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON3)))
    }

    private fun createRecentProjectItem(path: String, name: String, displayName: String, group: ProjectGroup): Any {
        val itemClass = Class.forName(ITEM_PACKAGE + "RecentProjectItem")
        return runCatching {
            itemClass.getConstructor(
                String::class.java, String::class.java, String::class.java, String::class.java,
                Boolean::class.javaPrimitiveType, ProjectGroup::class.java, Long::class.javaObjectType,
            ).newInstance(path, name, displayName, null, false, group, null)
        }.getOrElse {
            itemClass.getConstructor(
                String::class.java, String::class.java, String::class.java, String::class.java,
                ProjectGroup::class.java, Long::class.javaObjectType,
            ).newInstance(path, name, displayName, null, group, null)
        }
    }

    private companion object {
        const val ITEM_PACKAGE = "com.intellij.openapi.wm.impl.welcomeScreen.recentProjects."
    }
}
