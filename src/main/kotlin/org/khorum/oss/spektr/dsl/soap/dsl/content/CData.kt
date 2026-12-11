package org.khorum.oss.spektr.dsl.soap.dsl.content

import org.khorum.oss.spektr.dsl.soap.dsl.TransformXml
import org.khorum.oss.spektr.dsl.soap.dsl.cdataSection

/**
 * Text written as a CDATA section.
 *
 * The value may contain anything, including `]]>`: each `]]>` is split across two sections, so a
 * parser reads the value back unchanged and it can never end the section early.
 *
 * @property value The text to wrap.
 */
class CData(val value: String) : TransformXml {
    override var prettyPrint: Boolean = false
    override var indent: String = ""

    override fun addAsXml(sb: StringBuilder, depth: Int, prefix: String?) {
        sb.append(cdataSection(value))
    }
}
