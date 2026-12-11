package org.khorum.oss.spektr.dsl.soap.dsl

/** Namespace URI bound to the `xsi` prefix for `xsi:nil`. */
internal const val XSI_NAMESPACE = "http://www.w3.org/2001/XMLSchema-instance"

/**
 * Escapes special XML characters in text content.
 *
 * Converts the following characters to their XML entity equivalents:
 * - `&` → `&amp;`
 * - `<` → `&lt;`
 * - `>` → `&gt;`
 * - carriage return → `&#13;` (a parser would otherwise turn it into a line feed)
 *
 * @param text The text to escape.
 * @return The escaped text safe for use in XML content.
 */
internal fun escapeXml(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\r", "&#13;")

/**
 * Escapes special XML characters in attribute values.
 *
 * Includes all escapes from [escapeXml] plus:
 * - `"` → `&quot;`
 * - `'` → `&apos;`
 * - tab → `&#9;` and line feed → `&#10;` (a parser would otherwise turn them into spaces)
 *
 * @param text The attribute value to escape.
 * @return The escaped text safe for use in XML attribute values.
 */
internal fun escapeXmlAttr(text: String): String = escapeXml(text)
    .replace("\"", "&quot;")
    .replace("'", "&apos;")
    .replace("\t", "&#9;")
    .replace("\n", "&#10;")

/**
 * Writes [value] as one or more CDATA sections.
 *
 * A CDATA section ends at the first `]]>`, so each `]]>` in the value is split across two
 * sections (`]]` closes one, `>` opens the next). A parser reads the value back unchanged.
 *
 * @param value The text to wrap.
 * @return The value as CDATA markup.
 */
internal fun cdataSection(value: String): String =
    "<![CDATA[" + value.replace("]]>", "]]]]><![CDATA[>") + "]]>"

/**
 * Checks that [name] is a valid XML qualified name: either a local name or `prefix:localName`,
 * where each part is an XML 1.0 NCName (no spaces, no markup characters, at most one colon).
 *
 * @param name The element or attribute name to check.
 * @param kind What the name is for, used in the error message.
 * @return The name, unchanged.
 * @throws IllegalArgumentException if the name is not a valid qualified name.
 */
internal fun requireQName(name: String, kind: String): String {
    val parts = name.split(':')
    require(parts.size <= 2 && parts.all(::isNcName)) {
        "Invalid XML $kind name '$name': use a name or prefix:name made of XML name characters"
    }
    return name
}

/**
 * Checks that [name] is a valid XML NCName (a name with no colon), such as a namespace prefix.
 *
 * @param name The name to check.
 * @param kind What the name is for, used in the error message.
 * @return The name, unchanged.
 * @throws IllegalArgumentException if the name is not a valid NCName.
 */
internal fun requireNcName(name: String, kind: String): String {
    require(isNcName(name)) {
        "Invalid XML $kind '$name': use XML name characters with no colon"
    }
    return name
}

/** Returns true if [name] is a non-empty XML 1.0 NCName. */
internal fun isNcName(name: String): Boolean {
    if (name.isEmpty()) return false
    val codePoints = name.codePoints().toArray()
    return isNameStartChar(codePoints.first()) && codePoints.drop(1).all(::isNameChar)
}

// Code point ranges copied from the XML 1.0 (Fifth Edition) NameStartChar and NameChar productions.
@Suppress("MagicNumber")
private val NAME_START_RANGES: List<IntRange> = listOf(
    'A'.code..'Z'.code,
    '_'.code..'_'.code,
    'a'.code..'z'.code,
    0xC0..0xD6,
    0xD8..0xF6,
    0xF8..0x2FF,
    0x370..0x37D,
    0x37F..0x1FFF,
    0x200C..0x200D,
    0x2070..0x218F,
    0x2C00..0x2FEF,
    0x3001..0xD7FF,
    0xF900..0xFDCF,
    0xFDF0..0xFFFD,
    0x10000..0xEFFFF,
)

@Suppress("MagicNumber")
private val EXTRA_NAME_RANGES: List<IntRange> = listOf(
    '-'.code..'-'.code,
    '.'.code..'.'.code,
    '0'.code..'9'.code,
    0xB7..0xB7,
    0x300..0x36F,
    0x203F..0x2040,
)

private fun isNameStartChar(codePoint: Int): Boolean = NAME_START_RANGES.any { codePoint in it }

private fun isNameChar(codePoint: Int): Boolean =
    isNameStartChar(codePoint) || EXTRA_NAME_RANGES.any { codePoint in it }
