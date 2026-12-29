package dev.projectgroups.directorygrouper.platform

import com.intellij.ide.BrowserUtil
import com.intellij.notification.Notification
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.util.io.HttpRequests
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.GitHubReleaseInfo
import dev.projectgroups.directorygrouper.domain.isNewerVersion
import dev.projectgroups.directorygrouper.domain.parseGitHubLatestReleaseJson
import dev.projectgroups.directorygrouper.settings.DirectoryGrouperSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

internal sealed interface UpdateCheckOutcome {
    data class UpdateAvailable(val currentVersion: String, val release: GitHubReleaseInfo) : UpdateCheckOutcome
    data class UpToDate(val currentVersion: String) : UpdateCheckOutcome
    data class Failed(val reason: String) : UpdateCheckOutcome
}

@Service(Service.Level.APP)
internal class GitHubUpdateChecker(private val scope: CoroutineScope) {
    private val checkedThisSession = AtomicBoolean(false)

    fun checkOnStartup(project: Project) {
        val settings = DirectoryGrouperSettings.getInstance().state
        if (!settings.autoCheckGitHubUpdates) return
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheckEpochMillis < CHECK_INTERVAL_MILLIS) return
        if (!checkedThisSession.compareAndSet(false, true)) return

        scope.launch {
            val outcome = performCheck()
            if (outcome is UpdateCheckOutcome.UpdateAvailable || outcome is UpdateCheckOutcome.UpToDate) {
                DirectoryGrouperSettings.getInstance().state.lastUpdateCheckEpochMillis = System.currentTimeMillis()
            }
            if (outcome is UpdateCheckOutcome.UpdateAvailable) {
                val ignored = DirectoryGrouperSettings.getInstance().state.ignoredUpdateVersion
                if (outcome.release.version != ignored) {
                    notifyUpdateAvailable(project, outcome)
                }
            }
        }
    }

    fun checkManually(project: Project?, onComplete: (UpdateCheckOutcome) -> Unit) {
        scope.launch {
            val outcome = performCheck()
            if (outcome is UpdateCheckOutcome.UpdateAvailable || outcome is UpdateCheckOutcome.UpToDate) {
                DirectoryGrouperSettings.getInstance().state.lastUpdateCheckEpochMillis = System.currentTimeMillis()
            }
            if (outcome is UpdateCheckOutcome.UpdateAvailable) {
                notifyUpdateAvailable(project, outcome)
            }
            ApplicationManager.getApplication().invokeLater {
                onComplete(outcome)
            }
        }
    }

    private suspend fun performCheck(): UpdateCheckOutcome {
        val currentVersion = installedPluginVersion()
            ?: return UpdateCheckOutcome.Failed("Plugin version unavailable")
        return withContext(Dispatchers.IO) {
            try {
                val body = HttpRequests.request(LATEST_RELEASE_API_URL)
                    .accept("application/vnd.github+json")
                    .userAgent("IntelliJProjectDirectoryGrouper/$currentVersion")
                    .connectTimeout(HTTP_TIMEOUT_MILLIS)
                    .readTimeout(HTTP_TIMEOUT_MILLIS)
                    .readString()
                val release = parseGitHubLatestReleaseJson(body)
                    ?: return@withContext UpdateCheckOutcome.Failed("No formal release found")
                if (isNewerVersion(currentVersion, release.version)) {
                    UpdateCheckOutcome.UpdateAvailable(currentVersion, release)
                } else {
                    UpdateCheckOutcome.UpToDate(currentVersion)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                LOG.info("GitHub update check failed: ${error.message}")
                UpdateCheckOutcome.Failed(error.message ?: error.javaClass.simpleName)
            }
        }
    }

    private fun installedPluginVersion(): String? {
        val descriptor = GitHubUpdateChecker::class.java.classLoader
            .getResourceAsStream("META-INF/plugin.xml")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: return null
        return Regex("""<version>\s*([^<\s]+)\s*</version>""")
            .find(descriptor)
            ?.groupValues
            ?.getOrNull(1)
    }

    private fun notifyUpdateAvailable(project: Project?, outcome: UpdateCheckOutcome.UpdateAvailable) {
        val group = NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP_ID) ?: return
        val notification = group.createNotification(
            DirectoryGrouperBundle.message("update.notification.title"),
            DirectoryGrouperBundle.message(
                "update.notification.content",
                outcome.release.version,
                outcome.currentVersion,
            ),
            NotificationType.INFORMATION,
        )
        outcome.release.downloadUrl?.let { zipUrl ->
            notification.addAction(
                object : NotificationAction(DirectoryGrouperBundle.message("update.action.download")) {
                    override fun actionPerformed(event: AnActionEvent, notification: Notification) {
                        BrowserUtil.browse(zipUrl)
                        notification.expire()
                    }
                },
            )
        }
        notification.addAction(
            object : NotificationAction(DirectoryGrouperBundle.message("update.action.releasePage")) {
                override fun actionPerformed(event: AnActionEvent, notification: Notification) {
                    BrowserUtil.browse(outcome.release.releaseUrl)
                    notification.expire()
                }
            },
        )
        notification.addAction(
            object : NotificationAction(DirectoryGrouperBundle.message("update.action.ignore")) {
                override fun actionPerformed(event: AnActionEvent, notification: Notification) {
                    DirectoryGrouperSettings.getInstance().state.ignoredUpdateVersion = outcome.release.version
                    notification.expire()
                }
            },
        )
        notification.notify(project)
    }

    companion object {
        const val PLUGIN_ID = "dev.projectgroups.directory-grouper"
        const val REPO_SLUG = "myucxy/IntelliJProjectDirectoryGrouper"
        const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$REPO_SLUG/releases/latest"
        const val CUSTOM_REPO_XML_URL =
            "https://github.com/$REPO_SLUG/releases/latest/download/updatePlugins.xml"
        private const val NOTIFICATION_GROUP_ID = "Project Directory Grouper"
        private const val CHECK_INTERVAL_MILLIS = 24L * 60 * 60 * 1000
        private const val HTTP_TIMEOUT_MILLIS = 5_000
        private val LOG: Logger = Logger.getInstance(GitHubUpdateChecker::class.java)

        fun getInstance(): GitHubUpdateChecker =
            ApplicationManager.getApplication().getService(GitHubUpdateChecker::class.java)
    }
}
