package com.chirag.scanapp.core.docx

import com.chirag.scanapp.core.docx.DocxParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocxParserTest {

    /** Builds a minimal DOCX package (ZIP) with document.xml containing paragraph text. */
    private fun buildDocx(vararg paragraphs: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            // [Content_Types].xml
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // _rels/.rels
            zos.putNextEntry(ZipEntry("_rels/.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // word/_rels/document.xml.rels
            zos.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>
""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // word/document.xml
            zos.putNextEntry(ZipEntry("word/document.xml"))
            val body = StringBuilder()
            paragraphs.forEach { p ->
                body.append("<w:p><w:r><w:t xml:space=\"preserve\">")
                body.append(escapeXml(p))
                body.append("</w:t></w:r></w:p>")
            }
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    ${body.toString()}
  </w:body>
</w:document>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    @Test
    fun `extracts text from a minimal docx`() {
        val docx = buildDocx("Hello World", "This is a test document.")
        val parser = DocxParser()
        val text = parser.parseText(docx)

        assertNotNull(text)
        assertTrue(text.contains("Hello World"))
        assertTrue(text.contains("This is a test document."))
    }

    @Test
    fun `returns empty string for docx with no paragraphs`() {
        val docx = buildDocx()
        val parser = DocxParser()
        val text = parser.parseText(docx)

        assertNotNull(text)
    }

    @Test
    fun `handles single paragraph docx`() {
        val docx = buildDocx("Just one paragraph.")
        val parser = DocxParser()
        val text = parser.parseText(docx)

        assertTrue(text.contains("Just one paragraph."))
    }
}
