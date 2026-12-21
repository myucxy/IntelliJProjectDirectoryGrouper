package dev.projectgroups.directorygrouper.platform

import com.intellij.ide.IdeEventQueue
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.components.service
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.ui.popup.PopupFactoryImpl
import com.intellij.util.ui.JBUI
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.actions.RecentProjectVisualSection
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import java.awt.BorderLayout
import java.awt.Cursor
import java.awt.Point
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.nio.file.Path
import javax.swing.AbstractAction
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JViewport
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import javax.swing.event.ListDataEvent
import javax.swing.event.ListDataListener

internal fun JList<out PopupFactoryImpl.ActionItem>.visibleProjectActions(): List<AnAction> =
    (0 until model.size).map { model.getElementAt(it).action }

internal sealed interface WidgetBatchTarget {
    data class Header(val firstAction: AnAction, val button: WidgetBatchButton?) : WidgetBatchTarget
    data class Row(val action: AnAction) : WidgetBatchTarget
}

internal data class WidgetBatchButton(val messageKey: String, val paths: List<Path>, val enabled: Boolean = true)

internal class ProjectWidgetBatchSelection(sections: List<RecentProjectVisualSection>) {
    private val paths = sections.flatMap { it.projectPaths.entries }.associate { it.toPair() }
    private val directoryByAction = sections.filterNot { it.useNeutralColor }.flatMap { section ->
        section.actions.map { it to section }
    }.toMap()
    private val selectedActions = mutableSetOf<AnAction>()
    private val strategy = PathKeyStrategy.forCurrentHost()
    val hasProjects: Boolean get() = paths.isNotEmpty()
    val hasSelection: Boolean get() = selectedActions.isNotEmpty()

    fun isSelected(action: AnAction): Boolean = action in selectedActions

    fun toggle(action: AnAction) {
        if (action in paths && !selectedActions.add(action)) selectedActions.remove(action)
    }

    fun clear() = selectedActions.clear()

    fun retainVisible(visible: List<AnAction>) = selectedActions.retainAll(visible.toSet())

    fun selectedPaths(visible: List<AnAction>): List<Path> = visible.filter { it in selectedActions }
        .mapNotNull(paths::get).distinctBy(strategy::key)

    private fun selectedGroup(): RecentProjectVisualSection? = selectedActions.map { directoryByAction[it] }.distinct().singleOrNull()

    fun isSelectedGroupHeader(action: AnAction, previous: AnAction?): Boolean {
        val group = selectedGroup() ?: return false
        return directoryByAction[action] === group && directoryByAction[previous] !== group
    }

    fun groupButton(action: AnAction, visible: List<AnAction>): WidgetBatchButton? {
        val section = directoryByAction[action] ?: return null
        if (section === selectedGroup()) return WidgetBatchButton("welcome.openSelected", selectedPaths(visible))
        val visibleSet = visible.toSet()
        val allPaths = section.projectPaths.values.distinctBy(strategy::key)
        val matching = section.actions.filter { it in visibleSet }.mapNotNull(paths::get).distinctBy(strategy::key)
        if (matching.isEmpty()) return null
        return WidgetBatchButton(if (matching == allPaths) "welcome.openAll" else "batch.openMatching", matching, !hasSelection)
    }
}

internal fun installProjectWidgetBatchControls(
    popup: JBPopup,
    list: JList<PopupFactoryImpl.ActionItem>,
    selection: ProjectWidgetBatchSelection,
    targetAt: (JList<PopupFactoryImpl.ActionItem>, Point) -> WidgetBatchTarget?,
    onHoveredHeaderChanged: (AnAction?) -> Unit = {},
) {
    fun open(paths: List<Path>) {
        if (paths.isEmpty()) return
        popup.cancel()
        service<ProjectBatchOpener>().open(paths)
    }

    val selectedButton = BatchPillButton(selectedStyle = true) { list.background }.apply {
        toolTipText = DirectoryGrouperBundle.message("welcome.openSelected.description")
        addActionListener { open(selection.selectedPaths(list.visibleProjectActions())) }
    }
    val footer = JPanel(BorderLayout()).apply {
        isOpaque = true
        background = list.background
        border = JBUI.Borders.empty(6, 10)
        add(selectedButton, BorderLayout.LINE_END)
        isVisible = false
    }
    val content = popup.content
    val layout = content.layout as? BorderLayout
    val previousFooter = layout?.getLayoutComponent(BorderLayout.SOUTH)
    if (previousFooter == null) {
        content.add(footer, BorderLayout.SOUTH)
    } else {
        content.remove(previousFooter)
        content.add(JPanel(BorderLayout()).apply {
            add(previousFooter, BorderLayout.CENTER)
            add(footer, BorderLayout.SOUTH)
        }, BorderLayout.SOUTH)
    }

    fun updateButtons() {
        val actions = list.visibleProjectActions()
        val count = selection.selectedPaths(actions).size
        val view = list.visibleRect
        val headerVisible = count > 0 && (list.firstVisibleIndex..list.lastVisibleIndex).any { index ->
            val action = actions.getOrNull(index) ?: return@any false
            if (!selection.isSelectedGroupHeader(action, actions.getOrNull(index - 1))) return@any false
            val bounds = list.getCellBounds(index, index) ?: return@any false
            bounds.y >= view.y && bounds.y + JBUI.scale(24) <= view.maxY
        }
        val visible = count > 0 && !headerVisible
        val changed = footer.isVisible != visible
        val text = DirectoryGrouperBundle.message("welcome.openSelected", count)
        if (changed || selectedButton.text != text) {
            selectedButton.model.isArmed = false
            selectedButton.model.isPressed = false
            selectedButton.text = text
        }
        footer.isVisible = visible
        list.repaint()
        if (changed && popup.isVisible) ApplicationManager.getApplication().invokeLater {
            if (popup.isVisible && !popup.isDisposed) popup.pack(false, true)
        }
    }
    (list.parent as? JViewport)?.addChangeListener { if (selection.hasSelection) updateButtons() }

    var gesture: WidgetBatchTarget? = null
    var pendingGesture = false
    list.model.addListDataListener(object : ListDataListener {
        override fun intervalAdded(event: ListDataEvent) = update()
        override fun intervalRemoved(event: ListDataEvent) = update()
        override fun contentsChanged(event: ListDataEvent) = update()

        private fun update() {
            gesture = null
            selection.retainVisible(list.visibleProjectActions())
            updateButtons()
        }
    })

    // ListPopup's row listener opens a project on release, so intercept batch gestures first.
    @Suppress("DEPRECATION")
    IdeEventQueue.getInstance().addDispatcher(IdeEventQueue.EventDispatcher { event ->
        if (event is KeyEvent && event.id == KeyEvent.KEY_PRESSED && event.keyCode == KeyEvent.VK_ENTER &&
            event.component === list) {
            val visible = list.visibleProjectActions()
            val batch = if (selection.hasSelection) selection.selectedPaths(visible)
            else if (event.isControlDown || event.isMetaDown) list.selectedValue?.action
                ?.let { selection.groupButton(it, visible) }?.takeIf { it.enabled }?.paths.orEmpty()
            else emptyList()
            if (batch.isNotEmpty()) {
                open(batch)
                return@EventDispatcher true
            }
        }
        if (event !is MouseEvent || !SwingUtilities.isLeftMouseButton(event)) return@EventDispatcher false
        val component = event.component ?: return@EventDispatcher false
        val targetComponent = SwingUtilities.getDeepestComponentAt(component, event.x, event.y)
        val inList = targetComponent === list || SwingUtilities.isDescendingFrom(targetComponent, list)
        if (event.id == MouseEvent.MOUSE_PRESSED) {
            pendingGesture = false
            gesture = null
            if (!inList || event.isPopupTrigger) return@EventDispatcher false
            val target = targetAt(list, SwingUtilities.convertPoint(component, event.point, list))
            if (target is WidgetBatchTarget.Header || event.isControlDown || event.isMetaDown) {
                pendingGesture = true
                gesture = target
                return@EventDispatcher true
            }
            if (selection.hasSelection) {
                selection.clear()
                updateButtons()
            }
        } else if (event.id == MouseEvent.MOUSE_RELEASED && pendingGesture) {
            val pressed = gesture
            pendingGesture = false
            gesture = null
            val released = if (inList) targetAt(list, SwingUtilities.convertPoint(component, event.point, list)) else null
            if (pressed == released && !event.isPopupTrigger) {
                when (pressed) {
                    is WidgetBatchTarget.Header -> pressed.button?.takeIf { it.enabled }?.let { open(it.paths) }
                    is WidgetBatchTarget.Row -> {
                        selection.toggle(pressed.action)
                        updateButtons()
                    }
                    null -> Unit
                }
            }
            return@EventDispatcher true
        }
        if (event.id == MouseEvent.MOUSE_RELEASED && inList) {
            val point = SwingUtilities.convertPoint(component, event.point, list)
            if (targetAt(list, point) is WidgetBatchTarget.Header) return@EventDispatcher true
        }
        false
    }, popup)

    list.addMouseMotionListener(object : MouseMotionAdapter() {
        override fun mouseMoved(event: MouseEvent) {
            val target = targetAt(list, event.point) as? WidgetBatchTarget.Header
            val hovered = target?.takeIf { it.button?.enabled == true }?.firstAction
            onHoveredHeaderChanged(hovered)
            list.cursor = if (hovered != null) Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) else Cursor.getDefaultCursor()
        }
    })
    list.addMouseListener(object : MouseAdapter() {
        override fun mouseExited(event: MouseEvent) {
            onHoveredHeaderChanged(null)
            list.cursor = Cursor.getDefaultCursor()
        }
    })

    val action = object : AbstractAction() {
        override fun actionPerformed(event: ActionEvent) {
            list.selectedValue?.action?.let(selection::toggle)
            updateButtons()
        }
    }
    list.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, InputEvent.CTRL_DOWN_MASK), "toggleBatchProject")
    list.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, InputEvent.META_DOWN_MASK), "toggleBatchProject")
    list.actionMap.put("toggleBatchProject", action)
}
