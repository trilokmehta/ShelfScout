package com.shelfscout.domain.freebooks

/** Pure text helpers for the reader: boilerplate trimming, paragraphs and chapter headings. */
object GutenbergText {

    data class Chapter(val paragraphIndex: Int, val title: String)

    private val startMarker = Regex("""\*\*\*\s*START OF (THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*""", RegexOption.IGNORE_CASE)
    private val endMarker = Regex("""\*\*\*\s*END OF (THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*""", RegexOption.IGNORE_CASE)
    private val blankLines = Regex("\n[ \t]*\n+")
    private val chapterHeading = Regex(
        """(CHAPTER|Chapter|BOOK|Book|PART|Part|ACT|Act|SCENE|Scene)\s+([IVXLCDM]+|\d+)\b[.:\s-]*.{0,60}"""
    )
    private val romanOnly = Regex("""[IVXLCDM]{1,8}\.?""")

    /**
     * Removes the Project Gutenberg licence header and footer, keeping the book itself. When a marker
     * is missing the text on that side is kept as it is.
     */
    fun trimBoilerplate(raw: String): String {
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val start = startMarker.find(text)
        val afterStart = if (start != null) text.substring(start.range.last + 1) else text
        val end = endMarker.find(afterStart)
        val body = if (end != null) afterStart.substring(0, end.range.first) else afterStart
        return body.trim()
    }

    /**
     * True when a downloaded body is an HTML document rather than book text. Archive.org detail and
     * stream pages, and error pages, all start with markup. A leading BOM and whitespace are ignored.
     */
    fun looksLikeHtml(raw: String): Boolean {
        val head = raw.removePrefix("\uFEFF").trimStart().take(64).lowercase()
        return head.startsWith("<!doctype") || head.startsWith("<html")
    }

    /** Splits text into paragraphs at blank lines. Hard-wrapped lines are joined with single spaces. */
    fun splitParagraphs(body: String): List<String> =
        body.replace("\r\n", "\n").split(blankLines)
            .map { block -> block.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ").replace(Regex(" {2,}"), " ") }
            .filter { it.isNotEmpty() }

    /**
     * Drops stray one-to-three character marks that come from page layout rather than the story, such as a
     * lone roman numeral ("I", "vi") or a stray letter "v" or punctuation. Longer headings are kept.
     */
    fun dropStrayMarks(paragraphs: List<String>): List<String> = paragraphs.filter { p ->
        val t = p.trim()
        !(t.length <= 3 && t.all { !it.isLetterOrDigit() || it.lowercaseChar() in "ivxlcdm" })
    }

    /**
     * Drops scanner noise from OCR text (Internet Archive): paragraphs that are mostly symbols, have no
     * real words, or contain long run-together strings. Short headings such as "CHAPTER I" are kept.
     */
    fun dropOcrNoise(paragraphs: List<String>): List<String> = paragraphs.filter { isReadable(it) }

    private fun isReadable(p: String): Boolean {
        if (chapterHeading.matches(p) || romanOnly.matches(p)) return true
        val letters = p.count { it.isLetter() }
        if (letters < 12) return false
        if (letters.toDouble() / p.length < 0.7) return false
        val words = p.split(' ').filter { it.isNotEmpty() }
        if (words.any { it.length > 20 }) return false
        val real = words.count { w -> w.length >= 2 && w.all { it.isLetter() || it in ".,;:!?'\"-()" } }
        if (real < 3 || real.toDouble() / words.size < 0.7) return false
        // Fragments like "ic", "Bl", "SI" that are not real short words are scan debris.
        val fragments = words.count { w ->
            val t = w.trim('.', ',', ';', ':', '!', '?', '\'', '"', '(', ')', '-').lowercase()
            t.length <= 2 && t.isNotEmpty() && t !in shortWords
        }
        if (fragments.toDouble() / words.size > 0.2) return false
        // Long all-caps runs are normally noise; real headings are short or use common words.
        val upper = p.count { it.isUpperCase() }
        if (words.size > 6 && upper.toDouble() / letters > 0.8) {
            val common = words.count { it.lowercase().trim('.', ',', ';', ':', '!', '?') in commonWords }
            if (common.toDouble() / words.size < 0.25) return false
        }
        return true
    }

    private val shortWords = setOf(
        "a", "i", "an", "as", "at", "be", "by", "do", "go", "he", "if", "in", "is", "it", "me", "my",
        "no", "of", "on", "or", "so", "to", "up", "us", "we", "ye", "oh"
    )
    private val commonWords = shortWords + setOf(
        "the", "and", "for", "with", "his", "her", "that", "this", "from", "are", "was", "not", "all", "but"
    )

    /** Best-effort chapter headings such as "CHAPTER I. Down the Rabbit-Hole" or a lone roman numeral. */
    fun detectChapters(paragraphs: List<String>): List<Chapter> {
        val chapters = mutableListOf<Chapter>()
        paragraphs.forEachIndexed { index, paragraph ->
            val line = paragraph.trim()
            if (line.length <= 80 && (chapterHeading.matches(line) || romanOnly.matches(line))) {
                // Table-of-contents entries repeat the same heading; keep only the first of each run.
                if (chapters.lastOrNull()?.title != line) chapters += Chapter(index, line)
            }
        }
        return chapters
    }
}
