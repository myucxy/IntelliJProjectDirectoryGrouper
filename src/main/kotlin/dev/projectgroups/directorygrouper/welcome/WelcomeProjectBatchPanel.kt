package dev.projectgroups.directorygrouper.welcome

import com.intellij.ui.components.JBScrollPane
import com.intellij.util.ui.JBUI
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.platform.BatchPillButton
import java.awt.BorderLayout
import java.awt.Rectangle
import java.nio.file.Path
import javax.swing.JLayeredPane
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.event.TreeExpansionEvent
import javax.swing.event.TreeExpansionListener
import javax.swing.tree.TreePath

internal class WelcomeProjectBatchPanel(private val tree: WelcomeProjectTree, private val open: (List<Path>) -> Unit) :
    JPanel(BorderLayout()) {
    private val scroll = JBScrollPane(tree).apply { border = JBUI.Borders.empty() }
    private val groups = mutableMapOf<TreePath, OpenButton>()
    private val footerButton = OpenButton()
    private val footer = JPanel(BorderLayout()).apply {
        border = JBUI.Borders.empty(6, 12)
        add(footerButton, BorderLayout.LINE_END)
        isVisible = false
    }
    private val layers = object : JLayeredPane() {
        override fun doLayout() {
            scroll.setBounds(0, 0, width, height)
            scroll.doLayout()
            positionButtons()
        }
    }

    init {
        layers.add(scroll)
        add(layers, BorderLayout.CENTER)
        add(footer, BorderLayout.SOUTH)
        tree.batchButtonsChanged = ::updateButtons
        scroll.viewport.addChangeListener { updateButtons() }
        tree.addTreeExpansionListener(object : TreeExpansionListener {
            override fun treeExpanded(event: TreeExpansionEvent) = updateButtons()
            override fun treeCollapsed(event: TreeExpansionEvent) = updateButtons()
        })
        updateButtons()
    }

    private fun updateButtons() {
        val states = tree.batchButtons()
        val byGroup = states.mapNotNull { state -> state.group?.let { it to state } }.toMap()
        val obsolete = groups.keys - byGroup.keys
        obsolete.forEach { path ->
            groups.remove(path)?.let { button ->
                button.showState(null)
                layers.remove(button)
            }
        }
        byGroup.forEach { (path, state) ->
            groups.getOrPut(path) {
                OpenButton().also { button ->
                    layers.setLayer(button, JLayeredPane.PALETTE_LAYER)
                    layers.add(button)
                }
            }.showState(state)
        }
        val footerState = states.firstOrNull { it.group == null }
        footerButton.showState(footerState)
        footer.isVisible = footerState != null
        positionButtons()
        revalidate()
        repaint()
    }

    private fun positionButtons() {
        val viewport = scroll.viewport
        val view = viewport.viewRect
        val viewportBounds = SwingUtilities.convertRectangle(scroll, viewport.bounds, layers)
        for ((path, button) in groups) {
            val row = tree.getPathBounds(path)
            button.isVisible = row != null && row.y >= view.y && row.maxY <= view.maxY && viewport.width > 0
            if (!button.isVisible || row == null) {
                button.cancelClick()
                continue
            }
            val size = button.preferredSize
            val width = minOf(size.width, viewportBounds.width - JBUI.scale(8)).coerceAtLeast(0)
            val height = minOf(size.height, row.height)
            val bounds = Rectangle(
                viewportBounds.x + viewportBounds.width - width - JBUI.scale(8),
                viewportBounds.y + row.y - view.y + (row.height - height) / 2,
                width,
                height,
            )
            if (button.bounds != bounds) button.cancelClick()
            button.bounds = bounds
        }
    }

    private inner class OpenButton : BatchPillButton(surfaceProvider = { tree.background }) {
        private var state: WelcomeProjectTree.BatchButton? = null

        init {
            addActionListener { state?.takeIf { it.enabled }?.let { open(it.paths) } }
        }

        fun showState(value: WelcomeProjectTree.BatchButton?) {
            if (state == value) return
            cancelClick()
            state = value
            isEnabled = value?.enabled == true
            if (value == null) return
            selectedStyle = value.selected
            text = if (value.selected) DirectoryGrouperBundle.message("welcome.openSelected", value.paths.size)
            else DirectoryGrouperBundle.message("welcome.openAll", value.paths.size)
            val description = if (value.selected) DirectoryGrouperBundle.message("welcome.openSelected.description")
            else DirectoryGrouperBundle.message("welcome.openAll.description", value.title.orEmpty())
            toolTipText = description
            getAccessibleContext().accessibleDescription = description
        }

        fun cancelClick() {
            model.isArmed = false
            model.isPressed = false
        }
    }
}
