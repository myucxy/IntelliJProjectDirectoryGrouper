package dev.projectgroups.directorygrouper.domain

internal data class GitHubReleaseInfo(
    val version: String,
    val releaseUrl: String,
    val downloadUrl: String? = null,
)

internal fun normalizeVersion(raw: String): String =
    raw.trim().removePrefix("v").removePrefix("V")

internal fun isNewerVersion(currentVersion: String, candidateVersion: String): Boolean {
    val current = parseVersion(currentVersion) ?: return false
    val candidate = parseVersion(candidateVersion) ?: return false
    return candidate > current
}

internal fun parseGitHubLatestReleaseJson(json: String): GitHubReleaseInfo? {
    if (extractJsonBoolean(json, "draft") == true) return null
    if (extractJsonBoolean(json, "prerelease") == true) return null

    val tagName = extractJsonString(json, "tag_name")?.let(::normalizeVersion)?.takeIf { it.isNotEmpty() }
        ?: return null
    if (parseVersion(tagName) == null) return null
    val htmlUrl = extractJsonString(json, "html_url")?.takeIf { it.startsWith("https://") }
        ?: return null
    val zipUrl = extractAllJsonStrings(json, "browser_download_url")
        .firstOrNull { it.startsWith("https://") && it.endsWith(".zip", ignoreCase = true) }

    return GitHubReleaseInfo(
        version = tagName,
        releaseUrl = htmlUrl,
        downloadUrl = zipUrl,
    )
}

private data class ParsedVersion(
    val core: List<Int>,
    val preRelease: List<String>,
) : Comparable<ParsedVersion> {
    override fun compareTo(other: ParsedVersion): Int {
        val maxCore = maxOf(core.size, other.core.size)
        for (i in 0 until maxCore) {
            val a = core.getOrElse(i) { 0 }
            val b = other.core.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1

        val maxPre = maxOf(preRelease.size, other.preRelease.size)
        for (i in 0 until maxPre) {
            val a = preRelease.getOrNull(i) ?: return -1
            val b = other.preRelease.getOrNull(i) ?: return 1
            val aNum = a.toIntOrNull()
            val bNum = b.toIntOrNull()
            val cmp = when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }
}

private fun parseVersion(raw: String): ParsedVersion? {
    val cleaned = normalizeVersion(raw).substringBefore('+')
    if (cleaned.isEmpty()) return null
    val dashIndex = cleaned.indexOf('-')
    val corePart = if (dashIndex >= 0) cleaned.substring(0, dashIndex) else cleaned
    val prePart = if (dashIndex >= 0) cleaned.substring(dashIndex + 1) else ""
    val coreNumbers = corePart.split('.').map { it.toIntOrNull() ?: return null }
    if (coreNumbers.isEmpty()) return null
    val preSegments = if (prePart.isEmpty()) emptyList() else prePart.split('.', '-').filter { it.isNotEmpty() }
    return ParsedVersion(coreNumbers, preSegments)
}

private fun extractJsonBoolean(json: String, key: String): Boolean? {
    val match = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)\b""").find(json) ?: return null
    return match.groupValues[1].toBooleanStrictOrNull()
}

private fun extractJsonString(json: String, key: String): String? =
    extractAllJsonStrings(json, key).firstOrNull()

private fun extractAllJsonStrings(json: String, key: String): List<String> {
    val compactPattern = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
    return compactPattern.findAll(json).map { unescapeJsonString(it.groupValues[1]) }.toList()
}

private fun unescapeJsonString(raw: String): String {
    val sb = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
        val c = raw[i]
        if (c == '\\' && i + 1 < raw.length) {
            when (val next = raw[i + 1]) {
                '"', '\\', '/' -> {
                    sb.append(next)
                    i += 2
                }
                'n' -> {
                    sb.append('\n')
                    i += 2
                }
                'r' -> {
                    sb.append('\r')
                    i += 2
                }
                't' -> {
                    sb.append('\t')
                    i += 2
                }
                'u' -> {
                    val hex = raw.substring((i + 2).coerceAtMost(raw.length), (i + 6).coerceAtMost(raw.length))
                    val code = hex.toIntOrNull(16)
                    if (hex.length == 4 && code != null) {
                        sb.append(code.toChar())
                        i += 6
                    } else {
                        sb.append(c)
                        i++
                    }
                }
                else -> {
                    sb.append(next)
                    i += 2
                }
            }
        } else {
            sb.append(c)
            i++
        }
    }
    return sb.toString()
}
