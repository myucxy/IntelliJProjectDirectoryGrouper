package dev.projectgroups.directorygrouper.welcome

import com.intellij.icons.AllIcons
import com.intellij.ide.IdeEventQueue
import com.intellij.ide.RecentProjectsManager
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.wm.WelcomeScreen
import com.intellij.openapi.wm.WelcomeScreenTab
import com.intellij.openapi.wm.WelcomeTabFactory
import com.intellij.openapi.wm.impl.welcomeScreen.TabbedWelcomeScreen.DefaultWelcomeScreenTab
import com.intellij.ui.TreeUIHelper
import com.intellij.util.concurrency.AppExecutorUtil
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.DirectoryGroupingEngine
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import dev.projectgroups.directorygrouper.platform.IntelliJRecentProjectSource
import dev.projectgroups.directorygrouper.platform.ProjectBatchOpener
import dev.projectgroups.directorygrouper.settings.DirectoryGrouperSettings
import java.nio.file.Path
import javax.swing.JComponent

class DirectoryGrouperWelcomeTabFactory : WelcomeTabFactory {
    override fun createWelcomeTabs(ws: WelcomeScreen, parentDisposable: Disposable): List<WelcomeScreenTab> {
        val guard = NativeWelcomeGroupClickGuard(ws.welcomePanel)
        @Suppress("DEPRECATION") // The EventDispatcher overload is also available on build 242.
        IdeEventQueue.getInstance().addDispatcher(
            IdeEventQueue.EventDispatcher { event -> guard.dispatch(event) },
            parentDisposable,
        )
        if (!DirectoryGrouperSettings.getInstance().state.showWelcomeDirectoryTab) return emptyList()
        return listOf(DirectoryGrouperWelcomeTab(parentDisposable))
    }
}

private class DirectoryGrouperWelcomeTab(private val parentDisposable: Disposable) :
    DefaultWelcomeScreenTab(DirectoryGrouperBundle.message("welcome.directoryTab"), AllIcons.Nodes.Folder) {
    private val source = IntelliJRecentProjectSource(addClearListItem = false)
    private val groupingEngine = DirectoryGroupingEngine()

    override fun buildComponent(): JComponent {
        val tree = WelcomeProjectTree { action, component, event ->
            ActionManager.getInstance().tryToExecute(action, event, component, ActionPlaces.WELCOME_SCREEN, true)
        }
        tree.accessibleContext.accessibleName = DirectoryGrouperBundle.message("welcome.directoryTab")
        tree.emptyText.text = DirectoryGrouperBundle.message("welcome.loading")
        TreeUIHelper.getInstance().installTreeSpeedSearch(tree, tree::searchText, true)

        ApplicationManager.getApplication().messageBus.connect(parentDisposable).subscribe(
            RecentProjectsManager.RECENT_PROJECTS_CHANGE_TOPIC,
            object : RecentProjectsManager.RecentProjectsChange {
                override fun change() = refresh(tree)
            },
        )
        val panel = WelcomeProjectBatchPanel(tree) { paths ->
            ApplicationManager.getApplication().getService(ProjectBatchOpener::class.java).open(paths)
        }
        refresh(tree)
        return panel
    }

    private fun refresh(tree: WelcomeProjectTree) {
        ReadAction.nonBlocking<Result<Pair<List<GroupedEntry<AnAction>>, List<Path>>>> {
            try {
                val groups = groupingEngine.group(source.getEntries(null), PathKeyStrategy.forCurrentHost())
                Result.success(groups to source.getOpenProjectPaths())
            } catch (error: LinkageError) {
                LOG.warn("Welcome screen directory grouping is unavailable", error)
                Result.failure(error)
            }
        }.coalesceBy(this).expireWith(parentDisposable).finishOnUiThread(ModalityState.any()) { result ->
            val messageKey = if (result.isFailure) "welcome.unavailable" else "welcome.empty"
            tree.emptyText.text = DirectoryGrouperBundle.message(messageKey)
            val (groups, openPaths) = result.getOrDefault(emptyList<GroupedEntry<AnAction>>() to emptyList())
            tree.showProjects(groups, openPaths)
        }.submit(AppExecutorUtil.getAppExecutorService())
    }

    private companion object {
        val LOG: Logger = Logger.getInstance(DirectoryGrouperWelcomeTab::class.java)
    }
}
