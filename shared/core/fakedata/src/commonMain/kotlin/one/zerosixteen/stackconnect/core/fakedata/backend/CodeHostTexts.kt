package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeFileChange
import io.github.r1b2ns.stackcore.CodeFileChangeKind
import kotlin.io.encoding.Base64

/** The files of a demo repository: enough for a tree, a README, and diffs of every kind. */
internal class CodeHostTexts(val language: String, private val source: String, private val extension: String) {
    val sourcePath = "$source/MapScreen.$extension"
    val imagePath = "docs/images/banner.png"

    /** Lazy: the companion makes the instances before its texts below exist. */
    val files: Map<String, String> by lazy {
        mapOf(
            "README.md" to readme,
            "LICENSE" to "MIT License\n\nCopyright (c) 2026 Northwind Labs\n",
            ".gitignore" to "build/\n.idea/\n*.log\n",
            "docs/architecture.md" to "# Architecture\n\nScreens ask repositories, repositories ask the cache first.\n",
            "docs/caching.md" to "# Caching\n\n| Data | Kept for |\n|---|---|\n| Tiles | 30 days |\n| Routes | forever |\n",
            sourcePath to after.replace("+", "").trimEnd() + "\n",
            "$source/TileCache.$extension" to "// Tiles by region, the oldest region goes first.\n",
            "$source/route/Route.$extension" to "// A route and its points.\n",
            "$source/route/RouteReader.$extension" to "// Reads GPX files.\n",
        )
    }

    companion object {
        private val swift = CodeHostTexts("Swift", "Trailhead/Map", "swift")
        private val kotlin = CodeHostTexts("Kotlin", "app/src/main/map", "kt")
        private val typescript = CodeHostTexts("TypeScript", "src/gateway", "ts")

        fun of(path: String): CodeHostTexts = when {
            "android" in path -> kotlin
            "gateway" in path || "tokens" in path -> typescript
            else -> swift
        }

        /** One transparent pixel. */
        val pixel: ByteArray =
            Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==")

        private val after =
            """
            // The map and what lies on it.
            +let maxRegions = 12
            let map = Map(style: .outdoor)
            map.cache.evict(by: .region)
            map.show(route)
            """.trimIndent()

        private val patch =
            """
            @@ -1,4 +1,5 @@
             // The map and what lies on it.
            +let maxRegions = 12
             let map = Map(style: .outdoor)
            -map.cache.clear()
            +map.cache.evict(by: .region)
             map.show(route)
            @@ -20,3 +21,2 @@ func close()
             map.stop()
            -log("closed")
             route = nil
            """.trimIndent()

        /** One change of each kind: modified, added, renamed, deleted, binary and too large to show. */
        fun changes(texts: CodeHostTexts): List<CodeFileChange> = listOf(
            change(texts.sourcePath, CodeFileChangeKind.MODIFIED, patch),
            change("docs/caching.md", CodeFileChangeKind.ADDED, "@@ -0,0 +1,3 @@\n+# Caching\n+\n+Tiles stay for 30 days."),
            change("docs/architecture.md", CodeFileChangeKind.RENAMED, null).copy(previousPath = "docs/design.md"),
            change("docs/todo.md", CodeFileChangeKind.DELETED, "@@ -1,2 +0,0 @@\n-# To do\n-Evict tiles by region"),
            change(texts.imagePath, CodeFileChangeKind.MODIFIED, null).copy(isBinary = true),
            change("Resources/translations.json", CodeFileChangeKind.MODIFIED, null).copy(additions = 4_210u, deletions = 3_987u, isTooLarge = true),
        )

        private fun change(path: String, kind: CodeFileChangeKind, patch: String?) = CodeFileChange(
            path = path,
            previousPath = null,
            kind = kind,
            additions = patch
                .orEmpty()
                .lines()
                .count { it.startsWith("+") }
                .toUInt(),
            deletions = patch
                .orEmpty()
                .lines()
                .count { it.startsWith("-") }
                .toUInt(),
            patch = patch,
            isBinary = false,
            isTooLarge = false,
            objectId = null,
            previousObjectId = null,
            changeTrackingId = null,
        )

        private val readme =
            """
            # Trailhead

            ![Banner](docs/images/banner.png)

            Offline maps and GPS for hikers. See [the architecture](docs/architecture.md).

            ## Features

            - Maps that work **without a connection**
            - Routes from `GPX` files
              - with elevation
            - [x] Map styles
            - [ ] Live location

            > Take water with you.

            ```bash
            ./build.sh --release
            ```

            | Platform | Version |
            |---|---|
            | iOS | 17 |
            | Android | 8 |
            """.trimIndent() + "\n"

        const val RELEASE_NOTES = "## What's new\n\n- Offline tiles are evicted by region\n- Faster cold start\n\n**Thanks** to everyone who reported issues."

        const val PULL_REQUEST_BODY = "Tiles are now evicted **by region**, so the map of the current trip stays.\n\n- [x] Tests\n- [ ] Release notes\n\nCloses #60."

        const val ISSUE_WITH_TASKS = "After an update the downloaded regions are gone.\n\n- [x] Reproduce it\n- [ ] Fix the migration\n- [ ] Add a test"
    }
}
