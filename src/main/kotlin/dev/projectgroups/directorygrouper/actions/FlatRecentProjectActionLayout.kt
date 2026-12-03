package dev.projectgroups.directorygrouper.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.Separator
import dev.projectgroups.directorygrouper.DirectoryGrouperBundle
import dev.projectgroups.directorygrouper.domain.DirectoryGroupingEngine
import dev.projectgroups.directorygrouper.domain.GroupedEntry
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import java.nio.file.Path

data class RecentProjectVisualSection(
    val key: String,
    val title: String,
    val actions: List<AnAction>,
    val useNeutralColor: Boolean = false,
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
        val groups = groupedEntries.filterIsInstance<GroupedEntry.Group<AnAction>>()
            .sortedWith(
                compareByDescending<GroupedEntry.Group<AnAction>> { it.hasOpenProject }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                    .thenBy { it.key },
            )
        val otherActions = groupedEntries.filterIsInstance<GroupedEntry.Item<AnAction>>()
            .mapNotNull { it.project.payload }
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
                )
            }
        }
        return FlatRecentProjectLayout(actions, visualSections)
    }

    private companion object {
        const val OTHER_SECTION_KEY = "recent-projects:other"
    }
}
