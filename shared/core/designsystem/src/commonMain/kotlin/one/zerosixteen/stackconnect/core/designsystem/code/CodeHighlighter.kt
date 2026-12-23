package one.zerosixteen.stackconnect.core.designsystem.code

import androidx.compose.runtime.Immutable

/** What a part of a line of code is. The rest has the color of text. */
enum class CodeToken { KEYWORD, STRING, NUMBER, COMMENT }

/** Characters `start` until `end` of one line. */
@Immutable
data class CodeSpan(val start: Int, val end: Int, val token: CodeToken)

/**
 * Colors code by its shape: comments, strings, numbers and the words of the language. It reads the lines once and never
 * fails: what it does not understand stays plain.
 */
class CodeHighlighter private constructor(private val language: Language) {
    /** What was open at the end of a line: a comment or a string of several lines. */
    private class Open(val end: String, val token: CodeToken)

    fun spans(lines: List<String>): List<List<CodeSpan>> {
        var open: Open? = null
        return lines.map { text ->
            val line = Line(text)
            open = line.read(open)
            line.spans
        }
    }

    private inner class Line(private val text: String) {
        val spans = mutableListOf<CodeSpan>()
        private var at = 0

        /** Colors the line and answers what it leaves open. */
        fun read(before: Open?): Open? {
            var open = before
            if (open != null) open = close(open, from = 0)
            while (at < text.length) open = next()
            return open
        }

        private fun next(): Open? {
            val block = language.blocks.firstOrNull { text.startsWith(it.start, at) }
            val character = text[at]
            when {
                startsComment() -> take(text.length, CodeToken.COMMENT)
                block != null -> return close(Open(block.end, block.token), from = at + block.start.length)
                character in language.quotes -> take(endOfString(), CodeToken.STRING)
                character.isDigit() -> take(endOfNumber(), CodeToken.NUMBER)
                character.isLetter() || character == '_' || character == '@' -> takeWord()
                else -> at++
            }
            return null
        }

        /** Looks for the end of what is open; answers it again when the line does not have it. */
        private fun close(open: Open, from: Int): Open? {
            val end = text.indexOf(open.end, from)
            take(if (end < 0) text.length else end + open.end.length, open.token)
            return open.takeIf { end < 0 }
        }

        private fun take(end: Int, token: CodeToken) {
            if (end > at) spans += CodeSpan(at, end, token)
            at = end
        }

        private fun takeWord() {
            val end = endOfWord()
            val word = text.substring(at, end)
            if ((if (language.ignoresCase) word.lowercase() else word) in language.keywords) take(end, CodeToken.KEYWORD) else at = end
        }

        /** `#` opens a comment only at the start of a word: `$#` and `a#b` are something else. */
        private fun startsComment(): Boolean {
            if (language.lineComments.none { text.startsWith(it, at) }) return false
            return text[at] != '#' || at == 0 || text[at - 1].isWhitespace()
        }

        private fun endOfString(): Int {
            var end = at + 1
            while (end < text.length && text[end] != text[at]) end += if (text[end] == '\\') 2 else 1
            return minOf(end + 1, text.length)
        }

        private fun endOfWord(): Int {
            var end = at + 1
            while (end < text.length && text[end].isWordPart()) end++
            return end
        }

        private fun endOfNumber(): Int {
            var end = at + 1
            while (end < text.length && (text[end].isWordPart() || isDecimalPoint(end))) end++
            return end
        }

        private fun isDecimalPoint(index: Int) = text[index] == '.' && text.getOrNull(index + 1)?.isDigit() == true
    }

    private fun Char.isWordPart() = isLetterOrDigit() || this == '_'

    private class Block(val start: String, val end: String, val token: CodeToken)

    private class Language(
        keywords: String,
        val lineComments: List<String> = listOf("//"),
        val blocks: List<Block> = cBlocks,
        val quotes: String = "\"'",
        val ignoresCase: Boolean = false,
    ) {
        val keywords = keywords.split(' ').toSet()
    }

    companion object {
        /** Longer files stay plain. */
        const val MAX_LINES = 2_000

        /** `null` for a file whose language is unknown. */
        fun of(fileName: String): CodeHighlighter? {
            val name = fileName.substringAfterLast('/')
            val key = if ('.' in name) name.substringAfterLast('.').lowercase() else name.lowercase()
            return languages[key]?.let { CodeHighlighter(it) }
        }

        private val cBlocks = listOf(Block("/*", "*/", CodeToken.COMMENT))
        private val textBlocks = listOf(Block("\"\"\"", "\"\"\"", CodeToken.STRING)) + cBlocks

        private val swift = Language(
            "actor any as associatedtype async await break case catch class continue default defer deinit do else enum " +
                "extension false fileprivate final for func guard if import in init inout internal is isolated lazy let mutating " +
                "nil nonisolated open override precedencegroup private protocol public repeat required return self Self some " +
                "static struct subscript super switch throw throws true try typealias unowned var weak where while @MainActor " +
                "@Observable @State @Published",
            blocks = textBlocks,
            quotes = "\"",
        )
        private val kotlin = Language(
            "abstract actual annotation as break by catch class companion const constructor continue crossinline data do else " +
                "enum expect external false final finally for fun if import in infix init inline inner interface internal is " +
                "lateinit noinline null object open operator out override package private protected public reified return sealed " +
                "super suspend tailrec this throw true try typealias val value var vararg when where while @Composable @Test",
            blocks = textBlocks,
        )
        private val java = Language(
            "abstract assert boolean break byte case catch char class const continue default do double else enum extends " +
                "false final finally float for if implements import instanceof int interface long native new null package private " +
                "protected public record return sealed short static super switch synchronized this throw throws transient true " +
                "try var void volatile while",
            blocks = textBlocks,
        )
        private val script = Language(
            "abstract as async await break case catch class const continue debugger declare default delete do else enum " +
                "export extends false finally for from function get if implements import in instanceof interface keyof let " +
                "namespace new null of private protected public readonly return satisfies set static super switch this throw true " +
                "try type typeof undefined var void while with yield",
            blocks = cBlocks + Block("`", "`", CodeToken.STRING),
        )
        private val c = Language(
            "auto bool break case catch char class const constexpr continue default delete do double else enum explicit " +
                "extern false float for friend goto if inline int long namespace new nil NO noexcept NULL nullptr operator " +
                "private protected public register return self short signed sizeof static struct super switch template this throw " +
                "true try typedef typename union unsigned using virtual void volatile while YES @end @implementation @import " +
                "@interface @property @protocol @selector abstract async await base decimal foreach get internal is lock null " +
                "object out override params readonly ref sealed set string var where",
        )
        private val go = Language(
            "break case chan const continue default defer else fallthrough false for func go goto if import interface iota " +
                "map nil package range return select struct switch true type var",
            blocks = cBlocks + Block("`", "`", CodeToken.STRING),
        )

        // A lone quote is a lifetime in Rust.
        private val rust = Language(
            "as async await break const continue crate dyn else enum extern false fn for if impl in let loop match mod move " +
                "mut pub ref return self Self static struct super trait true type unsafe use where while",
            quotes = "\"",
        )
        private val dart = Language(
            "abstract as assert async await base break case catch class const continue covariant default deferred do dynamic " +
                "else enum export extends extension external factory false final finally for Function get if implements import in " +
                "interface is late library mixin new null on operator part required rethrow return sealed set static super switch " +
                "sync this throw true try typedef var void when while with yield",
        )
        private val python = Language(
            "and as assert async await break case class continue def del elif else except False finally for from global if " +
                "import in is lambda match None nonlocal not or pass raise return self True try while with yield",
            lineComments = listOf("#"),
            blocks = listOf(Block("\"\"\"", "\"\"\"", CodeToken.STRING), Block("'''", "'''", CodeToken.STRING)),
        )
        private val ruby = Language(
            "alias and begin break case class def do else elsif end ensure false for if in module next nil not or private " +
                "redo require require_relative rescue retry return self super then true undef unless until when while yield",
            lineComments = listOf("#"),
            blocks = emptyList(),
        )
        private val shell = Language(
            "case do done elif else esac exit export fi for function if in local return select set shift then trap until while",
            lineComments = listOf("#"),
            blocks = emptyList(),
        )
        private val yaml = Language("true false null yes no on off", lineComments = listOf("#"), blocks = emptyList())
        private val json = Language("true false null", lineComments = emptyList(), blocks = emptyList(), quotes = "\"")
        private val sql = Language(
            "add all alter and as asc begin between by case check column commit constraint create default delete desc " +
                "distinct drop else end exists foreign from group having if in index inner insert into is join key left like " +
                "limit not null offset on or order outer primary references returning rollback select set table then transaction " +
                "union unique update values view when where with",
            lineComments = listOf("--"),
            ignoresCase = true,
        )
        private val markup = Language(
            "",
            lineComments = emptyList(),
            blocks = listOf(Block("<!--", "-->", CodeToken.COMMENT)),
            quotes = "\"",
        )
        private val style = Language("important inherit initial none auto", lineComments = emptyList())

        private val languages: Map<String, Language> = buildMap {
            fun add(language: Language, vararg names: String) = names.forEach { put(it, language) }
            add(swift, "swift")
            add(kotlin, "kt", "kts", "gradle", "groovy")
            add(java, "java", "scala")
            add(script, "js", "jsx", "mjs", "cjs", "ts", "tsx", "vue")
            add(c, "c", "h", "m", "mm", "cc", "cpp", "hpp", "cs")
            add(go, "go")
            add(rust, "rs")
            add(dart, "dart")
            add(python, "py")
            add(ruby, "rb", "podspec", "gemfile", "podfile", "fastfile", "appfile", "matchfile", "rakefile")
            add(shell, "sh", "bash", "zsh", "makefile", "dockerfile", "justfile")
            add(yaml, "yml", "yaml", "toml", "properties", "ini", "xcconfig", "gitignore")
            add(json, "json", "xcstrings", "resolved")
            add(sql, "sql")
            add(markup, "xml", "html", "htm", "svg", "plist", "storyboard", "xib", "entitlements")
            add(style, "css", "scss")
        }
    }
}
