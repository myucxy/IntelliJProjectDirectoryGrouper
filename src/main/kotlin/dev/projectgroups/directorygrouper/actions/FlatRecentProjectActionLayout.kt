package dev.projectgroups.directorygrouper.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.Separator
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.DirectoryGroupingEngine
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import dev.projectgroups.directorygrouper.domain.sortedDirectoryGroups
import java.nio.file.Path

data class RecentProjectVisualSection(
    val key: String,
    val title: String,
    val actions: List<AnAction>,
    val useNeutralColor: Boolean = false,
    val projectPaths: Map<AnAction, Path> = emptyMap(),
)

data class FlatRecentProjectLayout(
    val actions: List<AnAction>,
    val visualSections: List<RecentProjectVisualSection>,
)

class FlatRecentProjectActionLayout(
    private val groupingEngine: DirectoryGroupingEngine = DirectoryGroupingEngine(),
    private val otherProjectsLabel: () -> String = {
        DirectoryGrouperBundle.message("projectWidget.otherProjects")
    },
) {
    fun create(
        entries: List<ProjectEntry<AnAction>>,
        pathKeyStrategy: PathKeyStrategy,
        openProjectPaths: List<Path>,
    ): FlatRecentProjectLayout {
        val groupedEntries = groupingEngine.group(entries, pathKeyStrategy, openProjectPaths)
        val groups = groupedEntries.sortedDirectoryGroups()
        val otherEntries = groupedEntries.filterIsInstance<GroupedEntry.Item<AnAction>>().map { it.project }
        val otherActions = otherEntries.mapNotNull(ProjectEntry<AnAction>::payload)
        val openKeys = openProjectPaths.mapTo(mutableSetOf(), pathKeyStrategy::key)
        fun pathsFor(projects: List<ProjectEntry<AnAction>>): Map<AnAction, Path> = buildMap {
            projects.forEach { entry ->
                val action = entry.payload ?: return@forEach
                val path = entry.localPath?.let(pathKeyStrategy::normalize) ?: return@forEach
                if (pathKeyStrategy.key(path) !in openKeys) put(action, path)
            }
        }
        val visualSections = mutableListOf<RecentProjectVisualSection>()
        val actions = buildList {
            groups.forEach { group ->
                val sectionActions = group.children.mapNotNull(ProjectEntry<AnAction>::payload)
                if (sectionActions.isNotEmpty()) {
                    add(Separator.create(group.name))
                    addAll(sectionActions)
                    visualSections += RecentProjectVisualSection(
                        key = group.key,
                        title = group.name,
                        actions = sectionActions,
                        projectPaths = pathsFor(group.children),
                    )
                }
            }

            if (otherActions.isNotEmpty()) {
                val title = otherProjectsLabel()
                add(Separator.create(title))
                addAll(otherActions)
                visualSections += RecentProjectVisualSection(
                    key = OTHER_SECTION_KEY,
                    title = title,
                    actions = otherActions,
                    useNeutralColor = true,
                    projectPaths = pathsFor(otherEntries),
                )
            }
        }
        return FlatRecentProjectLayout(actions, visualSections)
    }

    private companion object {
        const val OTHER_SECTION_KEY = "recent-projects:other"
    }
}
