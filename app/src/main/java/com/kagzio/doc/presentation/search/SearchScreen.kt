package com.kagzio.doc.presentation.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.kagzio.doc.R
import com.kagzio.doc.core.util.launchSystemShareSheet
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.common.components.DocumentCard
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SearchScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onBack: () -> Unit = {},
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onDocumentClick: (Long) -> Unit = {},
    searchViewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    SearchContent(
        uiState = uiState,
        onQueryChange = searchViewModel::onQueryChange,
        onBack = onBack,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onStartScan = onStartScan,
        onUpload = onUpload,
        onDocumentClick = { docId, title ->
            searchViewModel.recordSearchOpen(docId, title)
            onDocumentClick(docId)
        },
        onRemoveRecentItem = searchViewModel::removeRecentSearch,
        onClearAllRecent = searchViewModel::clearAllRecentSearches,
        onDocumentFavourite = { docId, isFav ->
            searchViewModel.toggleFavourite(docId, isFav)
        },
        onDocumentShare = { docId ->
            searchViewModel.shareDocument(docId) { exported ->
                launchSystemShareSheet(context, exported)
            }
        },
        onDocumentDelete = { searchViewModel.deleteDocument(it) },
    )
}

@Composable
fun SearchContent(
    uiState: SearchUiState,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onDocumentClick: (Long, String) -> Unit = { _, _ -> },
    onRemoveRecentItem: (Long) -> Unit = {},
    onClearAllRecent: () -> Unit = {},
    onDocumentFavourite: (Long, Boolean) -> Unit = { _, _ -> },
    onDocumentShare: (Long) -> Unit = {},
    onDocumentDelete: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var controlsVisible by remember { mutableStateOf(true) }
    var expandedMenuDocId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }.distinctUntilChanged().collect { isAtTop ->
            controlsVisible = isAtTop
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        ) {
            // ── Top Bar ──────────────────────────────────────────────
            SearchTopBar(
                title = "Search",
                onBack = onBack,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // ── Search Field ─────────────────────────────────────────
            SearchField(
                query = uiState.query,
                onQueryChange = onQueryChange,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            // ── Body Content ─────────────────────────────────────────
            when {
                uiState.error != null -> StatusMessage(
                    text = uiState.error.literalOrNull().orEmpty(),
                )

                uiState.query.isEmpty() -> {
                    if (uiState.recentSearches.isNotEmpty()) {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                        ) {
                            item {
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Recent",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E293B),
                                    )

                                    Text(
                                        text = "Clear all",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = PrimaryBlue,
                                        modifier = Modifier.clickable(onClick = onClearAllRecent),
                                    )
                                }
                            }

                            items(uiState.recentSearches, key = { it.documentId }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onDocumentClick(item.documentId, item.title) }
                                        .padding(vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = item.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = Color(0xFF1E293B),
                                        modifier = Modifier.weight(1f),
                                    )

                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clickable { onRemoveRecentItem(item.documentId) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    color = Color(0xFFF1F5F9),
                                    thickness = 1.dp,
                                )
                            }
                        }
                    } else {
                        StatusMessage(text = "Search your documents by name")
                    }
                }

                uiState.isSearching -> StatusMessage(text = "Searching…")

                uiState.results.isEmpty() -> StatusMessage(
                    text = "No documents match \"${uiState.query}\"",
                )

                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.results, key = { it.id }) { document ->
                        val docId = document.id.toLongOrNull() ?: 0L
                        DocumentCard(
                            document = document,
                            onClick = { onDocumentClick(docId, document.title) },
                            onMenuClick = {
                                expandedMenuDocId = docId
                            },
                            menuExpanded = expandedMenuDocId == docId,
                            onMenuDismiss = {
                                expandedMenuDocId = null
                            },
                            onFavourite = {
                                expandedMenuDocId = null
                                onDocumentFavourite(docId, !document.isFavourite)
                            },
                            onShare = {
                                expandedMenuDocId = null
                                onDocumentShare(docId)
                            },
                            onDelete = {
                                expandedMenuDocId = null
                                onDocumentDelete(docId)
                            },
                        )
                    }
                }
            }
        }

        // ── Floating Action Buttons (Upload & Scan) ──────────────────
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 100.dp),
            enter = slideInHorizontally(
                initialOffsetX = { it },
            ) + fadeIn(),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
            ) + fadeOut(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_upload,
                    onClick = onUpload,
                )

                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_scan,
                    onClick = onStartScan,
                )
            }
        }

        // ── Floating Bottom Navigation ───────────────────────────────
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 36.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            BottomNavigationBar(
                selectedIndex = selectedNavIndex,
                onItemSelected = onNavItemSelected,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SearchTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .padding(end = 36.dp),
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0xFFF8FAFC))
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(50.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = PrimaryBlue,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search For",
                    color = Color(0xFF64748B),
                    fontSize = 15.sp,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(
                    color = Color(0xFF1E293B),
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(PrimaryBlue),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Clear search",
                tint = Color(0xFF94A3B8),
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun StatusMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = TextGray,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
