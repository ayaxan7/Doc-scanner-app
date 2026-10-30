package com.chirag.scanapp.presentation.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.chirag.scanapp.presentation.theme.AccentTeal
import com.chirag.scanapp.presentation.theme.CardBackgroundLight
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.TagBlueBg
import com.chirag.scanapp.presentation.theme.TagBlueText
import com.chirag.scanapp.presentation.theme.TextDark
import com.chirag.scanapp.presentation.theme.TextGray
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun DocumentScreen(
    viewModel: DocumentViewModel = hiltViewModel(),
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DocumentContent(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::retry,
        onToolClick = { /* edit tools are wired up in a later pass */ },
        onDownload = viewModel::download,
        onShare = viewModel::share,
    )
}

@Composable
fun DocumentContent(
    uiState: DocumentUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToolClick: (String) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding(),
    ) {
        DocumentTopBar(title = uiState.title, onBack = onBack)

        when {
            uiState.isAnalysing -> AnalysingBody()

            uiState.analysisError != null && !uiState.hasAnalysis ->
                AnalysisFailedBody(
                    message = uiState.analysisError?.literalOrNull() ?: "",
                    onRetry = onRetry,
                )

            else -> ReviewPager(
                uiState = uiState,
                onToolClick = onToolClick,
                onDownload = onDownload,
                onShare = onShare,
            )
        }
    }
}

@Composable
private fun DocumentTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextDark,
            )
        }
        Text(
            text = title.ifBlank { "Scanned document" },
            color = TextDark,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun AnalysingBody() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = PrimaryBlue)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = "Reading your document…", color = TextGray, fontSize = 15.sp)
    }
}

@Composable
private fun AnalysisFailedBody(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message.ifBlank { "We could not analyse this document" },
            color = TextGray,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Try again",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .background(PrimaryBlue)
                .clickable(onClick = onRetry)
                .padding(horizontal = 24.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ReviewPager(
    uiState: DocumentUiState,
    onToolClick: (String) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { uiState.pageCount })
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        ReviewTabs(
            pagerPage = pagerState.currentPage,
            onSelect = { page -> coroutineScope.launch { pagerState.animateScrollToPage(page) } },
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            if (page == 0) {
                EditPage(pagePaths = uiState.pagePaths, onToolClick = onToolClick)
            } else {
                SummaryPage(uiState = uiState, onDownload = onDownload, onShare = onShare)
            }
        }
    }
}

@Composable
private fun ReviewTabs(pagerPage: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        listOf("Edit document", "Summarize document").forEachIndexed { index, label ->
            val selected = index == pagerPage
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(if (selected) PrimaryBlue else CardBackgroundLight)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else TextGray,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (index == 0) Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

@Composable
private fun EditPage(pagePaths: List<String>, onToolClick: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CardBackgroundLight),
            contentAlignment = Alignment.Center,
        ) {
            if (pagePaths.isEmpty()) {
                Text(text = "No page selected", color = TextGray, fontSize = 14.sp)
            } else {
                AsyncImage(
                    model = File(pagePaths.first()),
                    contentDescription = "Scanned page",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
            }
            if (pagePaths.size > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PrimaryBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = pagePaths.size.toString(),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        ToolBar(onToolClick = onToolClick)
    }
}

@Composable
private fun ToolBar(onToolClick: (String) -> Unit) {
    val tools = listOf(
        Triple(Icons.Default.Add, "Add", "add"),
        Triple(Icons.Default.Crop, "Crop", "crop"),
        Triple(Icons.AutoMirrored.Filled.RotateRight, "Rotate", "rotate"),
        Triple(Icons.Default.Tune, "Filter", "filter"),
        Triple(Icons.Default.Draw, "Add sign", "sign"),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBackgroundLight)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tools.forEach { (icon, label, id) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToolClick(id) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = label, color = TextGray, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SummaryPage(
    uiState: DocumentUiState,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Summary", color = TextDark, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.summary.ifBlank { "No summary was produced for this document." },
                color = TextGray,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )

            if (uiState.keyPoints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                KeyPointsCard(keyPoints = uiState.keyPoints)
            }

            if (uiState.hashtags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                HashtagRow(hashtags = uiState.hashtags)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        SummaryBottomBar(
            isExporting = uiState.isExporting,
            onDownload = onDownload,
            onShare = onShare,
        )
    }
}

@Composable
private fun KeyPointsCard(keyPoints: List<String>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBackgroundLight)
            .padding(16.dp),
    ) {
        Text(
            text = "Key points",
            color = TextDark,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        keyPoints.forEach { point ->
            Row(modifier = Modifier.padding(bottom = 8.dp)) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 8.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AccentTeal),
                )
                Text(
                    text = point,
                    color = TextGray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HashtagRow(hashtags: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        hashtags.forEach { tag ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(TagBlueBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "#$tag",
                    color = TagBlueText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SummaryBottomBar(
    isExporting: Boolean,
    onDownload: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBackgroundLight)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BottomAction(
            label = "Download",
            icon = Icons.Default.Download,
            filled = true,
            enabled = !isExporting,
            onClick = onDownload,
            modifier = Modifier.weight(1f),
        )
        BottomAction(
            label = "Share",
            icon = Icons.Default.Share,
            filled = false,
            enabled = !isExporting,
            onClick = onShare,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BottomAction(
    label: String,
    icon: ImageVector,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) PrimaryBlue else Color.White)
            .border(
                width = if (filled) 0.dp else 1.dp,
                color = if (filled) Color.Transparent else PrimaryBlue,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (filled) Color.White else PrimaryBlue,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = if (filled) Color.White else PrimaryBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
