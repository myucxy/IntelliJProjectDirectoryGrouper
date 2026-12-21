package dev.projectgroups.directorygrouper.platform

import com.intellij.ide.impl.OpenProjectTask
import com.intellij.ide.impl.ProjectUtil
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.ProjectManager
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.nio.file.Files
import java.nio.file.Path

@Service(Service.Level.APP)
internal class ProjectBatchOpener(private val scope: CoroutineScope) {
    private val running = Mutex()

    fun open(paths: List<Path>) {
        scope.launch {
            if (!running.tryLock()) return@launch
            try {
                val failures = openRecentProjects(
                    paths,
                    PathKeyStrategy.forCurrentHost(),
                    openProjects = { ProjectManager.getInstance().openProjects.localProjectPaths() },
                ) { path ->
                    try {
                        Files.exists(path) &&
                            ProjectUtil.openOrImportAsync(path, OpenProjectTask().withForceOpenInNewFrame(true)) != null
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        LOG.warn("Could not open project $path", error)
                        false
                    }
                }
                if (failures > 0) {
                    NotificationGroupManager.getInstance().getNotificationGroup("Project Directory Grouper")
                        .createNotification(DirectoryGrouperBundle.message("welcome.openFailed", failures), NotificationType.WARNING)
                        .notify(null)
                }
            } finally {
                running.unlock()
            }
        }
    }

    private companion object {
        val LOG: Logger = Logger.getInstance(ProjectBatchOpener::class.java)
    }
}

internal suspend fun openRecentProjects(
    paths: List<Path>,
    strategy: PathKeyStrategy,
    openProjects: () -> List<Path>,
    open: suspend (Path) -> Boolean,
): Int {
    var failures = 0
    for (path in paths.mapNotNull(strategy::normalize).distinctBy(strategy::key)) {
        val key = strategy.key(path)
        if (openProjects().any { strategy.key(it) == key }) continue
        if (!open(path)) failures++
    }
    return failures
}
