package dev.projectgroups.directorygrouper.actions

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.ListSpeedSearch
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.ui.JBUI
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.platform.ProjectBatchOpener
import java.awt.Dimension
import java.nio.file.Path
import javax.swing.JComponent
import javax.swing.ListSelectionModel

internal class OpenProjectGroupAction(title: String, internal val paths: List<Path>) : DumbAwareAction(
    DirectoryGrouperBundle.message("welcome.openAll", paths.size),
    DirectoryGrouperBundle.message("welcome.openAll.description", title),
    AllIcons.Actions.MoveToWindow,
) {
    override fun actionPerformed(event: AnActionEvent) = service<ProjectBatchOpener>().open(paths)
}

internal data class ProjectBatchChoice(val name: String, val path: Path) {
    override fun toString(): String = "$name   $path"
}

internal class ChooseProjectsToOpenAction(private val projects: List<ProjectBatchChoice>) : DumbAwareAction(
    DirectoryGrouperBundle.message("batch.chooseProjects"), null, AllIcons.Actions.MoveToWindow,
) {
    override fun actionPerformed(event: AnActionEvent) {
        val dialog = ChooseProjectsDialog(event.project, projects)
        if (dialog.showAndGet()) service<ProjectBatchOpener>().open(dialog.selectedPaths())
    }
}

private class ChooseProjectsDialog(project: Project?, projects: List<ProjectBatchChoice>) : DialogWrapper(project) {
    private val list = JBList(projects).apply {
        selectionMode = ListSelectionModel.MULTIPLE_INTERVAL_SELECTION
        ListSpeedSearch.installOn(this) { it.toString() }
    }

    init {
        title = DirectoryGrouperBundle.message("batch.chooseProjects.title")
        init()
        updateOpenButton()
        list.addListSelectionListener { updateOpenButton() }
    }

    override fun createCenterPanel(): JComponent = JBScrollPane(list).apply {
        preferredSize = Dimension(JBUI.scale(500), JBUI.scale(280))
    }

    override fun getPreferredFocusedComponent(): JComponent = list

    fun selectedPaths(): List<Path> = list.selectedValuesList.map { it.path }

    private fun updateOpenButton() {
        val count = list.selectedIndices.size
        setOKButtonText(DirectoryGrouperBundle.message("welcome.openSelected", count))
        isOKActionEnabled = count > 0
    }
}
