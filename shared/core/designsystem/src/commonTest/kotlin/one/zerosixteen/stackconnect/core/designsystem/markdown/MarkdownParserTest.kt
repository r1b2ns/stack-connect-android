package one.zerosixteen.stackconnect.core.designsystem.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The same cases as `StackMarkdownParserTests` on iOS. */
class MarkdownParserTest {
    private fun segments(block: MarkdownBlock?) = when (block) {
        is MarkdownBlock.Heading -> block.segments
        is MarkdownBlock.Paragraph -> block.segments
        else -> emptyList()
    }

    private fun text(block: MarkdownBlock?) =
        segments(block).filterIsInstance<MarkdownSegment.Styled>().joinToString("|") { it.text.text }

    private fun images(blocks: List<MarkdownBlock>) =
        blocks.flatMap(::segments).filterIsInstance<MarkdownSegment.Images>().flatMap { it.images }

    private fun styled(markdown: String): MarkdownText =
        assertIs<MarkdownSegment.Styled>(segments(MarkdownParser.parse(markdown).first()).single()).text

    private fun MarkdownText.part(span: MarkdownSpan) = text.substring(span.start, span.end)

    @Test
    fun headingsParagraphsCodeQuotesAndRules() {
        val blocks = MarkdownParser.parse(
            """
            # Title
            Some *text*
            continued.

            ## Section

            ```swift
            let a = 1

            let b = 2
            ```

            > Quoted
            > on two lines

            ---
            """.trimIndent(),
        )
        assertEquals(6, blocks.size, "$blocks")
        assertEquals(1, assertIs<MarkdownBlock.Heading>(blocks[0]).level)
        assertEquals("Title", text(blocks[0]))
        assertEquals("Some text continued.", text(blocks[1]))
        assertEquals(2, assertIs<MarkdownBlock.Heading>(blocks[2]).level)
        assertEquals(MarkdownBlock.Code("swift", "let a = 1\n\nlet b = 2"), blocks[3])
        assertEquals("Quoted on two lines", text(assertIs<MarkdownBlock.Quote>(blocks[4]).blocks.single()))
        assertEquals(MarkdownBlock.Rule, blocks[5])
    }

    @Test
    fun nestedOrderedAndTaskLists() {
        val ordered = assertIs<MarkdownBlock.Bullets>(MarkdownParser.parse("3. Third\n4. Fourth\n   - nested").single())
        assertTrue(ordered.isOrdered)
        assertEquals(3, ordered.start)
        assertEquals(2, ordered.items.size)
        val nested = assertIs<MarkdownBlock.Bullets>(ordered.items[1].blocks.last())
        assertFalse(nested.isOrdered)
        assertEquals(
            "nested",
            text(
                nested.items
                    .single()
                    .blocks
                    .single(),
            ),
        )

        val tasks = assertIs<MarkdownBlock.Bullets>(MarkdownParser.parse("- [x] Done\n- [ ] Todo\n- Plain").single())
        assertEquals(listOf(true, false, null), tasks.items.map { it.isChecked })
        assertEquals(
            "Done",
            text(
                tasks.items
                    .first()
                    .blocks
                    .single(),
            ),
        )
    }

    @Test
    fun tablesKeepAlignmentsAndCells() {
        val table = assertIs<MarkdownBlock.Table>(
            MarkdownParser.parse("| Name | Count | Note |\n|:-----|:-----:|-----:|\n| a | **1** | x |\n| b | 2 |").single(),
        )
        assertEquals(listOf("Name", "Count", "Note"), table.header.map { it.text })
        assertEquals(
            listOf(MarkdownBlock.Table.Alignment.START, MarkdownBlock.Table.Alignment.CENTER, MarkdownBlock.Table.Alignment.END),
            table.alignments,
        )
        assertEquals(listOf("a", "1", "x"), table.rows[0].map { it.text })
        assertEquals(2, table.rows.size)
    }

    @Test
    fun inlineStyles() {
        val text = styled("**bold** *italic* ~~gone~~ `code` ***both***")
        assertEquals("bold italic gone code both", text.text)
        val styles = text.spans.associate { text.part(it) to it.styles }
        assertEquals(setOf(MarkdownSpan.Style.BOLD), styles["bold"])
        assertEquals(setOf(MarkdownSpan.Style.ITALIC), styles["italic"])
        assertEquals(setOf(MarkdownSpan.Style.STRIKE), styles["gone"])
        assertEquals(setOf(MarkdownSpan.Style.CODE), styles["code"])
        assertEquals(setOf(MarkdownSpan.Style.BOLD, MarkdownSpan.Style.ITALIC), styles["both"])
    }

    @Test
    fun onlyWebLinksAreKept() {
        val text =
            styled(
                "[site](https://example.com) [bad](javascript:alert(1)) [top](#install) <https://auto.example.com> [ref]\n\n[ref]: https://ref.example.com",
            )
        assertEquals(
            listOf("https://example.com", "https://auto.example.com", "https://ref.example.com"),
            text.spans.mapNotNull { it.link },
        )
        assertTrue("bad" in text.text && "top" in text.text)
    }

    @Test
    fun bracketsThatAreNotALinkStay() {
        assertEquals("[WIP] Fix the build", styled("[WIP] Fix the build").text)
        assertEquals("a * b_c \\d", styled("a \\* b_c \\d").text)
    }

    @Test
    fun badgesAreOneRowWithTheirLinks() {
        val blocks = MarkdownParser.parse(
            """
            [![license](https://img.shields.io/badge/license-MIT-blue.svg)](https://example.org/MIT) ![ci](https://example.com/ci.png)

            Text after.
            """.trimIndent(),
        )
        val badges = assertIs<MarkdownSegment.Images>(segments(blocks.first()).single()).images
        assertEquals(listOf("license", "ci"), badges.map { it.alt })
        assertEquals("https://example.org/MIT", badges[0].link)
        assertEquals(MarkdownImageSource.Remote("https://raster.shields.io/badge/license-MIT-blue.png"), badges[0].source)
        assertFalse(badges[0].isVector)
        assertNull(badges[1].link)
        assertEquals("Text after.", text(blocks.last()))
    }

    @Test
    fun anImageSplitsTheTextAroundIt() {
        val blocks = MarkdownParser.parse("Before ![shot](https://example.com/a.png) after")
        assertEquals(3, segments(blocks.single()).size)
        assertEquals("Before|after", text(blocks.single()))
    }

    @Test
    fun htmlImagesWithSizesAndLinks() {
        val images = images(
            MarkdownParser.parse(
                """
                <p align="center">
                  <a href="https://example.com/app"><img src="https://example.com/logo.png" width="120px" height="40" alt="Logo"></a>
                </p>

                <picture>
                  <source media="(prefers-color-scheme: dark)" srcset="https://example.com/dark.png">
                  <img src="https://example.com/light.png" alt="Shot">
                </picture>
                """.trimIndent(),
            ),
        )
        assertEquals(listOf("Logo", "Shot"), images.map { it.alt })
        assertEquals(120, images[0].width)
        assertEquals(40, images[0].height)
        assertEquals("https://example.com/app", images[0].link)
        assertEquals(MarkdownImageSource.Remote("https://example.com/light.png"), images[1].source)
    }

    @Test
    fun htmlIsNeverShownRaw() {
        val blocks = MarkdownParser.parse(
            """
            <!-- hidden -->
            <h2 align="center">Install &amp; run</h2>
            <div><span class="x">Plain</span> <b>bold</b><br>next &lt;line&gt;</div>

            <details>
            <summary>More</summary>

            Hidden text.

            </details>
            """.trimIndent(),
        )
        val texts = blocks.map(::text)
        assertEquals(2, assertIs<MarkdownBlock.Heading>(blocks.first()).level)
        assertEquals(listOf("Install & run", "Plain bold\nnext <line>", "More", "Hidden text."), texts)
    }

    @Test
    fun inlineHtml() {
        val text = styled("Press <kbd>K</kbd> to <b>search</b><br>now &copy; &unknown;")
        assertEquals("Press K to search\nnow © &unknown;", text.text)
        assertEquals("search", text.part(text.spans.single { MarkdownSpan.Style.BOLD in it.styles }))
    }

    @Test
    fun entities() {
        assertEquals("a & b © ☃ \u00A0&unknown; \uD83D\uDE00", decodeEntities("a &amp; b &#169; &#x2603; &nbsp;&unknown; &#x1F600;"))
    }

    @Test
    fun repositoryPaths() {
        val expected = listOf(
            Triple("img/a.png", "docs", "docs/img/a.png"),
            Triple("./a.png", "", "a.png"),
            Triple("../a.png", "docs/guide", "docs/a.png"),
            Triple("/root.png", "docs", "root.png"),
            Triple("../../../x.md", "docs", "x.md"),
            Triple("My%20Docs/%C3%A9.md?raw=true#top", "", "My Docs/é.md"),
        )
        expected.forEach { (path, folder, result) -> assertEquals(result, MarkdownAddress.repositoryPath(path, folder)) }
        assertNull(MarkdownAddress.repositoryPath("#anchor", "docs"))
    }

    @Test
    fun onlyPlainWebAddressesOpen() {
        assertEquals("https://cdn.example.com/a.png", MarkdownAddress.web("//cdn.example.com/a.png"))
        listOf("docs/a.png", "file:///etc/hosts", "https://user@example.com", "intent://x", "https://").forEach {
            assertNull(MarkdownAddress.web(it), it)
        }
    }
}
