package io.github.alexmaryin.docxktm.templates

import io.github.alexmaryin.docxktm.extensions.getDocxElements
import io.github.alexmaryin.docxktm.extensions.runs
import io.github.alexmaryin.docxktm.extensions.text
import io.github.alexmaryin.docxktm.extensions.unwrapDocxElement
import org.docx4j.XmlUtils
import org.docx4j.jaxb.Context
import org.docx4j.openpackaging.packages.WordprocessingMLPackage
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart
import org.docx4j.openpackaging.parts.WordprocessingML.HeaderPart
import org.docx4j.wml.ContentAccessor
import org.docx4j.wml.Document
import org.docx4j.wml.Ftr
import org.docx4j.wml.Hdr
import org.docx4j.wml.P
import org.docx4j.wml.R
import org.docx4j.wml.Tbl
import org.docx4j.wml.Tc
import org.docx4j.wml.Text
import org.docx4j.wml.Tr
import org.mvel2.MVEL
import org.mvel2.integration.VariableResolver
import org.mvel2.integration.impl.MapVariableResolverFactory
import org.mvel2.integration.impl.SimpleValueResolver
import org.mvel2.templates.CompiledTemplate
import org.mvel2.templates.TemplateCompiler
import org.mvel2.templates.TemplateRuntime

/**
 * Safe template processing pipeline.
 *
 * Responsibilities:
 * - normalizes template markers split across runs without deleting bookmarks,
 *   content controls, comments, or unrelated document content;
 * - performs literal string-map replacement and MVEL/expression replacement with
 *   XML-safe literal values;
 * - expands table row loops in place (including nested tables/headers/footers);
 * - evaluates block and inline MVEL directives/expressions;
 * - preserves all document parts rather than operating only on the body.
 */
internal class TemplateProcessor(
    private val document: WordprocessingMLPackage,
    private val data: Map<String, Any?>,
    private val filler: String
) {
    private val jc = Context.jc
    private val compiledTemplates = mutableMapOf<String, CompiledTemplate>()

    fun processAdvanced() {
        forEachRoot { root ->
            normalizeMarkersInRoot(root)
            val content = rootContent(root) ?: return@forEachRoot
            val nodes = parseContent(content)
            val evaluated = evaluateNodes(nodes, data)
            content.clear()
            content.addAll(evaluated)
        }
    }

    fun processSimpleMap(dict: Map<String, String>) {
        forEachRoot { root ->
            normalizeMarkersInRoot(root)
            walkParagraphs(root) { paragraph ->
                replaceMatches(paragraph, Regex("""\$\{([^{}]+)\}""")) { match ->
                    val key = match.groupValues[1]
                    dict[key] ?: filler
                }
            }
        }
    }

    private fun forEachRoot(action: (Any) -> Unit) {
        document.mainDocumentPart.jaxbElement?.let { action(it) }
        document.parts.parts.values.forEach { part ->
            when (part) {
                is HeaderPart -> part.jaxbElement?.let { action(it) }
                is FooterPart -> part.jaxbElement?.let { action(it) }
            }
        }
    }

    private fun rootContent(root: Any): MutableList<Any>? = when (root) {
        is Document -> root.body.content
        is Hdr -> root.content
        is Ftr -> root.content
        else -> null
    }

    private fun normalizeMarkersInRoot(root: Any) {
        walkParagraphs(root) { paragraph -> normalizeMarkersInParagraph(paragraph) }
    }

    private fun walkParagraphs(root: Any, action: (P) -> Unit) {
        val content = rootContent(root) ?: return
        content.forEach { walkElement(it, action) }
    }

    private fun walkElement(element: Any, action: (P) -> Unit) {
        val unwrapped = element.unwrapDocxElement()
        if (unwrapped is P) {
            action(unwrapped)
        }
        if (unwrapped is ContentAccessor) {
            unwrapped.content.toList().forEach { child -> walkElement(child, action) }
        }
    }

    // ------------------------- text node normalization -------------------------

    private data class TextEntry(val text: Text, val start: Int, val end: Int)

    private fun textEntries(paragraph: P): List<TextEntry> {
        val entries = mutableListOf<TextEntry>()
        var offset = 0
        paragraph.runs().forEach { run ->
            run.content.getDocxElements<Text>().forEach { text ->
                val value = text.value ?: ""
                entries += TextEntry(text, offset, offset + value.length)
                offset += value.length
            }
        }
        return entries
    }

    private fun combinedText(entries: List<TextEntry>, values: List<String>): String =
        values.joinToString("")

    private fun collectText(paragraph: P): Pair<List<TextEntry>, String> {
        val entries = textEntries(paragraph)
        val values = entries.map { it.text.value ?: "" }
        return entries to combinedText(entries, values)
    }

    private fun normalizeMarkersInParagraph(paragraph: P) {
        val (entries, combined) = collectText(paragraph)
        if (combined.isEmpty()) return
        val markerRegex = Regex("""\$\{[^{}]*\}|@(?:foreach|if|else|end)\s*\{[^{}]*\}""")
        val markers = markerRegex.findAll(combined).toList()
        if (markers.isEmpty()) return
        val replacements = markers.mapNotNull { match ->
            val start = match.range.first
            val end = match.range.last + 1
            val contained = entries.any { entry ->
                entry.start <= start && entry.end >= end && entry.end > entry.start
            }
            if (contained) null
            else TextReplacement(start, end, match.value)
        }
        if (replacements.isNotEmpty()) {
            applyTextReplacements(entries, combined, replacements)
        }
    }

    private data class TextReplacement(val start: Int, val end: Int, val value: String)

    private fun applyTextReplacements(entries: List<TextEntry>, combined: String, replacements: List<TextReplacement>) {
        val sorted = replacements.sortedBy { it.start }
        entries.forEach { entry ->
            val es = entry.start
            val ee = entry.end
            if (es == ee) return@forEach
            val out = StringBuilder()
            var cursor = es
            while (cursor < ee) {
                val covering = sorted.firstOrNull { it.start < cursor && it.end > cursor }
                if (covering != null) {
                    cursor = minOf(covering.end, ee)
                    continue
                }
                val next = sorted.firstOrNull { it.start >= cursor && it.start < ee }
                if (next != null) {
                    out.append(combined, cursor, next.start)
                    out.append(next.value)
                    if (next.end > ee) {
                        cursor = ee
                        break
                    }
                    cursor = next.end
                } else {
                    out.append(combined, cursor, ee)
                    cursor = ee
                }
            }
            val newValue = out.toString()
            if (newValue != entry.text.value) {
                entry.text.value = newValue
                updateSpaceAttribute(entry.text, newValue)
            }
        }
    }

    private fun updateSpaceAttribute(text: Text, value: String) {
        if (value.startsWith(" ") || value.endsWith(" ") || value.startsWith("\t") || value.endsWith("\t")) {
            text.space = "preserve"
        }
    }

    private fun replaceMatches(paragraph: P, regex: Regex, transform: (MatchResult) -> String?) {
        val (entries, combined) = collectText(paragraph)
        if (combined.isEmpty()) return
        val replacements = regex.findAll(combined).mapNotNull { match ->
            val value = transform(match)
            if (value == null) null
            else TextReplacement(match.range.first, match.range.last + 1, value)
        }.toList()
        if (replacements.isNotEmpty()) {
            applyTextReplacements(entries, combined, replacements)
        }
    }

    // ------------------------- block/row loop processing -------------------------

    private sealed interface TemplateToken {
        data class Raw(val element: Any) : TemplateToken
        data class Directive(val kind: String, val argument: String) : TemplateToken
    }

    private sealed interface BlockNode {
        data class Raw(val element: Any) : BlockNode
        data class Loop(val itemVariable: String, val collectionPath: String, val body: List<BlockNode>) : BlockNode
        data class Conditional(val condition: String, val thenBody: List<BlockNode>, val elseBody: List<BlockNode>) : BlockNode
    }

    private val directivePattern = Regex("""@(foreach|if|else|end)\s*\{([^{}]*)\}""")
    private val loopMarkerPattern = Regex("""@foreach\s*\{\s*([^}]+?)\s*}""")
    private val endMarkerPattern = Regex("""@end\s*\{\s*}""")

    private fun parseStandaloneDirectives(paragraph: P): List<TemplateToken.Directive>? {
        val text = paragraph.text()
        val matches = directivePattern.findAll(text).toList()
        if (matches.isEmpty()) return null
        val remainder = directivePattern.replace(text, "").trim()
        if (remainder.isNotEmpty()) return null
        return matches.map { match ->
            TemplateToken.Directive(match.groupValues[1], match.groupValues[2].trim())
        }
    }

    private fun parseContent(content: List<Any>): List<BlockNode> {
        val tokens = mutableListOf<TemplateToken>()
        content.forEach { raw ->
            val unwrapped = raw.unwrapDocxElement()
            if (unwrapped is P) {
                val directives = parseStandaloneDirectives(unwrapped)
                if (directives != null) {
                    directives.forEach { tokens += it }
                } else {
                    tokens += TemplateToken.Raw(raw)
                }
            } else {
                tokens += TemplateToken.Raw(raw)
            }
        }
        val (nodes, next) = parseNodes(tokens, 0, emptySet())
        require(next == tokens.size) { "Unexpected template directive at end of content" }
        return nodes
    }

    private fun parseNodes(
        tokens: List<TemplateToken>,
        start: Int,
        stopKinds: Set<String>
    ): Pair<List<BlockNode>, Int> {
        val nodes = mutableListOf<BlockNode>()
        var index = start
        while (index < tokens.size) {
            when (val token = tokens[index]) {
                is TemplateToken.Raw -> {
                    nodes += BlockNode.Raw(token.element)
                    index++
                }

                is TemplateToken.Directive -> when (token.kind) {
                    "foreach" -> {
                        val (itemVariable, collectionPath) = parseLoopDefinition(token.argument)
                        val (body, next) = parseNodes(tokens, index + 1, setOf("end"))
                        val stop = tokens.getOrNull(next) as? TemplateToken.Directive
                        require(stop?.kind == "end") {
                            "Missing @end{} for @foreach{${token.argument}}"
                        }
                        index = next + 1
                        nodes += BlockNode.Loop(itemVariable, collectionPath, body)
                    }

                    "if" -> {
                        val condition = token.argument.trim()
                        require(condition.isNotEmpty()) { "@if{} requires a condition expression" }
                        val (thenBody, nextAfterThen) = parseNodes(tokens, index + 1, setOf("else", "end"))
                        var elseBody = emptyList<BlockNode>()
                        var next = nextAfterThen
                        val stopAfterThen = tokens.getOrNull(next) as? TemplateToken.Directive
                        if (stopAfterThen?.kind == "else") {
                            val (parsedElse, nextAfterElse) = parseNodes(tokens, next + 1, setOf("end"))
                            elseBody = parsedElse
                            next = nextAfterElse
                        }
                        val stop = tokens.getOrNull(next) as? TemplateToken.Directive
                        require(stop?.kind == "end") { "Missing @end{} for @if{$condition}" }
                        index = next + 1
                        nodes += BlockNode.Conditional(condition, thenBody, elseBody)
                    }

                    "else", "end" -> {
                        if (token.kind in stopKinds) {
                            return nodes to index
                        }
                        throw IllegalArgumentException("Unexpected @${token.kind}{} template directive")
                    }

                    else -> throw IllegalArgumentException("Unsupported template directive '@${token.kind}'")
                }
            }
        }
        return nodes to index
    }

    private fun parseLoopDefinition(raw: String): Pair<String, String> {
        require(raw.contains(':')) {
            "Malformed @foreach marker '$raw': expected '@foreach{item : collectionPath}'"
        }
        val separator = raw.indexOf(':')
        val item = raw.substring(0, separator).trim()
        val path = raw.substring(separator + 1).trim()
        require(item.isNotEmpty() && path.isNotEmpty()) {
            "Malformed @foreach marker '$raw': both item variable and collection path are required"
        }
        return item to path
    }

    private fun evaluateNodes(nodes: List<BlockNode>, context: Map<String, Any?>): List<Any> {
        val result = mutableListOf<Any>()
        nodes.forEach { node ->
            when (node) {
                is BlockNode.Raw -> result.add(processRawElement(node.element, context))
                is BlockNode.Loop -> {
                    val collection = resolveCollectionPath(context, node.collectionPath)
                        ?: throw IllegalArgumentException(
                            "Template loop collection '${node.collectionPath}' was not found in the supplied data"
                        )
                    collection.forEach { item ->
                        val childContext = LinkedHashMap<String, Any?>(context)
                        childContext[node.itemVariable] = item
                        result.addAll(evaluateNodes(deepCopyNodes(node.body), childContext))
                    }
                }

                is BlockNode.Conditional -> {
                    val conditionValue = evaluateExpression(node.condition, context)
                    val branch = if (asBoolean(conditionValue)) node.thenBody else node.elseBody
                    result.addAll(evaluateNodes(deepCopyNodes(branch), context))
                }
            }
        }
        return result
    }

    private fun deepCopyNodes(nodes: List<BlockNode>): List<BlockNode> = nodes.map { node ->
        when (node) {
            is BlockNode.Raw -> {
                val unwrapped = node.element.unwrapDocxElement()
                val copied = if (unwrapped is P || unwrapped is Tbl) XmlUtils.deepCopy(unwrapped) else node.element
                BlockNode.Raw(copied)
            }

            is BlockNode.Loop -> BlockNode.Loop(node.itemVariable, node.collectionPath, deepCopyNodes(node.body))
            is BlockNode.Conditional -> BlockNode.Conditional(node.condition, deepCopyNodes(node.thenBody), deepCopyNodes(node.elseBody))
        }
    }

    private fun processRawElement(raw: Any, context: Map<String, Any?>): Any {
        val unwrapped = raw.unwrapDocxElement()
        return when (unwrapped) {
            is P -> {
                val xml = XmlUtils.marshaltoString(unwrapped, true, false, jc)
                if (hasMvelMarkers(xml)) renderParagraphXml(xml, context) else raw
            }

            is Tbl -> {
                processTable(unwrapped, context)
                unwrapped
            }

            else -> raw
        }
    }

    private fun processTable(table: Tbl, context: Map<String, Any?>) {
        val newContent = mutableListOf<Any>()
        table.content.toList().forEach { rawRow ->
            val row = rawRow.unwrapDocxElement() as? Tr
            if (row == null) {
                newContent += rawRow
                return@forEach
            }
            val rowLoop = findDirectRowLoop(row)
            if (rowLoop == null) {
                processRow(row, context)
                newContent += row
            } else {
                val (itemVariable, collectionPath, matchedText) = rowLoop
                val collection = resolveCollectionPath(context, collectionPath)
                    ?: throw IllegalArgumentException(
                        "Template loop collection '$collectionPath' was not found in the supplied data"
                    )
                collection.forEach { item ->
                    val rowCopy = XmlUtils.deepCopy(row)
                    removeRowLoopMarkers(rowCopy, matchedText)
                    val childContext = LinkedHashMap<String, Any?>(context)
                    childContext[itemVariable] = item
                    processRow(rowCopy, childContext)
                    newContent += rowCopy
                }
            }
        }
        table.content.clear()
        table.content.addAll(newContent)
    }

    private data class RowLoop(val itemVariable: String, val collectionPath: String, val matchedText: String)

    private fun findDirectRowLoop(row: Tr): RowLoop? {
        row.cells().forEach { cell ->
            cell.directParagraphs().forEach { paragraph ->
                val match = loopMarkerPattern.find(paragraph.text()) ?: return@forEach
                val (item, path) = parseLoopDefinition(match.groupValues[1])
                return RowLoop(item, path, match.value)
            }
        }
        return null
    }

    private fun removeRowLoopMarkers(row: Tr, matchedText: String) {
        row.cells().forEach { cell ->
            cell.directParagraphs().forEach { paragraph ->
                replaceLiteral(paragraph, matchedText)
                replaceMatches(paragraph, endMarkerPattern) { "" }
            }
        }
    }

    private fun replaceLiteral(paragraph: P, literal: String) {
        if (literal.isEmpty()) return
        replaceMatches(paragraph, Regex(Regex.escape(literal))) { "" }
    }

    private fun processRow(row: Tr, context: Map<String, Any?>) {
        row.cells().forEach { cell ->
            val nodes = parseContent(cell.content)
            val evaluated = evaluateNodes(nodes, context)
            cell.content.clear()
            cell.content.addAll(evaluated)
        }
    }

    private fun Tr.cells(): List<Tc> = content.getDocxElements()

    private fun Tc.directParagraphs(): List<P> = content.getDocxElements()

    // ------------------------- expression rendering -------------------------

    private fun hasMvelMarkers(xml: String): Boolean =
        xml.contains("\${") || Regex("""@(?:foreach|if|else|end)\s*\{""").containsMatchIn(xml)

    private fun renderParagraphXml(xml: String, context: Map<String, Any?>): P {
        val wrapped = wrapOutputExpressions(xml)
        val compiled = compiledTemplates.getOrPut(wrapped) { TemplateCompiler.compileTemplate(wrapped) }
        val enrichedContext = LinkedHashMap<String, Any?>(context)
        enrichedContext[ESCAPE_HELPER_NAME] = XmlEscapeHelper
        val renderedXml = try {
            TemplateRuntime.execute(compiled, enrichedContext, resolverFactory(enrichedContext, filler)).toString()
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to render template paragraph: ${e.message}", e)
        }
        val unmarshalled = try {
            XmlUtils.unmarshalString(renderedXml, jc)
        } catch (e: Exception) {
            throw IllegalArgumentException(
                "Failed to parse rendered template paragraph (ensure replacement values are literal text): ${e.message}",
                e
            )
        }
        return XmlUtils.unwrap(unmarshalled) as? P
            ?: throw IllegalArgumentException("Rendered template did not produce a paragraph")
    }

    private fun wrapOutputExpressions(xml: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < xml.length) {
            val start = xml.indexOf("\${", index)
            if (start == -1) {
                out.append(xml, index, xml.length)
                break
            }
            out.append(xml, index, start)
            val end = findExpressionEnd(xml, start + 2)
            if (end == -1) {
                out.append(xml, start, xml.length)
                break
            }
            val rawExpression = xml.substring(start + 2, end)
            val decodedExpression = decodeXmlEntities(rawExpression)
            out.append("\${").append(ESCAPE_HELPER_NAME).append(".escape(")
                .append(decodedExpression).append(")}")
            index = end + 1
        }
        return out.toString()
    }

    private fun findExpressionEnd(text: String, start: Int): Int {
        var quote: Char? = null
        var escaped = false
        var braceDepth = 0
        var index = start
        while (index < text.length) {
            val ch = text[index]
            if (quote != null) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == quote) {
                    quote = null
                }
            } else {
                when (ch) {
                    '\'', '"' -> quote = ch
                    '{' -> braceDepth++
                    '}' -> {
                        if (braceDepth == 0) return index
                        braceDepth--
                    }
                }
            }
            index++
        }
        return -1
    }

    private fun decodeXmlEntities(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun evaluateExpression(expression: String, context: Map<String, Any?>): Any? {
        return try {
            MVEL.eval(expression, LinkedHashMap<String, Any?>(context))
        } catch (e: Exception) {
            throw IllegalArgumentException("Failed to evaluate template expression '$expression': ${e.message}", e)
        }
    }

    private fun asBoolean(value: Any?): Boolean = when (value) {
        null -> false
        is Boolean -> value
        is Number -> value.toDouble() != 0.0
        is CharSequence -> value.isNotEmpty()
        is Collection<*> -> value.isNotEmpty()
        is Map<*, *> -> value.isNotEmpty()
        is Array<*> -> value.isNotEmpty()
        else -> true
    }

    private companion object {
        const val ESCAPE_HELPER_NAME = "__docxktmXmlEscape"
    }
}

/**
 * Escapes replacement values inserted into XML template strings. Escaping `$`
 * and `@` as XML character references prevents a literal value containing
 * `${...}` or `@foreach{...}` from being interpreted by a later template pass;
 * XML parsing decodes them back to the original literal characters.
 */
internal object XmlEscapeHelper {
    fun escape(value: Any?): String {
        val text = value?.toString() ?: ""
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
            .replace("$", "&#36;")
            .replace("@", "&#64;")
    }
}

/**
 * Resolver factory used by template evaluation. Missing or null variables resolve
 * to the configured filler string rather than failing or printing `null`.
 */
internal fun resolverFactory(dict: Map<String, Any?>, filler: String) = object : MapVariableResolverFactory(dict) {
    override fun isResolveable(name: String?) = true
    override fun getVariableResolver(name: String?): VariableResolver? {
        if (name == null || !dict.containsKey(name) || dict[name] == null) {
            return SimpleValueResolver(filler)
        }
        return super.getVariableResolver(name)
    }
}
