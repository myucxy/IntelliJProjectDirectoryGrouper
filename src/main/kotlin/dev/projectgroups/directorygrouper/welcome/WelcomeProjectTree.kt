package dev.projectgroups.directorygrouper.welcome

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.JBUI
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import dev.projectgroups.directorygrouper.domain.sortedDirectoryGroups
import dev.projectgroups.directorygrouper.platform.BatchSelectionCheckIcon
import dev.projectgroups.directorygrouper.platform.CompositeRowIcon
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import java.nio.file.Path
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
    private var pressedTogglePath: TreePath? = null
    private var lastClickPath: TreePath? = null
    private val pathStrategy = PathKeyStrategy.forCurrentHost()
    private val batchSelection = mutableSetOf<String>()
    private var openPathKeys = emptySet<String>()
    var batchButtonsChanged: () -> Unit = {}

    init {
        isRootVisible = false
        showsRootHandles = true
        toggleClickCount = 1
        scrollsOnExpand = false
        rowHeight = JBUI.scale(26)
        border = JBUI.Borders.empty(8, 12)
        selectionModel.selectionMode = TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION
        cellRenderer = ProjectRenderer()
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "toggleBatchSelection")
        actionMap.put("toggleBatchSelection", object : AbstractAction() {
            override fun actionPerformed(event: ActionEvent) {
                leadSelectionPath?.let(::toggleBatchSelection)
            }
        })
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activateSelection")
        actionMap.put("activateSelection", object : AbstractAction() {
            override fun actionPerformed(event: ActionEvent) {
                val path = selectionPath ?: return
                when (val node = path.lastPathComponent) {
                    is ProjectNode -> if (batchSelection.isEmpty()) {
                        node.entry.payload?.let { openProject(it, this@WelcomeProjectTree, null) }
                    }
                    is DirectoryNode -> if (isExpanded(path)) collapsePath(path) else expandPath(path)
                }
            }
        })
    }

    fun showProjects(entries: List<GroupedEntry<AnAction>>, openPaths: List<Path> = emptyList()) {
        val treeModel = model as DefaultTreeModel
        val oldRoot = treeModel.root as DefaultMutableTreeNode
        val expandedKeys = oldRoot.children().asSequence().filterIsInstance<DirectoryNode>()
            .filter { isExpanded(TreePath(it.path)) }.map { it.key }.toSet()
        val selectedProjectIds = selectionPaths.orEmpty().mapNotNull {
            (it.lastPathComponent as? ProjectNode)?.entry?.stableId
        }.toSet()
        openPathKeys = openPaths.mapTo(mutableSetOf(), pathStrategy::key)

        val groups = entries.sortedDirectoryGroups().map { group ->
            DirectoryNode(group.key, group.name, group.children)
        }.toMutableList()
        val other = entries.filterIsInstance<GroupedEntry.Item<AnAction>>().map { it.project }
        if (other.isNotEmpty()) {
            groups += DirectoryNode(
                "recent-projects:other", DirectoryGrouperBundle.message("projectWidget.otherProjects"), other, isOther = true,
            )
        }

        val root = DefaultMutableTreeNode()
        groups.forEach(root::add)
        treeModel.setRoot(root)
        expandPath(TreePath(root.path))
        groups.filter { it.key in expandedKeys }.forEach { expandPath(TreePath(it.path)) }
        val projects = root.depthFirstEnumeration().asSequence().filterIsInstance<ProjectNode>().toList()
        batchSelection.retainAll(projects.filter { batchPath(it) != null }.map { it.entry.stableId }.toSet())
        selectionPaths = projects.filter { it.entry.stableId in selectedProjectIds && isVisible(TreePath(it.path)) }
            .map { TreePath(it.path) }.toTypedArray()
        batchButtonsChanged()
    }

    fun batchButtons(): List<BatchButton> {
        val groups = (model.root as DefaultMutableTreeNode).children().asSequence().filterIsInstance<DirectoryNode>().toList()
        val selected = groups.associateWith { group ->
            group.children().asSequence().filterIsInstance<ProjectNode>()
                .filter { it.entry.stableId in batchSelection }.mapNotNull(::batchPath).toList()
        }.filterValues { it.isNotEmpty() }
        val singleGroup = selected.keys.singleOrNull()?.takeUnless { it.isOther }
        val selection = selected.values.flatten().distinctBy(pathStrategy::key)
        val buttons = groups.filterNot { it.isOther }.map { group ->
            val paths = if (singleGroup === group) selection else group.children().asSequence()
                .filterIsInstance<ProjectNode>().mapNotNull(::batchPath).distinctBy(pathStrategy::key).toList()
            BatchButton(
                group = TreePath(group.path),
                title = group.toString(),
                paths = paths,
                selected = singleGroup === group,
                enabled = paths.isNotEmpty() && (selection.isEmpty() || singleGroup === group),
            )
        }
        // Keep the selected action reachable when its header scrolls away.
        val selectedHeader = singleGroup?.let { group -> getPathBounds(TreePath(group.path)) }
        val view = visibleRect
        val headerVisible = selectedHeader != null && selectedHeader.y >= view.y && selectedHeader.maxY <= view.maxY
        return if (selection.isNotEmpty() && !headerVisible) {
            buttons + BatchButton(null, null, selection, selected = true, enabled = true)
        } else {
            buttons
        }
    }

    private fun batchPath(node: ProjectNode): Path? = node.entry.localPath?.let(pathStrategy::normalize)
        ?.takeUnless { pathStrategy.key(it) in openPathKeys }

    private fun toggleBatchSelection(path: TreePath) {
        val node = path.lastPathComponent as? ProjectNode ?: return
        if (batchPath(node) == null) return
        if (batchSelection.add(node.entry.stableId)) addSelectionPath(path) else {
            batchSelection.remove(node.entry.stableId)
            removeSelectionPath(path)
        }
        leadSelectionPath = path
        batchButtonsChanged()
        repaint()
    }

    fun searchText(path: TreePath): String = when (val node = path.lastPathComponent) {
        is ProjectNode -> listOfNotNull(node.entry.displayName, node.entry.localPath?.toString()).joinToString(" ")
        else -> node.toString()
    }

    override fun processMouseEvent(event: MouseEvent) {
        val toggle = event.isControlDown || event.isMetaDown
        val togglePath = pressedTogglePath
        if (event.id == MouseEvent.MOUSE_RELEASED && togglePath != null) {
            pressedTogglePath = null
            if (togglePath == projectPathAt(event)) toggleBatchSelection(togglePath)
            event.consume()
            return
        }
        if (toggle && SwingUtilities.isLeftMouseButton(event) && !event.isPopupTrigger) {
            if (event.id == MouseEvent.MOUSE_PRESSED) {
                pressedPath = null
                lastClickPath = null
                pressedTogglePath = projectPathAt(event)
                if (pressedTogglePath != null) requestFocusInWindow()
            }
            event.consume()
            return
        }
        val releasePath = when (event.id) {
            MouseEvent.MOUSE_PRESSED -> {
                pressedPath = projectPathAt(event)
                if (pressedPath != null && batchSelection.isNotEmpty()) {
                    batchSelection.clear()
                    clearSelection()
                    batchButtonsChanged()
                    repaint()
                }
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

    private class DirectoryNode(val key: String, name: String, projects: List<ProjectEntry<AnAction>>, val isOther: Boolean = false) :
        DefaultMutableTreeNode(name) {
        init {
            projects.forEach { add(ProjectNode(it)) }
        }
    }

    private class ProjectNode(val entry: ProjectEntry<AnAction>) : DefaultMutableTreeNode(entry.displayName, false)

    private inner class ProjectRenderer : ColoredTreeCellRenderer() {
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
                    icon = if (value.entry.stableId in batchSelection) {
                        CompositeRowIcon(BatchSelectionCheckIcon, AllIcons.Nodes.Project)
                    } else {
                        AllIcons.Nodes.Project
                    }
                    append(value.entry.displayName)
                    value.entry.localPath?.let { append("   $it", SimpleTextAttributes.GRAYED_ATTRIBUTES) }
                }
            }
        }
    }

    data class BatchButton(
        val group: TreePath?,
        val title: String?,
        val paths: List<Path>,
        val selected: Boolean,
        val enabled: Boolean,
    )
}
