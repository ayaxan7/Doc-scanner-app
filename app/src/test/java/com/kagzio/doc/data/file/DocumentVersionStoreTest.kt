package com.kagzio.doc.data.file

import com.kagzio.doc.data.local.DocumentEntity
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DocumentVersionStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private fun document(page: File) = DocumentEntity(id = 4, title = "Scan", createdAt = 1,
        pageCount = 1, pagePaths = listOf(page.path), syncId = "stable-id", ownerUserId = "owner", driveFileId = "drive-id")

    @Test fun `snapshots preserve bytes and unchanged saves do not create duplicates`() {
        val store = DocumentVersionStore(temp.newFolder())
        val page = temp.newFile().apply { writeText("original") }
        val doc = document(page)
        val first = store.checkpoint(doc).single()
        assertEquals(1, store.checkpoint(doc).size)
        page.writeText("edited")
        val versions = store.checkpoint(doc)
        assertEquals(2, versions.size)
        assertEquals("original", File(first.document.pagePaths.single()).readText())
        assertEquals("edited", File(versions.first().document.pagePaths.single()).readText())
    }

    @Test fun `retention removes only oldest snapshot files and keeps ten`() {
        val store = DocumentVersionStore(temp.newFolder())
        val page = temp.newFile().apply { writeText("0") }
        val doc = document(page)
        val oldest = store.checkpoint(doc).single()
        for (index in 1..10) { page.writeText("$index"); store.checkpoint(doc) }
        val versions = store.list(doc)
        assertEquals(10, versions.size)
        assertFalse(File(oldest.document.pagePaths.single()).exists())
        assertEquals("10", page.readText())
        assertEquals("10", File(versions.first().document.pagePaths.single()).readText())
    }

    @Test fun `restoring oldest while pruning preserves snapshot and document identity`() {
        val store = DocumentVersionStore(temp.newFolder())
        val page = temp.newFile().apply { writeText("original") }
        val doc = document(page)
        val old = store.checkpoint(doc).single()
        for (index in 1..9) { page.writeText("$index"); store.checkpoint(doc) }
        page.writeText("unsaved current")
        val restored = store.restore(doc, old.id, temp.newFolder())
        assertEquals("original", File(restored.pagePaths.single()).readText())
        assertEquals(doc.id, restored.id)
        assertEquals(doc.syncId, restored.syncId)
        assertEquals(doc.driveFileId, restored.driveFileId)
        store.checkpoint(restored)
        assertEquals(10, store.list(doc).size)
        File(restored.pagePaths.single()).writeText("changed after restore")
        assertEquals("original", File(store.list(doc).first().document.pagePaths.single()).readText())
    }

    @Test fun `missing content does not destroy existing history`() {
        val store = DocumentVersionStore(temp.newFolder())
        val page = temp.newFile().apply { writeText("original") }
        val doc = document(page)
        store.checkpoint(doc)
        assertThrows(IllegalStateException::class.java) { store.checkpoint(doc.copy(pagePaths = listOf("/missing/page"))) }
        assertEquals(1, store.list(doc).size)
    }
}
