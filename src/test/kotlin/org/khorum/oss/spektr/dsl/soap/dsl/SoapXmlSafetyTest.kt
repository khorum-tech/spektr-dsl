package org.khorum.oss.spektr.dsl.soap.dsl

import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Round-trip tests: build an envelope from awkward values, parse the output with a
 * namespace-aware parser, and check the original values come back unchanged.
 */
class SoapXmlSafetyTest {
    private val xsiNamespace = "http://www.w3.org/2001/XMLSchema-instance"
    private val tricky = "a ]]> b <c> & \"d\" 'e'\n\tf\r\ng"

    private fun build(prettyPrint: Boolean = false, block: SoapEnvelopeBuilder.() -> Unit): String =
        soapEnvelope(block).apply {
            this.prettyPrint = prettyPrint
            if (prettyPrint) indent = "  "
        }.toString()

    @Nested
    inner class Values {
        @Test
        fun `cData keeps any value intact`() {
            listOf("]]>", "x]]>y", "]]>]]>", "]]]]>", "<![CDATA[nested]]>", "plain").forEach { value ->
                val xml = build { body { element("note") { cData(value) } } }

                assertEquals(value, parseXml(xml).textOf("note"))
            }
        }

        @Test
        fun `cData keeps the full tricky value`() {
            val xml = build(prettyPrint = true) { body { element("note") { cData("x ]]> <y/> & z") } } }

            assertEquals("x ]]> <y/> & z", parseXml(xml).textOf("note"))
        }

        @Test
        fun `element text round trips exactly`() {
            val xml = build { body { element("note") { content = tricky } } }

            assertEquals(tricky, parseXml(xml).textOf("note"))
        }

        @Test
        fun `attribute values round trip exactly`() {
            val xml = build {
                body {
                    element("note") {
                        attribute("a", tricky)
                        content = "x"
                    }
                }
            }

            assertEquals(tricky, parseXml(xml).elementNamed("note").getAttribute("a"))
        }

        @Test
        fun `attributes on an empty element and a list are escaped`() {
            val xml = build {
                body {
                    element("empty") { attribute("a", "\"<>&") }
                    list("items") { attribute("count", "\"1\"") }
                    list("filled") {
                        attribute("count", "<2>")
                        element("item") { content = "x" }
                    }
                }
            }
            val doc = parseXml(xml)

            assertEquals("\"<>&", doc.elementNamed("empty").getAttribute("a"))
            assertEquals("\"1\"", doc.elementNamed("items").getAttribute("count"))
            assertEquals("<2>", doc.elementNamed("filled").getAttribute("count"))
        }

        @Test
        fun `rawXml is written as given`() {
            val xml = build { body { element("wrapper") { rawXml("<inner a=\"1\">text</inner>") } } }
            val inner = parseXml(xml).elementNamed("inner")

            assertEquals("1", inner.getAttribute("a"))
            assertEquals("text", inner.textContent)
        }
    }

    @Nested
    inner class NamespacesAndLang {
        @Test
        fun `namespace URIs are escaped`() {
            val uri = "urn:x?a=1&b=\"2\"<3>"
            val xml = build {
                namespaces { ns("xmlns:ns", uri) }
                body { element("ns", "item") { content = "x" } }
            }

            assertEquals(uri, parseXml(xml).elementNamed("item").namespaceURI)
        }

        @Test
        fun `schemasLocation is escaped`() {
            val location = "urn:soap?x=\"1\"&y=<2>"
            val xml = build {
                schemasLocation = location
                body { element("item") { content = "x" } }
            }

            assertEquals(location, parseXml(xml).documentElement.namespaceURI)
        }

        @Test
        fun `fault lang cannot add attributes`() {
            val injectedLang = "en\" injected=\"yes"
            val xml = build {
                version = SoapVersion.V1_2
                fault {
                    code("env:Receiver")
                    reason {
                        text = "Broken"
                        lang = injectedLang
                    }
                }
            }
            val text = parseXml(xml).elementNamed("Text")

            assertEquals(injectedLang, text.getAttributeNS("http://www.w3.org/XML/1998/namespace", "lang"))
            assertFalse(text.hasAttribute("injected"))
        }
    }

    @Nested
    inner class Names {
        @Test
        fun `invalid element names are rejected`() {
            listOf("bad name", "a>b", "1abc", "a:b:c", ":a", "a:", "", "x=\"1\"", "a/b").forEach { name ->
                assertFailsWith<IllegalArgumentException> {
                    soapEnvelope { body { element(name) { content = "x" } } }
                }
            }
        }

        @Test
        fun `invalid attribute names are rejected`() {
            listOf("bad name", "a=\"b\"", "a>", "1a", "").forEach { name ->
                assertFailsWith<IllegalArgumentException> {
                    soapEnvelope { body { element("e") { attribute(name, "v") } } }
                }
                assertFailsWith<IllegalArgumentException> {
                    soapEnvelope { body { element("e") { attributes(name to "v") } } }
                }
            }
        }

        @Test
        fun `invalid list names are rejected`() {
            assertFailsWith<IllegalArgumentException> {
                soapEnvelope { body { list("bad list") {} } }
            }
        }

        @Test
        fun `invalid envelope prefixes are rejected`() {
            listOf("bad prefix", "a:b", "env\"", "1env", "").forEach { prefix ->
                assertFailsWith<IllegalArgumentException> {
                    soapEnvelope { envelopePrefix = prefix }
                }
            }
        }

        @Test
        fun `invalid namespace attribute names are rejected`() {
            assertFailsWith<IllegalArgumentException> {
                soapEnvelope { namespaces { ns("xmlns:ns x=\"y\"", "urn:x") } }
            }
        }

        @Test
        fun `valid names are accepted`() {
            val xml = build {
                envelopePrefix = "SOAP-ENV"
                namespaces { ns("xmlns:geo.v2", "urn:geo") }
                body {
                    element("geo.v2", "Location_1") {
                        attribute("data-id", "1")
                        element("café") { content = "ok" }
                    }
                }
            }

            assertEquals("ok", parseXml(xml).textOf("café"))
        }
    }

    @Nested
    inner class Nillable {
        @Test
        fun `nil element parses when the envelope does not declare xsi`() {
            val xml = build { body { element("item") { nillable("score") {} } } }
            val score = parseXml(xml).elementNamed("score")

            assertEquals("true", score.getAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `nil element keeps caller attributes`() {
            val xml = build {
                body {
                    element("item") {
                        nillable("score") { attribute("unit", "pts\"") }
                    }
                }
            }
            val score = parseXml(xml).elementNamed("score")

            assertEquals("pts\"", score.getAttribute("unit"))
            assertEquals("true", score.getAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `nil element reuses xsi declared on the envelope`() {
            val xml = build {
                namespaces { ns("xmlns:xsi", xsiNamespace) }
                body { element("item") { nillable("score") {} } }
            }

            assertEquals(1, Regex("xmlns:xsi=").findAll(xml).count())
            assertEquals("true", parseXml(xml).elementNamed("score").getAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `nil element reuses xsi declared on an ancestor element`() {
            val xml = build {
                body {
                    element("item") {
                        attribute("xmlns:xsi", xsiNamespace)
                        list("values") { nillable("score") {} }
                    }
                }
            }

            assertEquals(1, Regex("xmlns:xsi=").findAll(xml).count())
            assertEquals("true", parseXml(xml).elementNamed("score").getAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `nil element inside a fault detail parses`() {
            val xml = build {
                version = SoapVersion.V1_1
                fault {
                    faultCode("soapenv:Server")
                    faultString("Broken")
                    detail { nillable("reason") {} }
                }
            }

            assertEquals("true", parseXml(xml).elementNamed("reason").getAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `nil element inside the header parses`() {
            val xml = build {
                header { nillable("token") {} }
                body { element("item") { content = "x" } }
            }

            assertTrue(parseXml(xml).elementNamed("token").hasAttributeNS(xsiNamespace, "nil"))
        }

        @Test
        fun `caller xsi nil attribute is not duplicated`() {
            val xml = build {
                namespaces { ns("xmlns:xsi", xsiNamespace) }
                body { nillable("score") { attribute("xsi:nil", "1") } }
            }

            assertEquals("1", parseXml(xml).elementNamed("score").getAttributeNS(xsiNamespace, "nil"))
        }
    }
}
