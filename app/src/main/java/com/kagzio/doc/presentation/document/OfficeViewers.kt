package com.kagzio.doc.presentation.document

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.WorkbookFactory
import java.io.File

/** Only visible pages are rasterized, off the UI thread, with a 30-page in-memory LRU cache. */
@Composable
fun ReadOnlyPdfPages(path: String) {
    var error by remember(path) { mutableStateOf<String?>(null) }
    val pageCache = remember(path) { android.util.LruCache<Int, Bitmap>(30) }
    val renderMutex = remember(path) { kotlinx.coroutines.sync.Mutex() }
    val count by produceState(0, path) {
        try {
            value = withContext(Dispatchers.IO) {
                ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use {
                    PdfRenderer(it).use { pdf -> pdf.pageCount }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "Unable to load the document preview. Please reopen the file."
        }
    }
    if (error != null) {
        Text(error!!, Modifier.padding(16.dp)); return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(count, key = { it }) { index ->
            val cached = pageCache.get(index)
            val bitmap by produceState<Bitmap?>(cached, path, index) {
                if (value != null) return@produceState
                try {
                    val rendered = withContext(Dispatchers.IO) {
                        renderMutex.lock()
                        try {
                            pageCache.get(index)?.let { return@withContext it }
                            ParcelFileDescriptor.open(
                                File(path),
                                ParcelFileDescriptor.MODE_READ_ONLY
                            ).use { pfd ->
                                PdfRenderer(pfd).use { pdf ->
                                    pdf.openPage(index).use { page ->
                                        val width = 900
                                        createBitmap(
                                            width,
                                            (width.toFloat() * page.height / page.width).toInt()
                                                .coerceAtLeast(1),
                                        ).also { image ->
                                            image.eraseColor(android.graphics.Color.WHITE)
                                            page.render(
                                                image,
                                                null,
                                                null,
                                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                            )
                                        }
                                    }
                                }
                            }.also { pageCache.put(index, it) }
                        } finally {
                            renderMutex.unlock()
                        }
                    }
                    value = rendered
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "Unable to render this page. Please reopen the file."
                }
            }
            Text("Page ${index + 1} of $count")
            bitmap?.let {
                Image(
                    it.asImageBitmap(),
                    "Page ${index + 1}",
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(it.width.toFloat() / it.height)
                )
            }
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
    var zoom by remember(path) { mutableStateOf(1f) }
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
                                (0 until (cells?.lastCellNum?.toInt()
                                    ?: 0).coerceAtLeast(0)).map { col ->
                                    formatter.formatCellValue(cells?.getCell(col))
                                }
                            })
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not open spreadsheet"
        } catch (e: LinkageError) {
            error = "The spreadsheet reader could not load this workbook."
            e.printStackTrace()
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (error != null) Text(error!!, Modifier.padding(16.dp))
        else if (sheets.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        else {
            ScrollableTabRow(selectedTabIndex = selected) {
                sheets.forEachIndexed { index, sheet ->
                    Tab(
                        selected == index,
                        { selected = index },
                        text = { Text(sheet.name) })
                }
            }
            val sheet = sheets[selected]
            val columns = sheet.rows.maxOfOrNull { it.size } ?: 0
            val density = LocalDensity.current
            Box(Modifier.fillMaxWidth().weight(1f).fillMaxHeight()) {
            CompositionLocalProvider(LocalDensity provides Density(density.density * zoom, density.fontScale)) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(path, selected) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) {
                                    val factor = event.calculateZoom()
                                    if (factor.isFinite()) zoom = (zoom * factor).coerceIn(0.6f, 2.5f)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                    .horizontalScroll(rememberScrollState())
            ) {
                Column(Modifier.fillMaxHeight()) {
                Row {
                    Text("#", Modifier.width(56.dp).border(1.dp, Color(0xFFD5D9E2)).padding(8.dp))
                    repeat(columns) { Text(columnName(it), Modifier.width(160.dp).border(1.dp, Color(0xFFD5D9E2)).padding(8.dp)) }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(sheet.rows.size) { index ->
                        Row {
                            Text("${index + 1}", Modifier
                                .width(56.dp)
                                .padding(8.dp))
                            repeat(columns) { col ->
                                Text(
                                    sheet.rows[index].getOrNull(col).orEmpty(),
                                    Modifier.width(160.dp).border(1.dp, Color(0xFFD5D9E2)).padding(8.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 16.dp)
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFFCBD2DE), RoundedCornerShape(10.dp))
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("−", Modifier.clickable { zoom = (zoom - 0.1f).coerceAtLeast(0.6f) }.padding(horizontal = 14.dp, vertical = 8.dp))
                Text("${(zoom * 100).toInt()}%", Modifier.border(1.dp, Color(0xFFE0E4EB), RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 8.dp))
                Text("+", Modifier.clickable { zoom = (zoom + 0.1f).coerceAtMost(2.5f) }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            }
            }
        }
    }
private fun columnName(index: Int): String {
    var value = index + 1
    var label = ""
    while (value > 0) {
        value--; label = ('A' + value % 26) + label; value /= 26
    }
    return label
}

@Composable
fun ReadOnlyWordHtml(path: String) {
    val html by produceState<String?>(null, path) {
        value = withContext(Dispatchers.IO) {
            try {
                File(path).readText()
            } catch (_: Exception) {
                "<p>Unable to load Word preview. Please reopen the file.</p>"
            }
        }
    }
    if (html == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth()); return
    }
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            android.webkit.WebView(context).apply {
                // Keep swipes inside the embedded document instead of letting the
                // surrounding summary scroll container intercept the gesture.
                setOnTouchListener(fun(view: View, event: MotionEvent): Boolean {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN ->
                            view.parent?.requestDisallowInterceptTouchEvent(true)

                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL ->
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    return false
                })
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.setSupportZoom(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?
                    ) = true
                }
            }
        },
        update = { web ->
            if (web.tag != path) {
                web.tag = path
                web.loadDataWithBaseURL(null, html!!, "text/html", "UTF-8", null)
            }
        },
        onRelease = { it.stopLoading(); it.destroy() },
    )
}
