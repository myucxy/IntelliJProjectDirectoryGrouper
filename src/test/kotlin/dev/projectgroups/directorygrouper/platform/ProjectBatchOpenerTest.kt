package dev.projectgroups.directorygrouper.platform

import dev.projectgroups.directorygrouper.domain.PathKeyStrategy
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.test.assertEquals

class ProjectBatchOpenerTest {
    @Test
    fun `opening waits for each project and skips duplicates and newly opened paths`() = runBlocking {
        val root = Path.of(System.getProperty("java.io.tmpdir"))
        val api = root.resolve("api")
        val web = root.resolve("web")
        val broken = root.resolve("broken")
        val last = root.resolve("last")
        val opened = mutableListOf<Path>()
        val calls = mutableListOf<Path>()
        val failures = openRecentProjects(
            listOf(api, api.resolve("temp/.."), web, broken, last), PathKeyStrategy.forCurrentHost(), { opened },
        ) { path ->
            yield()
            calls.add(path)
            if (path == api) opened.add(web)
            path != broken
        }
        assertEquals(listOf(api, broken, last), calls)
        assertEquals(1, failures)
    }
}
