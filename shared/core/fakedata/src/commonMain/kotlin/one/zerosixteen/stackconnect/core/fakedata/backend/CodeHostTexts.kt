package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.CodeFileChange
import io.github.r1b2ns.stackcore.CodeFileChangeKind
import kotlin.io.encoding.Base64

/** The files of a demo repository: enough for a tree, a README, and diffs of every kind. */
internal class CodeHostTexts(val language: String, private val source: String, private val extension: String) {
    val sourcePath = "$source/MapScreen.$extension"
    val imagePath = "docs/images/banner.png"

    private val code: String get() = when (extension) {
        "swift" -> SWIFT
        "kt" -> KOTLIN
        else -> TYPESCRIPT
    }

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
            "$source/TileStore.$extension" to code,
            REGIONS_PATH to regions,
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

        private const val REGIONS_PATH = "Resources/regions.json"
        private const val REGIONS = 480
        private const val PATCHED_REGIONS = 420

        private fun region(index: Int, zoom: Int) =
            listOf("  {", "    \"id\": \"region-$index\",", "    \"name\": \"Region $index\",", "    \"zoom\": $zoom,", "    \"isOffline\": ${index % 3 == 0}", "  },")

        /** Longer than what is coloured. */
        private val regions = (listOf("[") + (1..REGIONS).flatMap { region(it, 14) } + "  {}" + "]").joinToString("\n", postfix = "\n")

        private fun added(text: String) = text.trimEnd().lines().let { lines -> "@@ -0,0 +1,${lines.size} @@\n" + lines.joinToString("\n") { "+$it" } }

        /** One long hunk, to see that a long diff stays smooth. */
        private val longPatch = (1..PATCHED_REGIONS)
            .flatMap { index ->
                val new = region(index, 14).map { " $it" }.toMutableList()
                new[3] = "+" + new[3].drop(1)
                new.apply { add(3, "-" + region(index, 12)[3]) }
            }.joinToString("\n", prefix = "@@ -2,${PATCHED_REGIONS * 6} +2,${PATCHED_REGIONS * 6} @@\n")

        /** One change of each kind: modified, added, renamed, deleted, binary and too large to show. */
        fun changes(texts: CodeHostTexts): List<CodeFileChange> = listOf(
            change(texts.sourcePath, CodeFileChangeKind.MODIFIED, patch),
            change("docs/caching.md", CodeFileChangeKind.ADDED, "@@ -0,0 +1,3 @@\n+# Caching\n+\n+Tiles stay for 30 days."),
            change("docs/architecture.md", CodeFileChangeKind.RENAMED, null).copy(previousPath = "docs/design.md"),
            change("docs/todo.md", CodeFileChangeKind.DELETED, "@@ -1,2 +0,0 @@\n-# To do\n-Evict tiles by region"),
            change(texts.imagePath, CodeFileChangeKind.MODIFIED, null).copy(isBinary = true),
            change(texts.sourcePath.replace("MapScreen", "TileStore"), CodeFileChangeKind.ADDED, added(texts.code)),
            change(REGIONS_PATH, CodeFileChangeKind.MODIFIED, longPatch),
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

        private val SWIFT =
            """
            import Foundation

            /// Keeps the tiles of the downloaded regions.
            actor TileStore {
                private let folder: URL
                private var sizes: [String: Int] = [:]
                private let limit = 250_000_000 // bytes

                init(folder: URL) {
                    self.folder = folder
                }

                func tile(_ key: TileKey) async throws -> Data? {
                    let file = folder.appending(path: "\(key.region)/\(key.zoom)-\(key.x)-\(key.y).png")
                    guard FileManager.default.fileExists(atPath: file.path) else { return nil }
                    return try Data(contentsOf: file)
                }

                /* The region that was used last stays. */
                func evict(keeping region: String) throws {
                    var total = sizes.values.reduce(0, +)
                    for (name, size) in sizes where name != region && total > limit {
                        try FileManager.default.removeItem(at: folder.appending(path: name))
                        sizes[name] = nil
                        total -= size
                    }
                }
            }
            """.trimIndent() + "\n"

        private val KOTLIN =
            """
            package example.trailhead.map

            import java.io.File

            /** Keeps the tiles of the downloaded regions. */
            class TileStore(private val folder: File, private val limit: Long = 250_000_000) {
                private val sizes = mutableMapOf<String, Long>()

                suspend fun tile(key: TileKey): ByteArray? {
                    val file = File(folder, "${'$'}{key.region}/${'$'}{key.zoom}-${'$'}{key.x}-${'$'}{key.y}.png")
                    return if (file.exists()) file.readBytes() else null
                }

                /* The region that was used last stays. */
                fun evict(keeping: String) {
                    var total = sizes.values.sum()
                    for ((name, size) in sizes.toMap()) {
                        if (name == keeping || total <= limit) continue
                        File(folder, name).deleteRecursively()
                        sizes -= name
                        total -= size // bytes
                    }
                }
            }
            """.trimIndent() + "\n"

        private val TYPESCRIPT =
            """
            import { createServer } from "node:http";

            /** Answers the tiles of a region. */
            export interface TileKey {
              region: string;
              zoom: number;
            }

            const LIMIT = 250_000_000; // bytes

            export async function tile(key: TileKey): Promise<Uint8Array | null> {
              const answer = await fetch(`/tiles/${'$'}{key.region}/${'$'}{key.zoom}`);
              if (!answer.ok) {
                return null;
              }
              return new Uint8Array(await answer.arrayBuffer());
            }

            export const server = createServer((request, response) => {
              response.writeHead(200, { "content-type": "application/json" });
              response.end(JSON.stringify({ limit: LIMIT, path: request.url }));
            });
            """.trimIndent() + "\n"

        const val RELEASE_NOTES = "## What's new\n\n- Offline tiles are evicted by region\n- Faster cold start\n\n**Thanks** to everyone who reported issues."

        const val PULL_REQUEST_BODY = "Tiles are now evicted **by region**, so the map of the current trip stays.\n\n- [x] Tests\n- [ ] Release notes\n\nCloses #60."

        const val ISSUE_WITH_TASKS = "After an update the downloaded regions are gone.\n\n- [x] Reproduce it\n- [ ] Fix the migration\n- [ ] Add a test"
    }
}
