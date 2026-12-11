package org.khorum.oss.spektr.dsl.soap.dsl.body

import org.khorum.oss.spektr.dsl.soap.dsl.TransformXml
import org.khorum.oss.spektr.dsl.soap.dsl.content.SoapElementBuilder
import org.khorum.oss.spektr.dsl.soap.dsl.fault.SoapFaultCode
import org.khorum.oss.spektr.dsl.soap.dsl.fault.SoapFaultReason
import org.khorum.oss.spektr.dsl.soap.dsl.fault.SoapFaultScope

/**
 * Abstract base class for SOAP fault builders.
 *
 * Provides common functionality for both SOAP 1.1 and 1.2 fault structures. Subclasses implement
 * version-specific fault element serialization.
 *
 * SOAP 1.1 faults use: `faultcode`, `faultstring`, `faultactor`, `detail` SOAP 1.2 faults use:
 * `Code`, `Reason`, `Node`, `Role`, `Detail`
 *
 * Methods for the wrong SOAP version will throw [IllegalStateException].
 */
@Suppress("TooManyFunctions")
sealed class SoapFaultBuilder(
        override var prettyPrint: Boolean = false,
        override var indent: String = ""
) : SoapBodyContent, SoapFaultScope, TransformXml {
    /** Optional detail element containing application-specific error information. */
    protected var detail: SoapElementBuilder? = null

    /** Namespace prefixes declared on the envelope, passed on to the detail elements. */
    internal var inScopePrefixes: Set<String> = emptySet()

    /**
     * Configures the fault detail section.
     *
     * @param block Configuration block for adding detail elements.
     */
    override fun detail(block: SoapElementBuilder.() -> Unit) {
        detail = SoapElementBuilder(prettyPrint = prettyPrint).apply(block)
    }

    // SOAP 1.1 methods - throw on SOAP 1.2
    override fun faultCode(code: String): Unit = versionMismatch("faultCode", "1.1")
    override fun faultString(reason: String): Unit = versionMismatch("faultString", "1.1")
    override fun faultActor(actor: String): Unit = versionMismatch("faultActor", "1.1")

    // SOAP 1.2 methods - throw on SOAP 1.1
    override fun code(value: String): Unit = versionMismatch("code", "1.2")
    override fun code(block: SoapFaultCode.() -> Unit): Unit = versionMismatch("code", "1.2")
    override fun reason(block: SoapFaultReason.() -> Unit): Unit = versionMismatch("reason", "1.2")
    override fun node(node: String): Unit = versionMismatch("node", "1.2")
    override fun role(role: String): Unit = versionMismatch("role", "1.2")

    private fun versionMismatch(method: String, requiredVersion: String): Nothing =
            throw IllegalStateException("$method requires SOAP $requiredVersion")

    /**
     * Serializes this fault to the given StringBuilder.
     *
     * @receiver The StringBuilder to append to.
     * @param prefix The SOAP envelope prefix for namespaced elements.
     * @param depth The current nesting depth.
     */
    internal fun StringBuilder.addAsXml(prefix: String, depth: Int) {
        addIndent(depth)
        addTag("$prefix:Fault") {
            addIndentIfPrettyPrinted()
            addFaultContent(this, prefix, depth + 1)
            addIndent(depth)
        }
        addIndentIfPrettyPrinted()
    }

    /**
     * Serializes this fault to the given StringBuilder.
     *
     * @param sb The StringBuilder to append to.
     * @param depth The current nesting depth.
     * @param prefix The SOAP envelope prefix for namespaced elements.
     */
    override fun addAsXml(sb: StringBuilder, depth: Int, prefix: String?) {
        val prefix = requireNotNull(prefix) { "SOAP envelope prefix is required" }
        sb.addAsXml(prefix, depth)
    }

    /**
     * Serializes the version-specific fault content.
     *
     * @param sb The StringBuilder to append to.
     * @param prefix The SOAP envelope prefix.
     * @param depth The current nesting depth.
     */
    protected abstract fun addFaultContent(sb: StringBuilder, prefix: String, depth: Int)

    /**
     * Serializes the detail element if present.
     *
     * @receiver The StringBuilder to append to.
     * @param prefix The SOAP envelope prefix.
     * @param usePrefixedDetail If true, uses prefixed `Detail` (SOAP 1.2); otherwise `detail` (SOAP
     * 1.1).
     * @param depth The current nesting depth.
     */
    protected fun StringBuilder.addDetailElementIfPresent(
            prefix: String,
            usePrefixedDetail: Boolean,
            depth: Int
    ) {
        detail?.also { d ->
            val detailTag = if (usePrefixedDetail) "$prefix:Detail" else "detail"
            addIndent(depth)
            addTag(detailTag) {
                addIndentIfPrettyPrinted()
                d.inScopePrefixes = inScopePrefixes
                d.addChildContent(this, depth + 1)
                addIndent(depth)
            }
            addIndentIfPrettyPrinted()
        }
    }
}
