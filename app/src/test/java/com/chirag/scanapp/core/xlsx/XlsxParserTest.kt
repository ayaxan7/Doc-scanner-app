package com.chirag.scanapp.core.xlsx

import com.chirag.scanapp.core.xlsx.XlsxParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class XlsxParserTest {

    /** Builds a minimal XLSX package (ZIP) with a single worksheet. */
    private fun buildXlsx(
        sheetName: String = "Sheet1",
        sharedStrings: List<String> = emptyList(),
        rows: List<List<String>> = emptyList(),
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            // [Content_Types].xml
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  ${if (sharedStrings.isNotEmpty()) """<Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>""" else ""}
</Types>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // _rels/.rels
            zos.putNextEntry(ZipEntry("_rels/.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // xl/_rels/workbook.xml.rels
            zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // xl/workbook.xml
            zos.putNextEntry(ZipEntry("xl/workbook.xml"))
            zos.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheets>
    <sheet name="$sheetName" sheetId="1" r:id="rId1" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/>
  </sheets>
</workbook>""".toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // xl/sharedStrings.xml (optional)
            if (sharedStrings.isNotEmpty()) {
                zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
                val ss = StringBuilder()
                ss.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                ss.append("<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"${sharedStrings.size}\">")
                sharedStrings.forEach { s ->
                    ss.append("<si><t>")
                    ss.append(escapeXml(s))
                    ss.append("</t></si>")
                }
                ss.append("</sst>")
                zos.write(ss.toString().toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            // xl/worksheets/sheet1.xml
            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>""")
            rows.forEachIndexed { rowIdx, row ->
                sheetXml.append("<row r=\"${rowIdx + 1}\">")
                row.forEachIndexed { colIdx, cell ->
                    val col = columnRef(colIdx + 1)
                    val ref = "$col${rowIdx + 1}"
                    // Use shared string index if the cell value is in sharedStrings
                    val ssi = sharedStrings.indexOf(cell)
                    if (ssi >= 0) {
                        sheetXml.append("<c r=\"$ref\" t=\"s\"><v>$ssi</v></c>")
                    } else {
                        sheetXml.append("<c r=\"$ref\"><v>$cell</v></c>")
                    }
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("""  </sheetData>
</worksheet>""")
            zos.write(sheetXml.toString().toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun columnRef(oneBasedCol: Int): String {
        var col = oneBasedCol
        val sb = StringBuilder()
        while (col > 0) {
            col--
            sb.insert(0, ('A'.code + col % 26).toChar())
            col /= 26
        }
        return sb.toString()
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
    fun `parses a minimal xlsx with header and data rows`() {
        val xlsx = buildXlsx(
            sheetName = "Sales",
            rows = listOf(
                listOf("Product", "Qty", "Price"),
                listOf("Widget", "5", "10.00"),
                listOf("Gadget", "3", "15.50"),
            ),
        )
        val doc = XlsxParser().parse(xlsx)

        assertNotNull(doc)
        assertEquals("Sales", doc.sheetName)
        assertEquals(listOf("Product", "Qty", "Price"), doc.headers)
        assertEquals(
            listOf(listOf("Widget", "5", "10.00"), listOf("Gadget", "3", "15.50")),
            doc.rows,
        )
        assertEquals(3, doc.columnCount)
    }

    @Test
    fun `resolves shared strings`() {
        val xlsx = buildXlsx(
            sharedStrings = listOf("Apple", "Banana", "Cherry"),
            rows = listOf(
                listOf("Fruit"),
                listOf("Apple"),
                listOf("Banana"),
            ),
        )
        val doc = XlsxParser().parse(xlsx)

        assertEquals(listOf("Fruit"), doc.headers)
        assertEquals(listOf(listOf("Apple"), listOf("Banana")), doc.rows)
    }

    @Test
    fun `handles empty xlsx gracefully`() {
        val xlsx = buildXlsx(sheetName = "Empty", rows = emptyList())
        val doc = XlsxParser().parse(xlsx)

        assertEquals("Empty", doc.sheetName)
        assertEquals(emptyList<String>(), doc.headers)
        assertEquals(emptyList<List<String>>(), doc.rows)
        assertEquals(0, doc.columnCount)
    }

    @Test
    fun `normalizes ragged rows to uniform width`() {
        val xlsx = buildXlsx(
            rows = listOf(
                listOf("A", "B", "C"),
                listOf("1", "2"),
                listOf("x"),
            ),
        )
        val doc = XlsxParser().parse(xlsx)

        assertEquals(listOf("A", "B", "C"), doc.headers)
        assertEquals(listOf("1", "2", ""), doc.rows[0])
        assertEquals(listOf("x", "", ""), doc.rows.last())
        assertEquals(3, doc.columnCount)
    }
}
