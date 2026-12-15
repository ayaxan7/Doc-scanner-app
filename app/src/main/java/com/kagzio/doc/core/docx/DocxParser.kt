package com.kagzio.doc.core.docx

import javax.inject.Inject
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Read-only text extraction, including tables and text boxes, without POI. */
class DocxParser @Inject constructor() {
    fun parseText(bytes: ByteArray): String {
        val parts = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "word/document.xml" || Regex("word/(header|footer)[0-9]+\\.xml").matches(name)) {
                    val buffer = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var count = zip.read(chunk)
                    while (count > 0) {
                        require(buffer.size() + count <= 8 * 1024 * 1024) { "Word document is too large" }
                        buffer.write(chunk, 0, count)
                        count = zip.read(chunk)
                    }
                    require(parts.size < 32) { "Too many Word document sections" }
                    val factory = DocumentBuilderFactory.newInstance()
                    factory.isNamespaceAware = true
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
                    factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                    val root = factory.newDocumentBuilder().parse(ByteArrayInputStream(buffer.toByteArray()))
                    val text = StringBuilder()
                    fun visit(node: org.w3c.dom.Node) {
                        when (node.localName) {
                            "t" -> { text.append(node.textContent); return }
                            "tab" -> text.append('\t')
                            "br", "cr" -> text.append('\n')
                        }
                        for (i in 0 until node.childNodes.length) visit(node.childNodes.item(i))
                        if (node.localName == "p") text.append('\n')
                    }
                    visit(root)
                    parts[name] = text.toString().trim()
                }
                entry = zip.nextEntry
            }
        }
        require(parts.containsKey("word/document.xml")) { "Cannot read this file as DOCX. Export Google Docs as Word (.docx) first." }
        return parts.entries.sortedBy { if (it.key == "word/document.xml") "" else it.key }.joinToString("\n\n") { it.value }
    }
}
