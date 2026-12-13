package com.shelfscout.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private val refDef = Regex("""^\[([^\]]+)]:\s*<?(\S+?)>?\s*$""")
private val refUse = Regex("""\[([^\]]+)]\[([^\]]*)]""")
private val token = Regex("""\[([^\]]+)]\(([^)\s]+)\)|<(https?://[^>\s]+)>|\*\*(.+?)\*\*|\*(.+?)\*|(https?://[^\s)<>]+)""")

/** Tiny markdown renderer for Open Library descriptions: links, bold, italics, bullets and rules. */
@Composable
fun MarkdownText(text: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val link = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    val style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface)
    Column(modifier) {
        // reference-style links: "[text][1]" with a "[1]: https://..." line somewhere below
        val lines0 = text.replace("\r", "").lines()
        val refs = lines0.mapNotNull { l -> refDef.find(l.trim())?.let { it.groupValues[1].lowercase() to it.groupValues[2] } }.toMap()
        val body0 = lines0.filter { refDef.find(it.trim()) == null }.joinToString("\n") { l ->
            refUse.replace(l) { m ->
                val url = refs[(m.groupValues[2].ifEmpty { m.groupValues[1] }).lowercase()]
                if (url != null) "[${m.groupValues[1]}]($url)" else m.value
            }
        }
        body0.lines().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> {}
                line.matches(Regex("-{3,}|\\*{3,}|_{3,}")) ->
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                else -> {
                    val bullet = line.startsWith("- ") || line.startsWith("* ")
                    val body = if (bullet) "•  " + line.drop(2) else line
                    val annotated = buildAnnotatedString { append(inline(body, link)) }
                    ClickableText(
                        annotated, style = style,
                        modifier = Modifier.padding(vertical = 3.dp),
                        onClick = { off -> annotated.getStringAnnotations("URL", off, off).firstOrNull()?.let { onLink(it.item) } }
                    )
                }
            }
        }
    }
}

private fun inline(s: String, link: SpanStyle): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in token.findAll(s)) {
        append(s.substring(last, m.range.first))
        val g = m.groupValues
        fun url(label: String, u: String) {
            pushStringAnnotation("URL", (if (u.startsWith("http")) u else "https://" + u).replace("http://openlibrary.org", "https://openlibrary.org"))
            withStyle(link) { append(label) }
            pop()
        }
        when {
            g[1].isNotEmpty() -> url(g[1], g[2])
            g[3].isNotEmpty() -> url(g[3].removePrefix("https://").removePrefix("http://").take(40), g[3])
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[4]) }
            g[5].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[5]) }
            else -> url(g[6].removePrefix("https://").removePrefix("http://").take(40), g[6])
        }
        last = m.range.last + 1
    }
    append(s.substring(last))
}
