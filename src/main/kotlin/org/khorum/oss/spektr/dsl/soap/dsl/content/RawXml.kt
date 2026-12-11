package org.khorum.oss.spektr.dsl.soap.dsl.content

import org.khorum.oss.spektr.dsl.soap.dsl.TransformXml

/**
 * Markup written exactly as given, with no escaping or checks.
 *
 * Use it only for trusted, pre-built XML. Never put request data or other untrusted values in it:
 * those belong in element content, [CData] or attributes, which are escaped.
 *
 * @property value The markup to write.
 */
class RawXml(val value: String) : TransformXml {
    override var prettyPrint: Boolean = false
    override var indent: String = ""

    override fun addAsXml(sb: StringBuilder, depth: Int, prefix: String?) {
        sb.apply {
            addIndentIfPrettyPrinted()
            append(value)
            addIndentIfPrettyPrinted()
            addIndent(depth)
        }
    }
}
