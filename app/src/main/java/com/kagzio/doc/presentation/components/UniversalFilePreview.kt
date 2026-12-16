package com.kagzio.doc.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.core.docx.WordHtmlRenderer
import com.kagzio.doc.data.file.FileFormatSupport
import com.kagzio.doc.data.file.ToolFileFamily
import com.kagzio.doc.presentation.document.ReadOnlyPdfPages
import com.kagzio.doc.presentation.document.ReadOnlyWordHtml
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scrollable, crash-safe preview for any output file produced by Compress, Merge, Split, or Convert.
 */
@Composable
fun UniversalFilePreview(
    filePath: String,
    modifier: Modifier = Modifier,
) {
    val file = File(filePath)
    if (!file.exists()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Preview unavailable: file not found.", color = TextGray)
        }
        return
    }

    val family = FileFormatSupport.detectFamily(file.name)
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF6F7FB)),
    ) {
        when (family) {
            ToolFileFamily.PDF -> ReadOnlyPdfPages(filePath)

            ToolFileFamily.WORD -> {
                val context = LocalContext.current
                val htmlState by produceState<Pair<String?, String?>>(Pair(null, null), filePath) {
                    value = withContext(Dispatchers.IO) {
                        try {
                            val htmlPath = WordHtmlRenderer(context.applicationContext).render(file)
                            Pair(htmlPath, null)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Pair(null, e.message ?: "Unable to preview Word file.")
                        }
                    }
                }
                val (htmlPath, err) = htmlState
                when {
                    err != null -> Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        Text(err, color = TextGray)
                    }
                    htmlPath == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    else -> ReadOnlyWordHtml(htmlPath)
                }
            }

            ToolFileFamily.IMAGE -> {
                val bitmap by produceState<Bitmap?>(null, filePath) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { decodeSampledBitmap(file, 1440, 1440) }.getOrNull()
                    }
                }
                if (bitmap == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(0.5f))
                    }
                } else {
                    val bmp = bitmap!!
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = file.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }

            ToolFileFamily.TEXT, ToolFileFamily.CSV -> {
                val textContent by produceState<String?>(null, filePath) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            file.bufferedReader().use { reader ->
                                val sb = StringBuilder()
                                var chars = 0
                                val buf = CharArray(4096)
                                while (chars < 200_000) {
                                    val read = reader.read(buf)
                                    if (read <= 0) break
                                    sb.append(buf, 0, read)
                                    chars += read
                                }
                                if (chars >= 200_000) sb.append("\n\n… (truncated for preview)")
                                sb.toString()
                            }
                        }.getOrElse { "Unable to read text preview." }
                    }
                }
                if (textContent == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                    ) {
                        Text(
                            text = textContent.orEmpty().ifBlank { "(Empty file)" },
                            fontFamily = if (family == ToolFileFamily.CSV) FontFamily.Monospace else FontFamily.Default,
                            fontSize = 13.sp,
                            color = TextDark,
                        )
                    }
                }
            }

            ToolFileFamily.ZIP -> {
                val entries by produceState<List<Pair<String, Long>>?>(null, filePath) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            ZipFile(file).use { zip ->
                                zip.entries().asSequence()
                                    .filter { !it.isDirectory }
                                    .map { it.name to it.size }
                                    .toList()
                            }
                        }.getOrElse { emptyList() }
                    }
                }
                when {
                    entries == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    entries!!.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("ZIP archive is empty.", color = TextGray)
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            Text(
                                "Archive contents (${entries!!.size} file${if (entries!!.size == 1) "" else "s"})",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TextDark,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        items(entries!!) { (name, size) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = TextDark,
                                    fontSize = 13.sp,
                                )
                                if (size >= 0) {
                                    Text(formatSize(size), color = TextGray, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = Color.Transparent)
                        }
                    }
                }
            }

            else -> {
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("Preview not available for ${file.name}", color = TextGray)
                }
            }
        }
    }
}

private fun decodeSampledBitmap(file: File, maxW: Int, maxH: Int): Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    var sample = 1
    while ((opts.outWidth / sample) > maxW || (opts.outHeight / sample) > maxH) {
        sample *= 2
    }
    return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
}
