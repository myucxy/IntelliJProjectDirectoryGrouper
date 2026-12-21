package dev.projectgroups.directorygrouper.platform

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.impl.PresentationFactory
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.SpeedSearchFilter
import com.intellij.openapi.wm.impl.headertoolbar.ProjectToolbarWidgetPresentable
import com.intellij.ui.ColorUtil
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.popup.ActionPopupOptions
import com.intellij.ui.popup.ActionPopupStep
import com.intellij.ui.popup.PopupFactoryImpl
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import dev.projectgroups.directorygrouper.actions.RecentProjectVisualSection
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Graphics
import java.awt.Point
import java.util.IdentityHashMap
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.ListCellRenderer
import javax.swing.border.MatteBorder

class ProjectWidgetPopupFactory {
    fun create(
        project: Project,
        actionGroup: ActionGroup,
        dataContext: DataContext,
        visualSections: List<RecentProjectVisualSection> = emptyList(),
        branchNames: ProjectWidgetBranchNames = ProjectWidgetBranchNames.EMPTY,
    ): JBPopup {
        val step = ActionPopupStep.createActionsStep(
            null,
            actionGroup,
            dataContext,
            PROJECT_WIDGET_POPUP_PLACE,
            PresentationFactory(),
            { dataContext },
            ActionPopupOptions.showDisabled().withSpeedSearchFilter(ProjectWidgetSpeedSearchFilter(branchNames)),
        )

        val batches = ProjectWidgetBatchSelection(visualSections)
        var renderer: ProjectWidgetActionItemRenderer? = null
        val popup = JBPopupFactory.getInstance().createListPopup(project, step) { baseRenderer ->
            @Suppress("UNCHECKED_CAST")
            ProjectWidgetActionItemRenderer(
                baseRenderer as ListCellRenderer<PopupFactoryImpl.ActionItem>,
                visualSections,
                branchNames,
                batches,
            ).also { renderer = it }
        }
        @Suppress("UNCHECKED_CAST")
        val list = UIUtil.findComponentOfType(popup.content, JList::class.java) as? JList<PopupFactoryImpl.ActionItem>
        if (list != null && renderer != null && batches.hasProjects) {
            val render = checkNotNull(renderer)
            installProjectWidgetBatchControls(popup, list, batches, render::targetAt) { hovered ->
                if (render.hoveredHeaderAction !== hovered) {
                    render.hoveredHeaderAction = hovered
                    list.repaint()
                }
            }
        }
        branchNames.loading?.whenComplete { _, _ ->
            ApplicationManager.getApplication().invokeLater {
                if (popup.content.isShowing) {
                    popup.content.revalidate()
                    popup.content.repaint()
                }
            }
        }
        return popup
    }

    internal class ProjectWidgetActionItemRenderer(
        private val fallback: ListCellRenderer<PopupFactoryImpl.ActionItem>,
        visualSections: List<RecentProjectVisualSection>,
        private val branchNames: ProjectWidgetBranchNames,
        private val batches: ProjectWidgetBatchSelection,
    ) : ListCellRenderer<PopupFactoryImpl.ActionItem> {
        private val groups = ProjectWidgetGroups(visualSections)
        internal var hoveredHeaderAction: AnAction? = null

        override fun getListCellRendererComponent(
            list: JList<out PopupFactoryImpl.ActionItem>,
            value: PopupFactoryImpl.ActionItem,
            index: Int,
            isSelected: Boolean,
            cellHasFocus: Boolean,
        ): Component {
            val projectAction = value.action as? ProjectToolbarWidgetPresentable
                ?: return fallback.getListCellRendererComponent(
                    list,
                    value,
                    index,
                    isSelected,
                    cellHasFocus,
                )

            val foreground = when {
                !value.isEnabled -> UIUtil.getLabelDisabledForeground()
                isSelected -> list.selectionForeground
                else -> list.foreground
            }
            val secondaryForeground = when {
                !value.isEnabled -> UIUtil.getLabelDisabledForeground()
                isSelected -> list.selectionForeground
                else -> UIUtil.getContextHelpForeground()
            }
            val checked = batches.isSelected(value.action)
            val background = when {
                isSelected -> list.selectionBackground
                checked -> ColorUtil.mix(list.background, BATCH_CHECK_ACCENT, 0.08)
                else -> list.background
            }
            val branchName = branchNames.get(value.action, projectAction.branchName)
            val displayDetails = projectWidgetDisplayDetails(
                projectName = projectAction.projectNameToDisplay,
                providerPath = projectAction.providerPathToDisplay,
                projectPath = projectAction.projectPathToDisplay,
                branchName = branchName,
            )
            val details = JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                isOpaque = false
                val name = displayDetails.textLines.first()
                if (checked) {
                    add(
                        JPanel().apply {
                            layout = BoxLayout(this, BoxLayout.X_AXIS)
                            isOpaque = false
                            alignmentX = Component.LEFT_ALIGNMENT
                            add(JBLabel(BatchSelectionCheckIcon))
                            add(Box.createHorizontalStrut(JBUI.scale(5)))
                            add(JBLabel(name).apply {
                                font = list.font
                                this.foreground = foreground
                            })
                        },
                    )
                } else {
                    add(JBLabel(name).apply {
                        font = list.font
                        this.foreground = foreground
                        alignmentX = Component.LEFT_ALIGNMENT
                    })
                }
                displayDetails.textLines.drop(1).forEach { addSecondaryLine(it, secondaryForeground) }
                displayDetails.branchName?.let { resolvedBranchName ->
                    add(
                        JPanel().apply {
                            layout = BoxLayout(this, BoxLayout.X_AXIS)
                            isOpaque = false
                            alignmentX = Component.LEFT_ALIGNMENT
                            add(JBLabel(AllIcons.Vcs.Branch))
                            add(Box.createHorizontalStrut(JBUI.scale(4)))
                            add(secondaryLabel(resolvedBranchName, secondaryForeground))
                        },
                    )
                }
            }
            val projectRow = JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
                isOpaque = true
                this.background = background
                border = JBUI.Borders.empty(6, 8)
                add(JBLabel(projectAction.projectIcon), BorderLayout.WEST)
                add(details, BorderLayout.CENTER)
                accessibleContext.accessibleName = listOfNotNull(
                    projectAction.projectNameToDisplay,
                    projectAction.providerPathToDisplay,
                    projectAction.projectPathToDisplay,
                    branchName,
                ).joinToString(" - ")
            }

            // Speed search updates the list model before the rows are rendered.
            val model = list.model
            fun visibleProjectAt(row: Int): AnAction? =
                if (index >= 0 && row in 0 until model.size) {
                    model.getElementAt(row)?.action?.takeIf { groups.contains(it) }
                } else {
                    null
                }

            val frame = groups.frameFor(value.action, visibleProjectAt(index - 1), visibleProjectAt(index + 1))
            return if (frame == null) {
                addSeparator(value, projectRow, background, secondaryForeground)
            } else {
                val batch = if (frame.startsGroup) batches.groupButton(value.action, list.visibleProjectActions()) else null
                val hovered = frame.startsGroup && hoveredHeaderAction === value.action
                createGroupedProjectRow(projectRow, frame, list.background, batch, hovered)
            }
        }

        fun targetAt(list: JList<PopupFactoryImpl.ActionItem>, point: Point): WidgetBatchTarget? {
            val index = list.locationToIndex(point)
            if (index < 0) return null
            val bounds = list.getCellBounds(index, index) ?: return null
            if (!bounds.contains(point)) return null
            val item = list.model.getElementAt(index)
            val row = getListCellRendererComponent(list, item, index, list.isSelectedIndex(index), false) as? JComponent
                ?: return null
            row.setSize(bounds.width, bounds.height)
            row.doLayout()
            val legend = row.components.filterIsInstance<GroupLegendPanel>().firstOrNull()
            val local = Point(point.x - bounds.x, point.y - bounds.y)
            if (legend != null && legend.bounds.contains(local)) {
                legend.doLayout()
                val buttonPoint = Point(local.x - legend.x, local.y - legend.y)
                return WidgetBatchTarget.Header(item.action, legend.batchAt(buttonPoint))
            }
            return WidgetBatchTarget.Row(item.action)
        }

        private fun JPanel.addSecondaryLine(text: String, foreground: java.awt.Color) {
            add(secondaryLabel(text, foreground))
        }

        private fun secondaryLabel(text: String, foreground: java.awt.Color): JBLabel =
            JBLabel(text).apply {
                font = JBFont.small()
                this.foreground = foreground
                alignmentX = Component.LEFT_ALIGNMENT
            }

        private fun createGroupedProjectRow(
            projectRow: JComponent,
            frame: ProjectWidgetGroups.Frame,
            listBackground: Color,
            batch: WidgetBatchButton?,
            hovered: Boolean,
        ): JComponent {
            val framedRow = JPanel(BorderLayout()).apply {
                isOpaque = true
                background = projectRow.background
                border = MatteBorder(
                    0,
                    JBUI.scale(FRAME_THICKNESS),
                    if (frame.endsGroup) JBUI.scale(FRAME_THICKNESS) else 0,
                    JBUI.scale(FRAME_THICKNESS),
                    frame.color,
                )
                add(projectRow, BorderLayout.CENTER)
            }
            val insetRow = JPanel(BorderLayout()).apply {
                isOpaque = true
                background = listBackground
                border = JBUI.Borders.empty(0, FRAME_HORIZONTAL_INSET)
                add(framedRow, BorderLayout.CENTER)
            }
            if (!frame.startsGroup) return insetRow

            return JPanel(BorderLayout()).apply {
                isOpaque = true
                background = listBackground
                add(
                    GroupLegendPanel(
                        title = frame.title,
                        lineColor = frame.color,
                        panelBackground = listBackground,
                        batch = batch,
                        hovered = hovered,
                    ),
                    BorderLayout.NORTH,
                )
                add(insetRow, BorderLayout.CENTER)
            }
        }

        private fun addSeparator(
            value: PopupFactoryImpl.ActionItem,
            projectRow: JComponent,
            background: java.awt.Color,
            foreground: java.awt.Color,
        ): JComponent {
            if (!value.isPrependWithSeparator) return projectRow

            return JPanel(BorderLayout()).apply {
                isOpaque = true
                this.background = background
                add(
                    JBLabel(value.separatorText.orEmpty()).apply {
                        font = JBFont.small()
                        this.foreground = foreground
                        border = JBUI.Borders.empty(4, 8, 2, 8)
                    },
                    BorderLayout.NORTH,
                )
                add(projectRow, BorderLayout.CENTER)
            }
        }
    }

    private class GroupLegendPanel(
        title: String,
        private val lineColor: Color,
        panelBackground: Color,
        private val batch: WidgetBatchButton?,
        hovered: Boolean,
    ) : JPanel(BorderLayout()) {
        private val titleLabel = JBLabel(title).apply {
            isOpaque = true
            background = panelBackground
            foreground = lineColor
            font = JBFont.small().asBold()
            border = JBUI.Borders.empty(0, LEGEND_TEXT_HORIZONTAL_PADDING)
        }
        private val openButton = batch?.let { state ->
            BatchActionPill(
                label = DirectoryGrouperBundle.message(state.messageKey, state.paths.size),
                surface = panelBackground,
                accent = lineColor,
                enabledState = state.enabled,
                selectedState = state.messageKey == "welcome.openSelected",
                hoveredState = hovered && state.enabled,
            )
        }

        fun batchAt(point: Point): WidgetBatchButton? = batch?.takeIf { openButton?.bounds?.contains(point) == true }

        init {
            isOpaque = true
            background = panelBackground
            border = JBUI.Borders.empty(
                LEGEND_TOP_GAP,
                FRAME_HORIZONTAL_INSET + LEGEND_LEFT_INSET,
                0,
                FRAME_HORIZONTAL_INSET + LEGEND_RIGHT_INSET,
            )
            add(titleLabel, BorderLayout.WEST)
            openButton?.let { add(it, BorderLayout.EAST) }
        }

        override fun paintComponent(graphics: Graphics) {
            super.paintComponent(graphics)
            val left = JBUI.scale(FRAME_HORIZONTAL_INSET)
            val right = width - left - 1
            val lineY = titleLabel.y + titleLabel.height / 2
            val lineGraphics = graphics.create()
            try {
                lineGraphics.color = lineColor
                lineGraphics.drawLine(left, lineY, right, lineY)
                lineGraphics.drawLine(left, lineY, left, height - 1)
                lineGraphics.drawLine(right, lineY, right, height - 1)
            } finally {
                lineGraphics.dispose()
            }
        }
    }

    private class ProjectWidgetSpeedSearchFilter(
        private val branchNames: ProjectWidgetBranchNames,
    ) : SpeedSearchFilter<PopupFactoryImpl.ActionItem> {
        override fun getIndexedString(value: PopupFactoryImpl.ActionItem): String {
            val projectAction = value.action as? ProjectToolbarWidgetPresentable
                ?: return value.text
            return listOfNotNull(
                projectAction.projectNameToDisplay,
                projectAction.providerPathToDisplay,
                projectAction.projectPathToDisplay,
                branchNames.get(value.action, projectAction.branchName),
            ).joinToString(" ")
        }
    }

    private companion object {
        const val PROJECT_WIDGET_POPUP_PLACE = "ProjectWidgetPopup"
        const val FRAME_THICKNESS = 1
        const val FRAME_HORIZONTAL_INSET = 6
        const val LEGEND_LEFT_INSET = 6
        const val LEGEND_RIGHT_INSET = 6
        const val LEGEND_TEXT_HORIZONTAL_PADDING = 4
        const val LEGEND_TOP_GAP = 5
    }
}

internal class ProjectWidgetGroups(sections: List<RecentProjectVisualSection>) {
    private val groupsByAction = IdentityHashMap<AnAction, Group>()

    init {
        sections.forEach { section ->
            val color = if (section.useNeutralColor) NEUTRAL_GROUP_COLOR else rainbowGroupColor(section.key)
            val group = Group(section.title, color)
            section.actions.forEach { groupsByAction[it] = group }
        }
    }

    fun frameFor(action: AnAction, previousAction: AnAction?, nextAction: AnAction?): Frame? {
        val group = groupsByAction[action] ?: return null
        return Frame(
            title = group.title,
            color = group.color,
            startsGroup = groupsByAction[previousAction] !== group,
            endsGroup = groupsByAction[nextAction] !== group,
        )
    }

    fun contains(action: AnAction): Boolean = groupsByAction.containsKey(action)

    data class Frame(
        val title: String,
        val color: Color,
        val startsGroup: Boolean,
        val endsGroup: Boolean,
    )

    private class Group(val title: String, val color: Color)

    private companion object {
        const val RAINBOW_HUE_STEP = 47
        const val RAINBOW_HUE_COUNT = 360

        val NEUTRAL_GROUP_COLOR: Color = JBColor(Color(0x66707A), Color(0x9AA4AE))

        fun rainbowGroupColor(directoryKey: String): Color {
            val hue = Math.floorMod(directoryKey.hashCode().toLong() * RAINBOW_HUE_STEP, RAINBOW_HUE_COUNT)
                .toFloat() / RAINBOW_HUE_COUNT
            return JBColor(
                Color.getHSBColor(hue, 0.72f, 0.68f),
                Color.getHSBColor(hue, 0.55f, 0.95f),
            )
        }
    }
}

internal data class ProjectWidgetDisplayDetails(
    val textLines: List<String>,
    val branchName: String?,
)

internal fun projectWidgetDisplayDetails(
    projectName: String,
    providerPath: String?,
    projectPath: String?,
    branchName: String?,
): ProjectWidgetDisplayDetails = ProjectWidgetDisplayDetails(
    textLines = listOfNotNull(projectName, providerPath, projectPath),
    branchName = branchName?.takeUnless(String::isBlank),
)
