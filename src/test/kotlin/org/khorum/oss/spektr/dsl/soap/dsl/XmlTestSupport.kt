package org.khorum.oss.spektr.dsl.soap.dsl

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses XML with a namespace-aware parser that refuses DTDs and external entities.
 * CDATA sections are merged into the surrounding text, so values can be compared exactly.
 */
internal fun parseXml(xml: String): Document {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isCoalescing = true
        isExpandEntityReferences = false
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    return factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
}

/**
 * Renders the parsed document as a stable outline for comparison.
 *
 * Elements and attributes are compared by namespace URI and local name, so the prefix chosen and
 * where a namespace is declared don't matter. Attribute values and text are kept exactly as parsed.
 * Comments are dropped, and so is whitespace between elements, which is only formatting.
 */
internal fun canonicalXml(xml: String): String = buildString {
    appendElement(parseXml(xml).documentElement, 0)
}

private fun StringBuilder.appendElement(element: Element, depth: Int) {
    val pad = "  ".repeat(depth)
    append(pad).append(qualified(element.namespaceURI, element.localName))
    element.attributeList()
        .filter { it.namespaceURI != XMLConstants.XMLNS_ATTRIBUTE_NS_URI }
        .map { qualified(it.namespaceURI, it.localName) to it.nodeValue }
        .sortedBy { it.first }
        .forEach { (name, value) -> append(" @").append(name).append('=').append(quote(value)) }
    appendLine()

    val children = element.childList()
    val hasElementChildren = children.any { it.nodeType == Node.ELEMENT_NODE }
    children.forEach { child ->
        when (child.nodeType) {
            Node.ELEMENT_NODE -> appendElement(child as Element, depth + 1)
            Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                val text = child.nodeValue
                if (!(hasElementChildren && text.isBlank())) {
                    append(pad).append("  text=").append(quote(text)).appendLine()
                }
            }
        }
    }
}

private fun qualified(namespace: String?, localName: String): String =
    if (namespace.isNullOrEmpty()) localName else "{$namespace}$localName"

private fun quote(value: String): String = buildString {
    append('"')
    value.forEach { c ->
        when (c) {
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            else -> append(c)
        }
    }
    append('"')
}

private fun Element.attributeList(): List<Node> =
    (0 until attributes.length).map { attributes.item(it) }

private fun Element.childList(): List<Node> =
    (0 until childNodes.length).map { childNodes.item(it) }

/** Returns the text of the first element with this local name, after parsing. */
internal fun Document.textOf(localName: String): String =
    getElementsByTagNameNS("*", localName).item(0)?.textContent
        ?: error("No <$localName> element in the document")

/** Returns the first element with this local name. */
internal fun Document.elementNamed(localName: String): Element =
    getElementsByTagNameNS("*", localName).item(0) as? Element
        ?: error("No <$localName> element in the document")
