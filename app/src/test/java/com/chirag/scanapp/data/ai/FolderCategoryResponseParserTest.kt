package com.chirag.scanapp.data.ai

import com.chirag.scanapp.domain.model.FolderCategoryResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FolderCategoryResponseParserTest {

    @Test
    fun `parses a valid categorization response`() {
        val content = """
            {"folderLabel":"Bills","reason":"This is an electricity bill for October."}
        """.trimIndent()

        val result = FolderCategoryResponseParser.fromContent(content)

        assertEquals("Bills", result.folderLabel)
        assertEquals("This is an electricity bill for October.", result.reason)
    }

    @Test
    fun `accepts fenced json`() {
        val content = """
            \`\`\`json
            {"folderLabel":"Invoices","reason":"Vendor invoice for services rendered."}
            \`\`\`
        """.trimIndent()

        val result = FolderCategoryResponseParser.fromContent(content)

        assertEquals("Invoices", result.folderLabel)
    }

    @Test
    fun `accepts json surrounded by prose`() {
        val content = "Here is the categorization: {\"folderLabel\":\"Legal\",\"reason\":\"A contract agreement.\"} hope that helps"

        val result = FolderCategoryResponseParser.fromContent(content)

        assertEquals("Legal", result.folderLabel)
        assertEquals("A contract agreement.", result.reason)
    }

    @Test
    fun `rejects non-json`() {
        assertThrows(IllegalArgumentException::class.java) {
            FolderCategoryResponseParser.fromContent("no json here at all")
        }
    }
}
