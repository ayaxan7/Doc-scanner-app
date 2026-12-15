package com.kagzio.doc.presentation.document

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.WorkbookFactory
import org.apache.poi.ss.usermodel.DataFormatter
import androidx.core.graphics.createBitmap

/** Only visible pages are rasterized, off the UI thread. */
@Composable
fun ReadOnlyPdfPages(path: String) {
    var error by remember(path) { mutableStateOf<String?>(null) }
    val count by produceState(0, path) {
        try { value = withContext(Dispatchers.IO) {
            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use {
                PdfRenderer(it).use { pdf -> pdf.pageCount }
            }
        } } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { error = "Unable to load the document preview. Please reopen the file." }
    }
    if (error != null) { Text(error!!, Modifier.padding(16.dp)); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(count) { index ->
            val bitmap by produceState<Bitmap?>(null, path, index) {
                try { value = withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use {
                        PdfRenderer(it).use { pdf ->
                            pdf.openPage(index).use { page ->
                                val width = 1000
                                createBitmap(width,
                                    (width.toFloat() * page.height / page.width).toInt()
                                        .coerceAtLeast(1)
                                ).also { image ->
                                    image.eraseColor(android.graphics.Color.WHITE)
                                    page.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                    }
                } } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { error = "Unable to render this page. Please reopen the file." }
            }
            Text("Page ${index + 1} of $count")
            bitmap?.let { Image(it.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxWidth().aspectRatio(it.width.toFloat() / it.height)) }
                ?: LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private data class SheetView(val name: String, val rows: List<List<String>>)

@Composable
fun SpreadsheetViewer(path: String) {
    var sheets by remember(path) { mutableStateOf<List<SheetView>>(emptyList()) }
    var error by remember(path) { mutableStateOf<String?>(null) }
    var selected by remember(path) { mutableIntStateOf(0) }
    LaunchedEffect(path) {
        try {
            sheets = withContext(Dispatchers.IO) {
                File(path).inputStream().use { input ->
                    WorkbookFactory.create(input).use { book ->
                        val formatter = DataFormatter()
                        formatter.setUseCachedValuesForFormulaCells(true)
                        require(book.numberOfSheets > 0) { "This workbook has no worksheets." }
                        (0 until book.numberOfSheets).map { index ->
                            val sheet = book.getSheetAt(index)
                            require(sheet.lastRowNum < 100000) { "This sheet is too large to preview" }
                            SheetView(sheet.sheetName, (0..sheet.lastRowNum).map { row ->
                                val cells = sheet.getRow(row)
                                (0 until (cells?.lastCellNum?.toInt() ?: 0).coerceAtLeast(0)).map { col ->
                                    formatter.formatCellValue(cells?.getCell(col))
                                }
                            })
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Could not open spreadsheet" }
        catch (e: LinkageError) { error = "The spreadsheet reader could not load this workbook." }
    }
    Column(Modifier.fillMaxSize()) {
        if (error != null) Text(error!!, Modifier.padding(16.dp))
        else if (sheets.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        else {
            ScrollableTabRow(selectedTabIndex = selected) {
                sheets.forEachIndexed { index, sheet -> Tab(selected == index, { selected = index }, text = { Text(sheet.name) }) }
            }
            val sheet = sheets[selected]
            val columns = sheet.rows.maxOfOrNull { it.size } ?: 0
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row {
                    Text("#", Modifier.width(56.dp).padding(8.dp))
                    repeat(columns) { Text(columnName(it), Modifier.width(160.dp).padding(8.dp)) }
                }
                LazyColumn {
                    items(sheet.rows.size) { index ->
                        Row {
                            Text("${index + 1}", Modifier.width(56.dp).padding(8.dp))
                            repeat(columns) { col -> Text(sheet.rows[index].getOrNull(col).orEmpty(), Modifier.width(160.dp).padding(8.dp)) }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

private fun columnName(index: Int): String {
    var value = index + 1
    var label = ""
    while (value > 0) { value--; label = ('A' + value % 26) + label; value /= 26 }
    return label
}
