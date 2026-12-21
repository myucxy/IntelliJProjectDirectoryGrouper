package dev.projectgroups.directorygrouper.platform

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.icons.AllIcons
import com.intellij.openapi.wm.impl.headertoolbar.ProjectToolbarWidgetPresentable
import com.intellij.ui.popup.PopupFactoryImpl
import dev.projectgroups.directorygrouper.actions.RecentProjectVisualSection
import org.junit.jupiter.api.Test
import java.awt.Color
import java.awt.Component
import java.awt.Container
import java.awt.Point
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.SwingUtilities
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectWidgetBatchSelectionTest {
    @Test
    fun `group button follows filter and selected paths can span groups`() {
        val api = TestAction()
        val web = TestAction()
        val scratch = TestAction()
        val root = Path.of(System.getProperty("java.io.tmpdir"))
        val apiPath = root.resolve("atlas/api")
        val webPath = root.resolve("atlas/web")
        val scratchPath = root.resolve("scratch")
        val selection = ProjectWidgetBatchSelection(listOf(
            RecentProjectVisualSection("atlas", "atlas", listOf(api, web), projectPaths = mapOf(api to apiPath, web to webPath)),
            RecentProjectVisualSection("other", "Other", listOf(scratch), true, mapOf(scratch to scratchPath)),
        ))
        val visible = listOf(api, web, scratch)
        assertEquals(WidgetBatchButton("welcome.openAll", listOf(apiPath, webPath)), selection.groupButton(api, visible))
        assertEquals(WidgetBatchButton("batch.openMatching", listOf(webPath)), selection.groupButton(web, listOf(web)))
        assertNull(selection.groupButton(scratch, visible))
        selection.toggle(web)
        assertEquals(WidgetBatchButton("welcome.openSelected", listOf(webPath)), selection.groupButton(api, visible))
        assertTrue(selection.isSelectedGroupHeader(api, null))
        assertFalse(selection.isSelectedGroupHeader(web, api))
        selection.toggle(scratch)
        assertFalse(checkNotNull(selection.groupButton(api, visible)).enabled)
        assertEquals(listOf(webPath, scratchPath), selection.selectedPaths(visible))
        selection.retainVisible(listOf(api, scratch))
        assertEquals(listOf(scratchPath), selection.selectedPaths(visible))
    }

    @Test
    fun `toolbar hit testing separates the frame title its open button and the project row`() = SwingUtilities.invokeAndWait {
        val action = TestAction()
        val path = Path.of(System.getProperty("java.io.tmpdir")).resolve("atlas/api")
        val sections = listOf(RecentProjectVisualSection("atlas", "atlas", listOf(action), projectPaths = mapOf(action to path)))
        val selection = ProjectWidgetBatchSelection(sections)
        val renderer = ProjectWidgetPopupFactory.ProjectWidgetActionItemRenderer(
            { _, _, _, _, _ -> JLabel() }, sections, ProjectWidgetBranchNames.EMPTY, selection,
        )
        val createItem = PopupFactoryImpl.ActionItem::class.java.getDeclaredConstructor(AnAction::class.java, String::class.java)
        createItem.isAccessible = true
        val list = JList(arrayOf(createItem.newInstance(action, "api"))).apply {
            cellRenderer = renderer
            setSize(480, 200)
        }
        val bounds = list.getCellBounds(0, 0)
        val header = assertIs<WidgetBatchTarget.Header>(renderer.targetAt(list, Point(30, bounds.y + 10)))
        assertNull(header.button)
        val button = assertIs<WidgetBatchTarget.Header>(renderer.targetAt(list, Point(445, bounds.y + 10)))
        assertEquals(WidgetBatchButton("welcome.openAll", listOf(path)), button.button)
        assertEquals(WidgetBatchTarget.Row(action), renderer.targetAt(list, Point(30, bounds.y + bounds.height - 5)))
    }

    @Test
    fun `checked rows render bright check icon and batch pills harmonize with group or selection accents`() = SwingUtilities.invokeAndWait {
        val action = TestAction()
        val path = Path.of(System.getProperty("java.io.tmpdir")).resolve("atlas/api")
        val sections = listOf(RecentProjectVisualSection("atlas", "atlas", listOf(action), projectPaths = mapOf(action to path)))
        val selection = ProjectWidgetBatchSelection(sections)
        val renderer = ProjectWidgetPopupFactory.ProjectWidgetActionItemRenderer(
            { _, _, _, _, _ -> JLabel() }, sections, ProjectWidgetBranchNames.EMPTY, selection,
        )
        val createItem = PopupFactoryImpl.ActionItem::class.java.getDeclaredConstructor(AnAction::class.java, String::class.java)
        createItem.isAccessible = true
        val item = createItem.newInstance(action, "api")
        val list = JList(arrayOf(item)).apply {
            cellRenderer = renderer
            setSize(480, 200)
        }

        val uncheckedRow = renderer.getListCellRendererComponent(list, item, 0, false, false)
        assertFalse(uncheckedRow.allLabels().any { it.icon === BatchSelectionCheckIcon })

        selection.toggle(action)
        val checkedRow = renderer.getListCellRendererComponent(list, item, 0, false, false)
        assertTrue(checkedRow.allLabels().any { it.icon === BatchSelectionCheckIcon })

        val groupAccent = Color(0x52D1A0)
        val surface = Color(0x2B2D30)
        val groupPalette = resolveBatchPillPalette(surface, groupAccent, enabled = true, selected = false, hovered = false, pressed = false)
        val selectedPalette = resolveBatchPillPalette(surface, groupAccent, enabled = true, selected = true, hovered = false, pressed = false)
        val disabledPalette = resolveBatchPillPalette(surface, groupAccent, enabled = false, selected = false, hovered = false, pressed = false)
        assertEquals(groupAccent, groupPalette.foreground)
        assertEquals(BATCH_CHECK_ACCENT, selectedPalette.foreground)
        assertNotEquals(groupPalette.foreground, disabledPalette.foreground)

        val image = BufferedImage(160, 32, BufferedImage.TYPE_INT_ARGB)
        val g2 = image.createGraphics()
        try {
            BatchSelectionCheckIcon.paintIcon(null, g2, 2, 2)
            BatchActionPill("Open All (3)", surface, groupAccent, enabledState = true, selectedState = false, hoveredState = true).apply {
                size = preferredSize
                paint(g2)
            }
            BatchPillButton(selectedStyle = true).apply {
                text = "Open Selected (2)"
                size = preferredSize
                paint(g2)
            }
        } finally {
            g2.dispose()
        }
    }

    private fun Component.allLabels(): List<JLabel> = when (this) {
        is JLabel -> listOf(this)
        is Container -> components.flatMap { it.allLabels() }
        else -> emptyList()
    }

    private class TestAction : AnAction(), ProjectToolbarWidgetPresentable {
        override fun actionPerformed(event: AnActionEvent) = Unit
        override val projectNameToDisplay = "api"
        override val projectPathToDisplay = "/atlas/api"
        override val branchName = "main"
        override val projectIcon = AllIcons.Nodes.Project
        override val providerIcon = null
        override val activationTimestamp = null
    }
}
