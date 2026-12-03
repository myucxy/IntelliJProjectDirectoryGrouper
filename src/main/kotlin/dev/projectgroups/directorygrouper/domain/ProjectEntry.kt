package dev.projectgroups.directorygrouper.domain

import java.nio.file.Path

data class ProjectEntry<T>(
    val stableId: String,
    val displayName: String,
    val localPath: Path?,
    val sourceIndex: Int,
    val lastOpenedAt: Long? = null,
    val payload: T? = null,
)

sealed interface GroupedEntry<out T> {
    data class Group<T>(
        val key: String,
        val name: String,
        val children: List<ProjectEntry<T>>,
        val hasOpenProject: Boolean = false,
    ) : GroupedEntry<T>

    data class Item<T>(val project: ProjectEntry<T>) : GroupedEntry<T>
}

internal fun <T> List<GroupedEntry<T>>.sortedDirectoryGroups(): List<GroupedEntry.Group<T>> =
    filterIsInstance<GroupedEntry.Group<T>>().sortedWith(
        compareByDescending<GroupedEntry.Group<T>> { it.hasOpenProject }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.key },
    )
