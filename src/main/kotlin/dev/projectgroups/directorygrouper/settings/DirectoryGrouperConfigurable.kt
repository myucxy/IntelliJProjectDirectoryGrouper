package dev.projectgroups.directorygrouper.settings

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.options.Configurable
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.platform.GitHubUpdateChecker
import dev.projectgroups.directorygrouper.platform.UpdateCheckOutcome
import java.awt.Component
import java.awt.FlowLayout
import java.awt.datatransfer.StringSelection
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel

class DirectoryGrouperConfigurable : Configurable {
    private var autoGroupMenusCheckBox: JBCheckBox? = null
    private var autoLoadGitBranchesCheckBox: JBCheckBox? = null
    private var welcomeDirectoryTabCheckBox: JBCheckBox? = null
    private var autoCheckUpdatesCheckBox: JBCheckBox? = null
    private var updateStatusLabel: JBLabel? = null

    override fun getDisplayName(): String = DISPLAY_NAME

    override fun createComponent(): JComponent {
        val groupingCheckBox = JBCheckBox(DirectoryGrouperBundle.message("settings.autoGroupMenus"))
        val gitBranchesCheckBox = JBCheckBox(
            DirectoryGrouperBundle.message("settings.autoLoadGitBranchesWhenMissing"),
        )
        val welcomeTabCheckBox = JBCheckBox(DirectoryGrouperBundle.message("settings.showWelcomeDirectoryTab"))
        val updatesCheckBox = JBCheckBox(DirectoryGrouperBundle.message("settings.autoCheckGitHubUpdates"))
        val statusLabel = JBLabel("").apply {
            foreground = UIUtil.getContextHelpForeground()
        }
        autoGroupMenusCheckBox = groupingCheckBox
        autoLoadGitBranchesCheckBox = gitBranchesCheckBox
        welcomeDirectoryTabCheckBox = welcomeTabCheckBox
        autoCheckUpdatesCheckBox = updatesCheckBox
        updateStatusLabel = statusLabel

        val checkNowButton = JButton(DirectoryGrouperBundle.message("settings.checkUpdatesNow"))
        checkNowButton.addActionListener {
            checkNowButton.isEnabled = false
            statusLabel.text = DirectoryGrouperBundle.message("update.status.checking")
            GitHubUpdateChecker.getInstance().checkManually(null) { outcome ->
                if (updateStatusLabel !== statusLabel) return@checkManually
                checkNowButton.isEnabled = true
                statusLabel.text = when (outcome) {
                    is UpdateCheckOutcome.UpdateAvailable ->
                        DirectoryGrouperBundle.message("update.status.available", outcome.release.version)
                    is UpdateCheckOutcome.UpToDate ->
                        DirectoryGrouperBundle.message("update.status.upToDate", outcome.currentVersion)
                    is UpdateCheckOutcome.Failed ->
                        DirectoryGrouperBundle.message("update.status.failed")
                }
            }
        }

        val copyRepoUrlButton = JButton(DirectoryGrouperBundle.message("settings.copyCustomRepoUrl"))
        copyRepoUrlButton.addActionListener {
            CopyPasteManager.getInstance().setContents(StringSelection(GitHubUpdateChecker.CUSTOM_REPO_XML_URL))
            statusLabel.text = DirectoryGrouperBundle.message("settings.copyCustomRepoUrl.copied")
        }

        val updateActionsPanel = JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0)).apply {
            alignmentX = Component.LEFT_ALIGNMENT
            border = JBUI.Borders.empty(6, 16, 0, 0)
            isOpaque = false
            add(checkNowButton)
            add(copyRepoUrlButton)
            add(statusLabel)
        }

        val repoHintLabel = JBLabel(
            "<html>${
                DirectoryGrouperBundle.message(
                    "settings.customRepoUrl.hint",
                    GitHubUpdateChecker.CUSTOM_REPO_XML_URL,
                )
            }</html>",
        ).apply {
            alignmentX = Component.LEFT_ALIGNMENT
            foreground = UIUtil.getContextHelpForeground()
            border = JBUI.Borders.empty(4, 24, 0, 0)
        }

        return JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = JBUI.Borders.empty(8)
            add(groupingCheckBox.asSettingsRow())
            add(descriptionLabel("settings.autoGroupMenus.description"))
            add(Box.createVerticalStrut(JBUI.scale(12)))
            add(gitBranchesCheckBox.asSettingsRow())
            add(descriptionLabel("settings.autoLoadGitBranchesWhenMissing.description"))
            add(Box.createVerticalStrut(JBUI.scale(12)))
            add(welcomeTabCheckBox.asSettingsRow())
            add(descriptionLabel("settings.showWelcomeDirectoryTab.description"))
            add(Box.createVerticalStrut(JBUI.scale(12)))
            add(updatesCheckBox.asSettingsRow())
            add(descriptionLabel("settings.autoCheckGitHubUpdates.description"))
            add(updateActionsPanel)
            add(repoHintLabel)
        }
    }

    override fun isModified(): Boolean =
        autoGroupMenusCheckBox?.isSelected != DirectoryGrouperSettings.getInstance().state.autoGroupMenus ||
            autoLoadGitBranchesCheckBox?.isSelected !=
                DirectoryGrouperSettings.getInstance().state.autoLoadGitBranchesWhenMissing ||
            welcomeDirectoryTabCheckBox?.isSelected !=
                DirectoryGrouperSettings.getInstance().state.showWelcomeDirectoryTab ||
            autoCheckUpdatesCheckBox?.isSelected !=
                DirectoryGrouperSettings.getInstance().state.autoCheckGitHubUpdates

    override fun apply() {
        autoGroupMenusCheckBox?.let {
            DirectoryGrouperSettings.getInstance().state.autoGroupMenus = it.isSelected
        }
        autoLoadGitBranchesCheckBox?.let {
            DirectoryGrouperSettings.getInstance().state.autoLoadGitBranchesWhenMissing = it.isSelected
        }
        welcomeDirectoryTabCheckBox?.let {
            DirectoryGrouperSettings.getInstance().state.showWelcomeDirectoryTab = it.isSelected
        }
        autoCheckUpdatesCheckBox?.let {
            DirectoryGrouperSettings.getInstance().state.autoCheckGitHubUpdates = it.isSelected
        }
    }

    override fun reset() {
        val state = DirectoryGrouperSettings.getInstance().state
        autoGroupMenusCheckBox?.isSelected = state.autoGroupMenus
        autoLoadGitBranchesCheckBox?.isSelected = state.autoLoadGitBranchesWhenMissing
        welcomeDirectoryTabCheckBox?.isSelected = state.showWelcomeDirectoryTab
        autoCheckUpdatesCheckBox?.isSelected = state.autoCheckGitHubUpdates
        updateStatusLabel?.text = ""
    }

    override fun disposeUIResources() {
        autoGroupMenusCheckBox = null
        autoLoadGitBranchesCheckBox = null
        welcomeDirectoryTabCheckBox = null
        autoCheckUpdatesCheckBox = null
        updateStatusLabel = null
    }

    private fun JBCheckBox.asSettingsRow(): JBCheckBox = apply {
        alignmentX = Component.LEFT_ALIGNMENT
    }

    private fun descriptionLabel(messageKey: String): JBLabel =
        JBLabel("<html>${DirectoryGrouperBundle.message(messageKey)}</html>").apply {
            alignmentX = Component.LEFT_ALIGNMENT
            border = JBUI.Borders.empty(2, 24, 0, 0)
        }

    companion object {
        const val DISPLAY_NAME = "项目目录分组"
    }
}
