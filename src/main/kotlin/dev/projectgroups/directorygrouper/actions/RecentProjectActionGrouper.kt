package dev.projectgroups.directorygrouper.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.Separator
import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import dev.projectgroups.directorygrouper.domain.ProjectEntry
import java.nio.file.Path

class RecentProjectActionGrouper(
    private val layout: FlatRecentProjectActionLayout = FlatRecentProjectActionLayout(),
) {
    fun group(
        entries: List<ProjectEntry<AnAction>>,
        pathKeyStrategy: PathKeyStrategy,
        openProjectPaths: List<Path> = emptyList(),
    ): Array<AnAction> {
        val layout = layout.create(entries, pathKeyStrategy, openProjectPaths)
        val paths = layout.visualSections.flatMap { it.projectPaths.entries }.associate { it.toPair() }
        val choices = entries.mapNotNull { entry ->
            paths[entry.payload]?.let { ProjectBatchChoice(entry.displayName, it) }
        }.distinctBy { pathKeyStrategy.key(it.path) }
        val sectionIterator = layout.visualSections.iterator()
        return buildList {
            if (choices.isNotEmpty()) add(ChooseProjectsToOpenAction(choices))
            for (action in layout.actions) {
                add(action)
                if (action !is Separator) continue
                val section = sectionIterator.next()
                val groupPaths = section.projectPaths.values.distinctBy(pathKeyStrategy::key)
                if (!section.useNeutralColor && groupPaths.isNotEmpty()) add(OpenProjectGroupAction(section.title, groupPaths))
            }
        }.toTypedArray()
    }
}
