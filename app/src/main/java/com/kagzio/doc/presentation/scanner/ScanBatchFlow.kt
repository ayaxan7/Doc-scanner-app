package com.kagzio.doc.presentation.scanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.Quad
import com.kagzio.doc.presentation.scanner.components.CropOverlay
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun ScanBatchFlow(viewModel: ScanViewModel, onExit: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDiscard by remember { mutableStateOf(false) }
    val requestBack = {
        if (!state.processing) {
            if (state.retakeTarget != null) viewModel.cancelRetake()
            else if (state.pages.isEmpty()) viewModel.discardBatch(onExit)
            else confirmDiscard = true
        }
    }
    BackHandler { requestBack() }
    if (state.reviewing && state.pages.isNotEmpty()) {
        BatchCropReview(viewModel, state, requestBack)
    } else {
        CameraScreen(viewModel, viewModel::onPageCaptured, viewModel::openReview, requestBack)
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(if (viewModel.isAppending) "Discard new pages?" else "Delete this scan?") },
            text = { Text(if (viewModel.isAppending)
                "The newly scanned pages will be deleted. Your original document will stay unchanged."
                else "All pages in this scan will be deleted.") },
            confirmButton = { TextButton(onClick = {
                confirmDiscard = false
                viewModel.discardBatch(onExit)
            }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep scanning") } },
        )
    }
}

@Composable
private fun BatchCropReview(viewModel: ScanViewModel, state: ScannerUiState, onBack: () -> Unit) {
    val pager = rememberPagerState(initialPage = state.reviewIndex.coerceIn(state.pages.indices), pageCount = { state.pages.size })
    val scope = rememberCoroutineScope()
    var deletePath by remember { mutableStateOf<String?>(null) }
    val current = pager.currentPage.coerceIn(state.pages.indices)
    LaunchedEffect(current) { viewModel.selectReviewPage(current) }
    // Analyse every page, not only those the user happens to swipe to.
    LaunchedEffect(state.pages) { state.pages.forEach { viewModel.prepareCrop(it) } }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !state.processing) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text("Crop pages", color = Color.White, modifier = Modifier.weight(1f))
            Text("${current + 1} / ${state.pages.size}", color = Color.White)
            IconButton(onClick = { deletePath = state.pages[current] }, enabled = !state.processing) {
                Icon(painterResource(R.drawable.ic_delete_page), "Delete page", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth(),
            key = { state.pages[it] }, userScrollEnabled = !state.processing) { index ->
            val path = state.pages[index]
            val crop = state.crops[path]
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    path in state.unreadablePages -> Text("This photo could not be opened. Retake or delete this page.",
                        color = Color.White, modifier = Modifier.padding(32.dp))
                    crop == null -> CircularProgressIndicator(color = Color.White)
                    else -> {
                        var measured by remember(path) { mutableStateOf(IntSize.Zero) }
                        val padding = 32.dp
                        val px = with(LocalDensity.current) { padding.toPx() }
                        val rect = fitCenterRect(crop.imageSize.width.toFloat(), crop.imageSize.height.toFloat(),
                            measured.width.toFloat(), measured.height.toFloat(), px)
                        Box(Modifier.fillMaxSize().onSizeChanged { measured = it }) {
                            AsyncImage(File(path), "Page ${index + 1}", contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(padding))
                            if (rect != Rect.Zero && !state.processing) {
                                CropOverlay(imageRect = rect,
                                    initialNormalizedNodes = crop.quad!!.asList().map { Offset(it.x, it.y) },
                                    allowPagerSwipes = true,
                                    onNodesChanged = { nodes -> viewModel.updateCrop(path,
                                        Quad.fromList(nodes.map { Quad.Point(it.x, it.y) })) })
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = !state.processing && current > 0,
                onClick = { scope.launch { pager.animateScrollToPage(current - 1) } }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page", tint = Color.White)
            }
            Text("Drag corners to crop · Swipe to change pages", color = Color.White.copy(alpha = .7f), fontSize = 12.sp, modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(enabled = !state.processing && current < state.pages.lastIndex,
                onClick = { scope.launch { pager.animateScrollToPage(current + 1) } }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page", tint = Color.White)
            }
        }
        state.error?.let { Text(it, color = Color(0xFFFFB4AB), modifier = Modifier.padding(horizontal = 24.dp)) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            CropActionChip("Retake", false, !state.processing, Modifier.weight(1f)) {
                viewModel.startRetake(state.pages[current])
            }
            CropActionChip(if (state.processing) "Processing…" else "Continue", true,
                !state.processing && state.unreadablePages.isEmpty(), Modifier.weight(1f), viewModel::applyAllCrops)
        }
    }
    deletePath?.let { path ->
        AlertDialog(onDismissRequest = { deletePath = null },
            title = { Text("Delete this page?") },
            confirmButton = { TextButton(onClick = {
                deletePath = null
                viewModel.removeCapturedPage(path)
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deletePath = null }) { Text("Cancel") } })
    }
}
