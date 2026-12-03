package dev.projectgroups.directorygrouper.welcome

import com.intellij.util.ui.tree.TreeUtil
import java.awt.AWTEvent
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JTree
import javax.swing.SwingUtilities
import javax.swing.tree.DefaultMutableTreeNode

internal class NativeWelcomeGroupClickGuard(private val welcomePanel: JComponent) {
    private var pressedGroupTree: JTree? = null

    fun dispatch(event: AWTEvent): Boolean {
        if (event !is MouseEvent || !SwingUtilities.isLeftMouseButton(event)) return false
        if (event.id == MouseEvent.MOUSE_PRESSED) {
            pressedGroupTree = if (event.isPopupTrigger || event.isConsumed) null else {
                treeAt(event)?.takeIf { nodeTypeAt(it, event) == GROUP_ITEM }
            }
        } else if (event.id == MouseEvent.MOUSE_RELEASED) {
            val tree = pressedGroupTree
            pressedGroupTree = null
            if (tree != null && !event.isPopupTrigger && treeAt(event) === tree) {
                return when (nodeTypeAt(tree, event)) {
                    PROJECT_ITEM, PROVIDER_ITEM -> true
                    else -> false
                }
            }
        }
        return false
    }

    private fun treeAt(event: MouseEvent): JTree? {
        val source = event.component ?: return null
        val target = SwingUtilities.getDeepestComponentAt(source, event.x, event.y)
        return (target as? JTree)?.takeIf { SwingUtilities.isDescendingFrom(it, welcomePanel) }
    }

    private fun nodeTypeAt(tree: JTree, event: MouseEvent): String? {
        val point = SwingUtilities.convertPoint(event.component, event.point, tree)
        val node = TreeUtil.getPathForLocation(tree, point.x, point.y)?.lastPathComponent as? DefaultMutableTreeNode
        return node?.userObject?.javaClass?.name
    }

    private companion object {
        // Use the model's class names so unrecognized platform trees keep their own behavior.
        const val ITEM_PACKAGE = "com.intellij.openapi.wm.impl.welcomeScreen.recentProjects."
        const val GROUP_ITEM = ITEM_PACKAGE + "ProjectsGroupItem"
        const val PROJECT_ITEM = ITEM_PACKAGE + "RecentProjectItem"
        const val PROVIDER_ITEM = ITEM_PACKAGE + "ProviderRecentProjectItem"
    }
}
