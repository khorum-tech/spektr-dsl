package org.khorum.oss.spektr.dsl.soap.dsl.content

import org.khorum.oss.spektr.dsl.soap.dsl.TransformXml
import org.khorum.oss.spektr.dsl.soap.dsl.SoapDslMarker
import org.khorum.oss.spektr.dsl.soap.dsl.escapeXmlAttr
import org.khorum.oss.spektr.dsl.soap.dsl.requireQName

/**
 * Abstract base class for SOAP elements that can contain child elements.
 *
 * Provides common functionality for managing attributes, child elements, CDATA sections,
 * and raw XML content. This class is extended by [SoapElementBuilder], [SoapListBuilder],
 * [SoapHeaderBuilder][org.khorum.oss.spektr.dsl.soap.dsl.SoapHeaderBuilder], and
 * [SoapBodyBuilder][org.khorum.oss.spektr.dsl.soap.dsl.body.SoapBodyBuilder].
 */
@Suppress("TooManyFunctions")
abstract class SoapElementHolder(
    override var prettyPrint: Boolean = false,
    override var indent: String = ""
) : TransformXml {
    /** Attributes to be rendered on this element. */
    protected val attributes: MutableMap<String, String> = mutableMapOf()

    /** Ordered list of child elements and lists. */
    protected val children: MutableList<SoapChild> = mutableListOf()

    /** CDATA content to wrap in `<![CDATA[...]]>`. Mutually exclusive with [rawXml] and text content. */
    var cData: CData? = null

    /**
     * Raw XML string to include without escaping. Mutually exclusive with [cData] and text content.
     * Only for trusted markup: see [RawXml].
     */
    var rawXml: RawXml? = null

    /**
     * Namespace prefixes declared on an ancestor element or the envelope. Set while serializing,
     * so a nillable element knows whether it has to declare `xsi` itself.
     */
    internal var inScopePrefixes: Set<String> = emptySet()

    /**
     * Sets the content to a CDATA section. Safe for any text, including `]]>`.
     *
     * @param data The text to wrap.
     */
    fun cData(data: String) {
        cData = CData(data)
    }

    /**
     * Sets the content to markup written exactly as given, with no escaping.
     *
     * Only for trusted, pre-built XML. Never pass request data or other untrusted values here;
     * use element content, [cData] or attributes for those.
     *
     * @param data The markup to write.
     */
    fun rawXml(data: String) {
        rawXml = RawXml(data)
    }

    /** Prefixes in scope for this element's children: the inherited ones plus its own `xmlns:` attributes. */
    internal fun prefixesInScope(): Set<String> =
        inScopePrefixes + attributes.keys
            .filter { it.startsWith(XMLNS_PREFIX) }
            .map { it.removePrefix(XMLNS_PREFIX) }

    /**
     * Writes this element's attributes, each value escaped.
     *
     * @receiver The StringBuilder to append to.
     */
    internal fun StringBuilder.appendAttributes() {
        attributes.forEach { (name, value) -> append(" $name=\"${escapeXmlAttr(value)}\"") }
    }

    /**
     * Serializes all child elements in insertion order.
     *
     * @param sb The StringBuilder to append to.
     * @param depth The current nesting depth.
     */
    internal fun addChildContent(sb: StringBuilder, depth: Int) {
        val scope = prefixesInScope()
        for (child in children) {
            when (child) {
                is SoapElementBuilder -> {
                    child.inScopePrefixes = scope
                    child.addContent(sb, depth)
                }
                is SoapListBuilder -> {
                    child.inScopePrefixes = scope
                    child.addAsXml(sb, depth)
                }
            }
        }
    }

    /**
     * Adds a child element with the given name.
     *
     * @param name The element tag name (may include namespace prefix).
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun element(name: String, block: SoapElementBuilder.() -> Unit) {
        children.add(SoapElementBuilder(name, prettyPrint = prettyPrint).apply(block))
    }

    /**
     * Adds a child element with a namespace prefix.
     *
     * @param namespace The namespace prefix.
     * @param name The element local name.
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun element(
        namespace: String,
        name: String,
        block: SoapElementBuilder.() -> Unit
    ) = element("$namespace:$name", block)

    /**
     * Adds a single attribute to this element.
     *
     * @param name The attribute name (may include namespace prefix).
     * @param value The attribute value (will be converted to string and escaped).
     * @throws IllegalArgumentException if [name] is not a valid XML name.
     */
    fun attribute(name: String, value: Any) {
        attributes[requireQName(name, "attribute")] = value.toString()
    }

    /**
     * Adds a namespaced attribute to this element.
     *
     * @param namespace The namespace prefix.
     * @param name The attribute local name.
     * @param value The attribute value.
     */
    fun attribute(namespace: String, name: String, value: String) = attribute(
        "$namespace:$name", value
    )

    /**
     * Adds multiple attributes to this element.
     *
     * @param pairs Vararg of name-value pairs.
     * @throws IllegalArgumentException if a name is not a valid XML name.
     */
    fun attributes(vararg pairs: Pair<String, String>) {
        pairs.forEach { (name, value) -> attribute(name, value) }
    }

    /**
     * Adds an optional child element that is omitted if it has no content.
     *
     * @param name The element tag name.
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun optional(name: String, block: SoapElementBuilder.() -> Unit) {
        children.add(SoapElementBuilder(name, optional = true, prettyPrint = prettyPrint).apply(block))
    }

    /**
     * Adds an optional namespaced child element.
     *
     * @param namespace The namespace prefix.
     * @param name The element local name.
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun optional(namespace: String, name: String, block: SoapElementBuilder.() -> Unit) =
        optional("$namespace:$name", block)

    /**
     * Adds a nillable child element that renders as `xsi:nil="true"` when empty.
     *
     * @param name The element tag name.
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun nillable(name: String, block: SoapElementBuilder.() -> Unit) {
        children.add(SoapElementBuilder(name, nillable = true, prettyPrint = prettyPrint).apply(block))
    }

    /**
     * Adds a nillable namespaced child element.
     *
     * @param namespace The namespace prefix.
     * @param name The element local name.
     * @param block Configuration block for the element.
     */
    @SoapDslMarker
    fun nillable(namespace: String, name: String, block: SoapElementBuilder.() -> Unit) =
        nillable("$namespace:$name", block)

    /**
     * Adds a list container element for repeating child elements.
     *
     * @param name The list element tag name.
     * @param block Configuration block for adding list items.
     */
    @SoapDslMarker
    fun list(name: String, block: SoapListBuilder.() -> Unit) {
        children.add(SoapListBuilder(name, prettyPrint = prettyPrint, indent = indent).apply(block))
    }

    /**
     * Adds a namespaced list container element.
     *
     * @param namespace The namespace prefix.
     * @param name The list element local name.
     * @param block Configuration block for adding list items.
     */
    @SoapDslMarker
    fun list(namespace: String, name: String, block: SoapListBuilder.() -> Unit) {
        children.add(SoapListBuilder("$namespace:$name", prettyPrint = prettyPrint, indent = indent).apply(block))
    }

    private companion object {
        const val XMLNS_PREFIX = "xmlns:"
    }
}
