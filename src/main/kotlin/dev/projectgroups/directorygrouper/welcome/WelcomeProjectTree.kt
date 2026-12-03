package dev.projectgroups.directorygrouper.welcome

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.JBUI
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import dev.projectgroups.directorygrouper.domain.sortedDirectoryGroups
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import javax.swing.AbstractAction
import javax.swing.JTree
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath
import javax.swing.tree.TreeSelectionModel

internal class WelcomeProjectTree(
    private val openProject: (AnAction, JTree, MouseEvent?) -> Unit,
) : Tree(DefaultTreeModel(DefaultMutableTreeNode())) {
    private var pressedPath: TreePath? = null
    private var lastClickPath: TreePath? = null

    init {
        isRootVisible = false
        showsRootHandles = true
        toggleClickCount = 1
        scrollsOnExpand = false
        rowHeight = JBUI.scale(26)
        border = JBUI.Borders.empty(8, 12)
        selectionModel.selectionMode = TreeSelectionModel.SINGLE_TREE_SELECTION
        cellRenderer = ProjectRenderer()
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activateSelection")
        actionMap.put("activateSelection", object : AbstractAction() {
            override fun actionPerformed(event: ActionEvent) {
                val path = selectionPath ?: return
                when (val node = path.lastPathComponent) {
                    is ProjectNode -> node.entry.payload?.let { openProject(it, this@WelcomeProjectTree, null) }
                    is DirectoryNode -> if (isExpanded(path)) collapsePath(path) else expandPath(path)
                }
            }
        })
    }

    fun showProjects(entries: List<GroupedEntry<AnAction>>) {
        val treeModel = model as DefaultTreeModel
        val oldRoot = treeModel.root as DefaultMutableTreeNode
        val expandedKeys = oldRoot.children().asSequence().filterIsInstance<DirectoryNode>()
            .filter { isExpanded(TreePath(it.path)) }.map { it.key }.toSet()
        val selectedProjectId = (selectionPath?.lastPathComponent as? ProjectNode)?.entry?.stableId

        val groups = entries.sortedDirectoryGroups().map { group ->
            DirectoryNode(group.key, group.name, group.children)
        }.toMutableList()
        val other = entries.filterIsInstance<GroupedEntry.Item<AnAction>>().map { it.project }
        if (other.isNotEmpty()) {
            groups += DirectoryNode("recent-projects:other", DirectoryGrouperBundle.message("projectWidget.otherProjects"), other)
        }

        val root = DefaultMutableTreeNode()
        groups.forEach(root::add)
        treeModel.setRoot(root)
        expandPath(TreePath(root.path))
        groups.filter { it.key in expandedKeys }.forEach { expandPath(TreePath(it.path)) }
        if (selectedProjectId != null) {
            root.depthFirstEnumeration().asSequence().filterIsInstance<ProjectNode>()
                .firstOrNull { it.entry.stableId == selectedProjectId }?.let { selectionPath = TreePath(it.path) }
        }
    }

    fun searchText(path: TreePath): String = when (val node = path.lastPathComponent) {
        is ProjectNode -> listOfNotNull(node.entry.displayName, node.entry.localPath?.toString()).joinToString(" ")
        else -> node.toString()
    }

    override fun processMouseEvent(event: MouseEvent) {
        val releasePath = when (event.id) {
            MouseEvent.MOUSE_PRESSED -> {
                pressedPath = projectPathAt(event)
                null
            }
            MouseEvent.MOUSE_RELEASED -> {
                val path = projectPathAt(event)?.takeIf { it == pressedPath }
                val doubleClickPath = path?.takeIf { it == lastClickPath && event.clickCount == 2 }
                lastClickPath = path
                pressedPath = null
                doubleClickPath
            }
            else -> null
        }
        super.processMouseEvent(event)
        (releasePath?.lastPathComponent as? ProjectNode)?.entry?.payload?.let { openProject(it, this, event) }
    }

    // Read the press target before Swing can expand or scroll the tree.
    private fun projectPathAt(event: MouseEvent): TreePath? =
        if (SwingUtilities.isLeftMouseButton(event) && !event.isPopupTrigger && !event.isConsumed) {
            getPathForLocation(event.x, event.y)?.takeIf { it.lastPathComponent is ProjectNode }
        } else {
            null
        }

    private class DirectoryNode(val key: String, name: String, projects: List<ProjectEntry<AnAction>>) :
        DefaultMutableTreeNode(name) {
        init {
            projects.forEach { add(ProjectNode(it)) }
        }
    }

    private class ProjectNode(val entry: ProjectEntry<AnAction>) : DefaultMutableTreeNode(entry.displayName, false)

    private class ProjectRenderer : ColoredTreeCellRenderer() {
        override fun customizeCellRenderer(
            tree: JTree,
            value: Any?,
            selected: Boolean,
            expanded: Boolean,
            leaf: Boolean,
            row: Int,
            hasFocus: Boolean,
        ) {
            when (value) {
                is DirectoryNode -> {
                    icon = AllIcons.Nodes.Folder
                    append(value.toString(), SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
                is ProjectNode -> {
                    icon = AllIcons.Nodes.Project
                    append(value.entry.displayName)
                    value.entry.localPath?.let { append("   $it", SimpleTextAttributes.GRAYED_ATTRIBUTES) }
                }
            }
        }
    }
}
